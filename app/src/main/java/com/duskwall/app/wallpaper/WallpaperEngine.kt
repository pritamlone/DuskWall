package com.duskwall.app.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Point
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.view.WindowManager
import androidx.documentfile.provider.DocumentFile
import com.duskwall.app.domain.model.StaticCropPreset
import com.duskwall.app.domain.model.StaticImageEdit
import com.duskwall.app.domain.model.WallpaperTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

class WallpaperEngine(private val context: Context) {

    data class DisplayBounds(val width: Int, val height: Int)

    fun getDisplayBounds(): DisplayBounds {
        val windowManager = context.getSystemService(WindowManager::class.java)
            ?: return DisplayBounds(width = 1080, height = 1920)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.maximumWindowMetrics.bounds
            DisplayBounds(
                width = bounds.width().coerceAtLeast(1080),
                height = bounds.height().coerceAtLeast(1920)
            )
        } else {
            @Suppress("DEPRECATION")
            val display = windowManager.defaultDisplay
            val size = Point()
            @Suppress("DEPRECATION")
            display?.getRealSize(size)
            DisplayBounds(
                width = size.x.takeIf { it > 0 } ?: 1080,
                height = size.y.takeIf { it > 0 } ?: 1920
            )
        }
    }

    suspend fun renderProcessedBitmap(
        uri: Uri,
        dimmingPercent: Float,
        edit: StaticImageEdit = StaticImageEdit()
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = getDisplayBounds()
            val safeEdit = edit.clamped()
            val reqScale = safeEdit.cropScale.coerceIn(1f, 2f)
            val reqDim = max(bounds.width, bounds.height)
            val reqW = (reqDim * reqScale).roundToInt()
            val reqH = (reqDim * reqScale).roundToInt()
            val decoded = decodeSampledBitmap(uri, reqW, reqH)
                ?: error("Unable to decode wallpaper image from URI: $uri")

            var edited: Bitmap? = null
            try {
                edited = renderEditedToBounds(
                    source = decoded,
                    targetWidth = bounds.width,
                    targetHeight = bounds.height,
                    edit = safeEdit
                )
                if (edited !== decoded && !decoded.isRecycled) {
                    decoded.recycle()
                }
                val blurred = if (safeEdit.blurRadius > 0.25f) {
                    applySeparableGaussianBlurToFrame(
                        source = edited,
                        blurRadiusDp = safeEdit.blurRadius,
                        preset = safeEdit.cropPreset
                    ).also { result ->
                        if (result !== edited && !edited.isRecycled) {
                            edited.recycle()
                        }
                    }
                } else {
                    edited
                }
                edited = blurred
                val clampedDim = dimmingPercent.coerceIn(0f, 0.60f)
                val finalBitmap = if (clampedDim > 0.005f) {
                    applyDimmingOverlay(blurred, clampedDim)
                } else {
                    blurred
                }
                if (finalBitmap !== blurred && !blurred.isRecycled) {
                    blurred.recycle()
                }
                finalBitmap
            } catch (t: Throwable) {
                if (edited != null && !edited.isRecycled) edited.recycle()
                if (!decoded.isRecycled) decoded.recycle()
                throw t
            }
        }
    }

    fun applyPreBakedStream(
        readyFile: File,
        target: WallpaperTarget
    ): Result<Unit> = runCatching {
        val wallpaperManager = WallpaperManager.getInstance(context)
        val targetFlags = target.toWallpaperFlags()
        require(
            targetFlags == WallpaperManager.FLAG_SYSTEM ||
                targetFlags == WallpaperManager.FLAG_LOCK ||
                targetFlags == (WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
        ) { "Invalid WallpaperManager target flags: $targetFlags" }

        FileInputStream(readyFile).use { stream ->
            wallpaperManager.setStream(
                stream,
                null,
                true,
                targetFlags
            )
        }
    }

    suspend fun pickRandomImageFromFolder(
        folderUri: Uri,
        excludeUri: String? = null
    ): Uri? = withContext(Dispatchers.IO) {
        val tree = DocumentFile.fromTreeUri(context, folderUri) ?: return@withContext null
        if (!tree.exists() || !tree.isDirectory) return@withContext null

        val candidates = tree.listFiles().filter { file ->
            file.isFile && isSupportedImage(file)
        }
        if (candidates.isEmpty()) return@withContext null

        val filtered = if (candidates.size > 1 && !excludeUri.isNullOrBlank()) {
            candidates.filter { it.uri.toString() != excludeUri }.ifEmpty { candidates }
        } else {
            candidates
        }

        filtered[Random.nextInt(filtered.size)].uri
    }

    suspend fun pickRandomVideoFromFolder(
        folderUri: Uri,
        excludeUri: String? = null
    ): Uri? = withContext(Dispatchers.IO) {
        val tree = DocumentFile.fromTreeUri(context, folderUri) ?: return@withContext null
        if (!tree.exists() || !tree.isDirectory) return@withContext null

        val candidates = tree.listFiles().filter { file ->
            file.isFile && isSupportedVideo(file)
        }
        if (candidates.isEmpty()) return@withContext null

        val filtered = if (candidates.size > 1 && !excludeUri.isNullOrBlank()) {
            candidates.filter { it.uri.toString() != excludeUri }.ifEmpty { candidates }
        } else {
            candidates
        }

        filtered[Random.nextInt(filtered.size)].uri
    }

    private fun isSupportedImage(file: DocumentFile): Boolean {
        val mime = file.type?.lowercase()
        if (mime != null && mime.startsWith("image/") && !mime.contains("svg")) {
            return true
        }
        val name = file.name?.lowercase() ?: return false
        return SUPPORTED_EXTENSIONS.any { name.endsWith(it) }
    }

    private fun isSupportedVideo(file: DocumentFile): Boolean {
        val mime = file.type?.lowercase()
        if (mime != null && mime.startsWith("video/")) {
            return true
        }
        val name = file.name?.lowercase() ?: return false
        return SUPPORTED_VIDEO_EXTENSIONS.any { name.endsWith(it) }
    }

    private fun decodeSampledBitmap(uri: Uri, reqWidth: Int, reqHeight: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                    val sampleSize = calculateInSampleSize(
                        width = info.size.width,
                        height = info.size.height,
                        reqWidth = reqWidth,
                        reqHeight = reqHeight
                    )
                    if (sampleSize > 1) {
                        decoder.setTargetSampleSize(sampleSize)
                    }
                }
            }.getOrNull()
        }

        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        openUriStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        } ?: return null

        val sampleSize = calculateInSampleSize(
            width = boundsOptions.outWidth,
            height = boundsOptions.outHeight,
            reqWidth = reqWidth,
            reqHeight = reqHeight
        )

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inMutable = true
        }
        return openUriStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        }
    }

    private fun openUriStream(uri: Uri): InputStream? {
        return context.contentResolver.openInputStream(uri)
    }

    private fun renderEditedToBounds(
        source: Bitmap,
        targetWidth: Int,
        targetHeight: Int,
        edit: StaticImageEdit
    ): Bitmap {
        if (source.width <= 0 || source.height <= 0) return source
        val safeEdit = edit.clamped()
        val rot = safeEdit.normalizedRotation
        val effW = if (rot == 90 || rot == 270) source.height.toFloat() else source.width.toFloat()
        val effH = if (rot == 90 || rot == 270) source.width.toFloat() else source.height.toFloat()

        val (frameW, frameH) = computeStaticFrameSize(
            preset = safeEdit.cropPreset,
            width = targetWidth.toFloat(),
            height = targetHeight.toFloat()
        )
        val baseScale = computeBaseScale(
            preset = safeEdit.cropPreset,
            frameWidth = frameW,
            frameHeight = frameH,
            effectiveWidth = effW,
            effectiveHeight = effH
        )
        val totalScale = baseScale * safeEdit.cropScale

        val output = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.BLACK)

        val frameLeft = (targetWidth - frameW) / 2f
        val frameTop = (targetHeight - frameH) / 2f
        val saveCount = canvas.save()
        canvas.clipRect(frameLeft, frameTop, frameLeft + frameW, frameTop + frameH)

        val matrix = Matrix().apply {
            postTranslate(-source.width / 2f, -source.height / 2f)
            if (rot != 0) postRotate(rot.toFloat())
            val sx = totalScale * (if (safeEdit.flipHorizontal) -1f else 1f)
            val sy = totalScale * (if (safeEdit.flipVertical) -1f else 1f)
            postScale(sx, sy)
            postTranslate(
                targetWidth / 2f + safeEdit.cropOffsetX * (frameW / 2f),
                targetHeight / 2f + safeEdit.cropOffsetY * (frameH / 2f)
            )
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            if (safeEdit.brightness != 0f || safeEdit.contrast != 1f || safeEdit.saturation != 1f) {
                colorFilter = ColorMatrixColorFilter(
                    buildToneColorMatrixValues(
                        brightness = safeEdit.brightness,
                        contrast = safeEdit.contrast,
                        saturation = safeEdit.saturation
                    )
                )
            }
        }
        canvas.drawBitmap(source, matrix, paint)
        canvas.restoreToCount(saveCount)
        return output
    }

    private fun applySeparableGaussianBlurToFrame(
        source: Bitmap,
        blurRadiusDp: Float,
        preset: StaticCropPreset
    ): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= 8 || h <= 8) return source

        val downW = (w / 4).coerceAtLeast(32)
        val downH = (h / 4).coerceAtLeast(32)
        val small = Bitmap.createScaledBitmap(source, downW, downH, true)
        val scaledRadius = ((blurRadiusDp * (w / 390f)) * 0.25f).roundToInt().coerceIn(1, 24)

        val pixels = IntArray(downW * downH)
        small.getPixels(pixels, 0, downW, 0, 0, downW, downH)
        val scratch = IntArray(downW * downH)
        repeat(3) {
            boxBlurHorizontal(pixels, scratch, downW, downH, scaledRadius)
            boxBlurVertical(scratch, pixels, downW, downH, scaledRadius)
        }
        small.setPixels(pixels, 0, downW, 0, 0, downW, downH)

        val output = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.BLACK)

        val (frameW, frameH) = computeStaticFrameSize(preset, w.toFloat(), h.toFloat())
        val left = (w - frameW) / 2f
        val top = (h - frameH) / 2f
        val save = canvas.save()
        canvas.clipRect(left, top, left + frameW, top + frameH)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(small, null, Rect(0, 0, w, h), paint)
        canvas.restoreToCount(save)
        if (!small.isRecycled) small.recycle()
        return output
    }

    private fun boxBlurHorizontal(
        src: IntArray,
        dst: IntArray,
        width: Int,
        height: Int,
        radius: Int
    ) {
        val window = radius * 2 + 1
        for (y in 0 until height) {
            val rowOffset = y * width
            var aSum = 0
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (i in -radius..radius) {
                val p = src[rowOffset + i.coerceIn(0, width - 1)]
                aSum += (p ushr 24) and 0xFF
                rSum += (p ushr 16) and 0xFF
                gSum += (p ushr 8) and 0xFF
                bSum += p and 0xFF
            }
            for (x in 0 until width) {
                dst[rowOffset + x] =
                    ((aSum / window) shl 24) or
                        ((rSum / window) shl 16) or
                        ((gSum / window) shl 8) or
                        (bSum / window)
                val addIdx = (x + radius + 1).coerceAtMost(width - 1)
                val remIdx = (x - radius).coerceAtLeast(0)
                val addP = src[rowOffset + addIdx]
                val remP = src[rowOffset + remIdx]
                aSum += ((addP ushr 24) and 0xFF) - ((remP ushr 24) and 0xFF)
                rSum += ((addP ushr 16) and 0xFF) - ((remP ushr 16) and 0xFF)
                gSum += ((addP ushr 8) and 0xFF) - ((remP ushr 8) and 0xFF)
                bSum += (addP and 0xFF) - (remP and 0xFF)
            }
        }
    }

    private fun boxBlurVertical(
        src: IntArray,
        dst: IntArray,
        width: Int,
        height: Int,
        radius: Int
    ) {
        val window = radius * 2 + 1
        for (x in 0 until width) {
            var aSum = 0
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (i in -radius..radius) {
                val p = src[i.coerceIn(0, height - 1) * width + x]
                aSum += (p ushr 24) and 0xFF
                rSum += (p ushr 16) and 0xFF
                gSum += (p ushr 8) and 0xFF
                bSum += p and 0xFF
            }
            for (y in 0 until height) {
                dst[y * width + x] =
                    ((aSum / window) shl 24) or
                        ((rSum / window) shl 16) or
                        ((gSum / window) shl 8) or
                        (bSum / window)
                val addY = (y + radius + 1).coerceAtMost(height - 1)
                val remY = (y - radius).coerceAtLeast(0)
                val addP = src[addY * width + x]
                val remP = src[remY * width + x]
                aSum += ((addP ushr 24) and 0xFF) - ((remP ushr 24) and 0xFF)
                rSum += ((addP ushr 16) and 0xFF) - ((remP ushr 16) and 0xFF)
                gSum += ((addP ushr 8) and 0xFF) - ((remP ushr 8) and 0xFF)
                bSum += (addP and 0xFF) - (remP and 0xFF)
            }
        }
    }

    private fun applyDimmingOverlay(source: Bitmap, dimmingPercent: Float): Bitmap {
        val alpha = (dimmingPercent.coerceIn(0f, 0.60f) * 255f).roundToInt().coerceIn(0, 153)
        val mutable = if (source.isMutable && source.config == Bitmap.Config.ARGB_8888) {
            source
        } else {
            source.copy(Bitmap.Config.ARGB_8888, true)
        }
        val canvas = Canvas(mutable)
        canvas.drawColor(Color.argb(alpha, 0, 0, 0))
        return mutable
    }

    companion object {
        private val SUPPORTED_EXTENSIONS = listOf(".jpg", ".jpeg", ".png", ".webp", ".heic", ".heif")
        private val SUPPORTED_VIDEO_EXTENSIONS = listOf(".mp4", ".mov", ".webm", ".mkv", ".m4v", ".3gp")

        fun computeStaticFrameSize(
            preset: StaticCropPreset,
            width: Float,
            height: Float
        ): Pair<Float, Float> {
            if (width <= 0f || height <= 0f) return 1f to 1f
            return when (preset) {
                StaticCropPreset.SCREEN_FIT,
                StaticCropPreset.FILL_CROP,
                StaticCropPreset.FREE -> width to height
                StaticCropPreset.RATIO_9_16 -> {
                    val targetRatio = 9f / 16f
                    if (width / height > targetRatio) {
                        (height * targetRatio) to height
                    } else {
                        width to (width / targetRatio)
                    }
                }
                StaticCropPreset.RATIO_16_9 -> {
                    val targetRatio = 16f / 9f
                    if (width / height > targetRatio) {
                        (height * targetRatio) to height
                    } else {
                        width to (width / targetRatio)
                    }
                }
            }
        }

        fun computeBaseScale(
            preset: StaticCropPreset,
            frameWidth: Float,
            frameHeight: Float,
            effectiveWidth: Float,
            effectiveHeight: Float
        ): Float {
            if (effectiveWidth <= 0f || effectiveHeight <= 0f || frameWidth <= 0f || frameHeight <= 0f) {
                return 1f
            }
            return when (preset) {
                StaticCropPreset.SCREEN_FIT -> min(
                    frameWidth / effectiveWidth,
                    frameHeight / effectiveHeight
                )
                StaticCropPreset.FILL_CROP,
                StaticCropPreset.FREE,
                StaticCropPreset.RATIO_9_16,
                StaticCropPreset.RATIO_16_9 -> max(
                    frameWidth / effectiveWidth,
                    frameHeight / effectiveHeight
                )
            }
        }

        fun buildToneColorMatrixValues(
            brightness: Float,
            contrast: Float,
            saturation: Float
        ): FloatArray {
            val sat = ColorMatrix().apply {
                setSaturation(
                    saturation.coerceIn(
                        StaticImageEdit.MIN_SATURATION,
                        StaticImageEdit.MAX_SATURATION
                    )
                )
            }
            val c = contrast.coerceIn(StaticImageEdit.MIN_CONTRAST, StaticImageEdit.MAX_CONTRAST)
            val b = brightness.coerceIn(StaticImageEdit.MIN_BRIGHTNESS, StaticImageEdit.MAX_BRIGHTNESS) * 255f
            val t = 128f * (1f - c) + b
            val tone = ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, t,
                    0f, c, 0f, 0f, t,
                    0f, 0f, c, 0f, t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            sat.postConcat(tone)
            return sat.array
        }

        fun calculateInSampleSize(
            width: Int,
            height: Int,
            reqWidth: Int,
            reqHeight: Int
        ): Int {
            var inSampleSize = 1
            if (height > reqHeight || width > reqWidth) {
                val halfHeight = height / 2
                val halfWidth = width / 2
                while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                    inSampleSize *= 2
                }
            }
            return min(max(inSampleSize, 1), 16)
        }
    }
}

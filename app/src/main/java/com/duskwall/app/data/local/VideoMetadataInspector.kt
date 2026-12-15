package com.duskwall.app.data.local

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.UUID

data class VideoMetadataResult(
    val durationMs: Long?,
    val width: Int?,
    val height: Int?,
    val thumbnailUri: String?
)

class VideoMetadataInspector(private val context: Context) {

    private val thumbsDir: File
        get() = File(context.filesDir, "video_thumbs").apply {
            if (!exists()) mkdirs()
        }

    fun isThumbnailValid(thumbUriString: String?): Boolean {
        if (thumbUriString.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(thumbUriString) }.getOrNull() ?: return false
        return when (uri.scheme) {
            "file" -> {
                val file = uri.path?.let { File(it) } ?: return false
                file.exists() && file.isFile && file.length() > 0L
            }
            "content" -> runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
            }.getOrDefault(false)
            else -> false
        }
    }

    suspend fun inspect(uri: Uri): VideoMetadataResult = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            val metadataSourceReady = setDataSourceSafely(retriever, uri)
            val durationMs = if (metadataSourceReady) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
            } else {
                null
            }
            val rawWidth = if (metadataSourceReady) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull()
            } else {
                null
            }
            val rawHeight = if (metadataSourceReady) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull()
            } else {
                null
            }
            val rotation = if (metadataSourceReady) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                    ?.toIntOrNull() ?: 0
            } else {
                0
            }

            val (width, height) = if (rotation == 90 || rotation == 270) {
                rawHeight to rawWidth
            } else {
                rawWidth to rawHeight
            }

            val fallbackInfo = if (!metadataSourceReady || durationMs == null || width == null || height == null) {
                MediaCodecVideoFrameExtractor.extract(
                    context = context,
                    uri = uri,
                    maxEdgePx = THUMB_MAX_EDGE_PX,
                    needFrame = false
                )
            } else {
                null
            }
            val finalDurationMs = durationMs ?: fallbackInfo?.durationMs
            val finalWidth = width ?: fallbackInfo?.width
            val finalHeight = height ?: fallbackInfo?.height

            val thumbUri = extractAndSaveThumbnail(
                retriever = retriever,
                uri = uri,
                sourceReady = metadataSourceReady,
                durationMs = finalDurationMs
            )

            VideoMetadataResult(
                durationMs = finalDurationMs,
                width = finalWidth,
                height = finalHeight,
                thumbnailUri = thumbUri
            )
        } catch (_: Throwable) {
            VideoMetadataResult(
                durationMs = null,
                width = null,
                height = null,
                thumbnailUri = null
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun deleteThumbnailIfOwned(thumbUriString: String?) {
        if (thumbUriString.isNullOrBlank()) return
        val uri = runCatching { Uri.parse(thumbUriString) }.getOrNull() ?: return
        if (uri.scheme != "file") return
        val file = uri.path?.let { File(it) } ?: return
        if (file.parentFile?.absolutePath == thumbsDir.absolutePath && file.exists()) {
            file.delete()
        }
    }

    private fun setDataSourceSafely(retriever: MediaMetadataRetriever, uri: Uri): Boolean {
        val directResult = runCatching {
            retriever.setDataSource(context, uri)
            true
        }
        if (directResult.getOrDefault(false)) return true

        // Some SAF/document providers reject setDataSource(Context, Uri) but work via AssetFileDescriptor.
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.declaredLength >= 0L) {
                    retriever.setDataSource(afd.fileDescriptor, afd.startOffset, afd.declaredLength)
                } else {
                    retriever.setDataSource(afd.fileDescriptor)
                }
                true
            } ?: false
        }.getOrDefault(false)
    }

    private fun extractAndSaveThumbnail(
        retriever: MediaMetadataRetriever,
        uri: Uri,
        sourceReady: Boolean,
        durationMs: Long?
    ): String? {
        return runCatching {
            val rawFrame = extractBestFrame(retriever, uri, sourceReady, durationMs)
                ?: MediaCodecVideoFrameExtractor.extract(
                    context = context,
                    uri = uri,
                    maxEdgePx = THUMB_MAX_EDGE_PX,
                    needFrame = true
                )?.frame
                ?: return null
            val softwareFrame = ensureSoftwareBitmap(rawFrame)
            if (softwareFrame !== rawFrame && !rawFrame.isRecycled) {
                rawFrame.recycle()
            }

            val digest = MessageDigest.getInstance("SHA-256")
                .digest(uri.toString().toByteArray(Charsets.UTF_8))
                .take(12)
                .joinToString("") { "%02x".format(it) }
            val targetFile = File(thumbsDir, "vthumb_$digest.jpg")
            val tempFile = File(thumbsDir, "vthumb_${digest}_${UUID.randomUUID()}.tmp")

            val scaled = downscaleForPreview(softwareFrame, maxEdge = THUMB_MAX_EDGE_PX)
            var wroteFile = false
            try {
                tempFile.outputStream().use { out ->
                    wroteFile = scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
                    out.flush()
                }
                if (!wroteFile || tempFile.length() <= 0L) {
                    tempFile.delete()
                    return null
                }
                if (targetFile.exists() && !tempFile.renameTo(targetFile)) {
                    targetFile.delete()
                }
                if (!targetFile.exists() && !tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
            } finally {
                if (scaled !== softwareFrame && !scaled.isRecycled) scaled.recycle()
                if (!softwareFrame.isRecycled) softwareFrame.recycle()
                if (tempFile.exists()) tempFile.delete()
            }

            if (targetFile.exists() && targetFile.length() > 0L) {
                Uri.fromFile(targetFile).toString()
            } else {
                null
            }
        }.getOrNull()
    }

    private fun extractBestFrame(
        retriever: MediaMetadataRetriever,
        uri: Uri,
        sourceReady: Boolean,
        durationMs: Long?
    ): Bitmap? {
        if (sourceReady) {
            val candidateTimesUs = buildCandidateTimestampsUs(durationMs)
            val options = intArrayOf(
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                MediaMetadataRetriever.OPTION_CLOSEST
            )
            for (option in options) {
                for (timeUs in candidateTimesUs) {
                    decodeFrameAt(retriever, timeUs, option)?.let { return it }
                }
            }
        }

        if (uri.scheme == "file") {
            val filePath = uri.path ?: return null
            val file = File(filePath)
            if (file.exists()) {
                return extractViaThumbnailUtils(file)
            }
        }
        return null
    }

    private fun buildCandidateTimestampsUs(durationMs: Long?): List<Long> {
        val durationUs = (durationMs ?: 0L).coerceAtLeast(0L) * 1_000L
        return if (durationUs > 0L) {
            listOf(
                minOf(durationUs / 10L, 1_000_000L),
                minOf(durationUs / 2L, 500_000L),
                0L
            ).distinct()
        } else {
            listOf(500_000L, 0L, 1_000_000L)
        }
    }

    private fun decodeFrameAt(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        option: Int
    ): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val params = MediaMetadataRetriever.BitmapParams().apply {
                preferredConfig = Bitmap.Config.ARGB_8888
            }
            runCatching {
                retriever.getScaledFrameAtTime(
                    timeUs,
                    option,
                    THUMB_MAX_EDGE_PX,
                    THUMB_MAX_EDGE_PX,
                    params
                )
            }.getOrNull()?.let { return it }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            runCatching {
                retriever.getScaledFrameAtTime(timeUs, option, THUMB_MAX_EDGE_PX, THUMB_MAX_EDGE_PX)
            }.getOrNull()?.let { return it }
        }
        return runCatching {
            retriever.getFrameAtTime(timeUs, option)
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun extractViaThumbnailUtils(file: File): Bitmap? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ThumbnailUtils.createVideoThumbnail(file, Size(THUMB_MAX_EDGE_PX, THUMB_MAX_EDGE_PX), null)
            } else {
                ThumbnailUtils.createVideoThumbnail(
                    file.absolutePath,
                    MediaStore.Images.Thumbnails.MINI_KIND
                )
            }
        }.getOrNull()
    }

    private fun ensureSoftwareBitmap(bitmap: Bitmap): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            return bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: bitmap
        }
        return bitmap
    }

    private fun downscaleForPreview(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= maxEdge || longest <= 0) return bitmap
        val ratio = maxEdge.toFloat() / longest.toFloat()
        val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }

    companion object {
        private const val THUMB_MAX_EDGE_PX = 720
    }
}

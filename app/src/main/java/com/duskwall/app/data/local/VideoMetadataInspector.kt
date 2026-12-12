package com.duskwall.app.data.local

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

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

    suspend fun inspect(uri: Uri): VideoMetadataResult = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
            val rawWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()
            val rawHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0

            val (width, height) = if (rotation == 90 || rotation == 270) {
                rawHeight to rawWidth
            } else {
                rawWidth to rawHeight
            }

            val thumbUri = extractAndSaveThumbnail(retriever, uri.toString())

            VideoMetadataResult(
                durationMs = durationMs,
                width = width,
                height = height,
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

    private fun extractAndSaveThumbnail(retriever: MediaMetadataRetriever, key: String): String? {
        return runCatching {
            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return null
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(key.toByteArray(Charsets.UTF_8))
                .take(12)
                .joinToString("") { "%02x".format(it) }
            val targetFile = File(thumbsDir, "vthumb_$digest.jpg")

            val scaled = downscaleForPreview(frame, maxEdge = 720)
            try {
                targetFile.outputStream().use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }
            } finally {
                if (scaled !== frame && !scaled.isRecycled) scaled.recycle()
                if (!frame.isRecycled) frame.recycle()
            }
            Uri.fromFile(targetFile).toString()
        }.getOrNull()
    }

    private fun downscaleForPreview(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= maxEdge || longest <= 0) return bitmap
        val ratio = maxEdge.toFloat() / longest.toFloat()
        val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }
}

package com.duskwall.app.data.local

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.UUID

/**
 * Persists selected wallpapers into app-private storage when a provider URI
 * is not persistable (such as Gallery Photo Picker items).
 */
class LocalMediaManager(private val context: Context) {

    private val wallpapersDir: File
        get() = File(context.filesDir, "wallpapers").apply {
            if (!exists()) mkdirs()
        }

    suspend fun persistPickedImage(sourceUri: Uri, prefix: String): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                writeContentHashedFile(input, prefix = "gallery", extension = "jpg")
            }
        }.getOrNull()
    }

    suspend fun persistPickedVideo(sourceUri: Uri): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val mime = context.contentResolver.getType(sourceUri)?.lowercase().orEmpty()
            val ext = when {
                mime.contains("webm") -> "webm"
                mime.contains("mkv") || mime.contains("matroska") -> "mkv"
                else -> "mp4"
            }
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                writeContentHashedFile(input, prefix = "video", extension = ext)
            }
        }.getOrNull()
    }

    suspend fun persistInputStream(input: InputStream, prefix: String): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            writeStreamToSlotFile(input, prefix)
        }.getOrNull()
    }

    fun deleteOwnedFileIfAny(uriString: String?) {
        if (uriString.isNullOrBlank()) return
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        if (uri.scheme != "file") return
        val path = uri.path ?: return
        val file = File(path)
        if (file.parentFile?.absolutePath == wallpapersDir.absolutePath && file.exists()) {
            file.delete()
        }
    }

    private fun writeContentHashedFile(
        input: InputStream,
        prefix: String,
        extension: String
    ): Uri {
        val tempFile = File(wallpapersDir, "tmp_${UUID.randomUUID()}.$extension")
        val digest = MessageDigest.getInstance("SHA-256")
        DigestInputStream(input, digest).use { dis ->
            tempFile.outputStream().use { output ->
                dis.copyTo(output, bufferSize = 32 * 1024)
            }
        }
        val hashPrefix = digest.digest().take(12).joinToString("") { "%02x".format(it) }
        val finalFile = File(wallpapersDir, "${prefix}_${hashPrefix}.$extension")
        if (finalFile.exists() && finalFile.length() > 0L) {
            tempFile.delete()
        } else {
            tempFile.renameTo(finalFile)
        }
        return Uri.fromFile(finalFile)
    }

    private fun writeStreamToSlotFile(input: InputStream, prefix: String): Uri {
        val targetFile = File(wallpapersDir, "${prefix}_${UUID.randomUUID()}.jpg")
        targetFile.outputStream().use { output ->
            input.copyTo(output, bufferSize = 16 * 1024)
        }
        return Uri.fromFile(targetFile)
    }
}

package com.duskwall.app.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.duskwall.app.domain.model.StaticImageEdit
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.WallpaperTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import kotlin.math.roundToInt

/**
 * Pre-bakes display-sized, dimming-composited wallpaper PNGs into app-private
 * files (`light_ready.png` / `dark_ready.png`) via atomic `.tmp` write + rename
 * so theme transitions stream directly to WallpaperManager in <300 ms without
 * decoding or resizing overhead.
 */
class WallpaperCacheManager(
    private val context: Context,
    private val wallpaperEngine: WallpaperEngine
) {
    data class CacheUpdateEvent(
        val mode: ThemeMode,
        val isPreStage: Boolean = false
    )

    private val lightLock = Mutex()
    private val darkLock = Mutex()

    private val _cacheUpdatedFlow = MutableSharedFlow<CacheUpdateEvent>(extraBufferCapacity = 8)
    val cacheUpdatedFlow: SharedFlow<CacheUpdateEvent> = _cacheUpdatedFlow.asSharedFlow()

    fun getReadyFile(mode: ThemeMode): File = when (mode) {
        ThemeMode.LIGHT -> File(context.filesDir, LIGHT_READY_FILE)
        ThemeMode.DARK -> File(context.filesDir, DARK_READY_FILE)
    }

    private fun getTempFile(mode: ThemeMode): File = when (mode) {
        ThemeMode.LIGHT -> File(context.filesDir, LIGHT_TEMP_FILE)
        ThemeMode.DARK -> File(context.filesDir, DARK_TEMP_FILE)
    }

    private fun lockFor(mode: ThemeMode): Mutex = when (mode) {
        ThemeMode.LIGHT -> lightLock
        ThemeMode.DARK -> darkLock
    }

    suspend fun bakeToCache(
        mode: ThemeMode,
        sourceUri: Uri,
        dimmingPercent: Float,
        target: WallpaperTarget,
        edit: StaticImageEdit = StaticImageEdit(),
        isPreStage: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        val effectiveDim = if (mode == ThemeMode.DARK) dimmingPercent.coerceIn(0f, 0.60f) else 0f
        val safeEdit = edit.clamped()
        lockFor(mode).withLock {
            runCatching {
                val bitmap = wallpaperEngine.renderProcessedBitmap(
                    uri = sourceUri,
                    dimmingPercent = effectiveDim,
                    edit = safeEdit
                ).getOrThrow()
                try {
                    writeAtomicPng(mode, bitmap)
                } finally {
                    if (!bitmap.isRecycled) {
                        bitmap.recycle()
                    }
                }
                val assetHash = computeAssetHash(
                    sourceUri = sourceUri.toString(),
                    dimmingPercent = effectiveDim,
                    target = target,
                    edit = safeEdit
                )
                _cacheUpdatedFlow.tryEmit(CacheUpdateEvent(mode = mode, isPreStage = isPreStage))
                assetHash
            }
        }
    }

    suspend fun <T> withReadyFileReadLock(
        mode: ThemeMode,
        block: suspend (File) -> T
    ): T {
        return lockFor(mode).withLock {
            block(getReadyFile(mode))
        }
    }

    suspend fun decodeReadyBitmapForLiveEngine(mode: ThemeMode): Bitmap? = withContext(Dispatchers.IO) {
        lockFor(mode).withLock {
            val file = getReadyFile(mode)
            if (!file.exists() || file.length() == 0L) return@withLock null
            runCatching {
                BitmapFactory.decodeFile(
                    file.absolutePath,
                    BitmapFactory.Options().apply {
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                )
            }.getOrNull()
        }
    }

    suspend fun clearCache(mode: ThemeMode) = withContext(Dispatchers.IO) {
        lockFor(mode).withLock {
            getTempFile(mode).delete()
            getReadyFile(mode).delete()
            _cacheUpdatedFlow.tryEmit(CacheUpdateEvent(mode = mode, isPreStage = false))
        }
    }

    private fun writeAtomicPng(mode: ThemeMode, bitmap: Bitmap) {
        val tempFile = getTempFile(mode)
        val readyFile = getReadyFile(mode)
        tempFile.parentFile?.mkdirs()

        FileOutputStream(tempFile).use { fos ->
            val ok = bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            if (!ok) {
                error("Failed to compress pre-baked PNG for ${mode.name}")
            }
            fos.flush()
            fos.fd.sync()
        }

        runCatching {
            Files.move(
                tempFile.toPath(),
                readyFile.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING
            )
        }.getOrElse {
            if (!tempFile.renameTo(readyFile)) {
                tempFile.copyTo(readyFile, overwrite = true)
                tempFile.delete()
            }
        }
    }

    companion object {
        const val LIGHT_TEMP_FILE = "light_ready.tmp"
        const val DARK_TEMP_FILE = "dark_ready.tmp"
        const val LIGHT_READY_FILE = "light_ready.png"
        const val DARK_READY_FILE = "dark_ready.png"

        fun computeAssetHash(
            sourceUri: String,
            dimmingPercent: Float,
            target: WallpaperTarget,
            edit: StaticImageEdit = StaticImageEdit()
        ): String {
            val dimInt = (dimmingPercent.coerceIn(0f, 0.60f) * 100f).roundToInt()
            val payload = "$sourceUri|$dimInt|${target.name}|${edit.signature()}"
            val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { byte -> "%02x".format(byte) }
        }
    }
}

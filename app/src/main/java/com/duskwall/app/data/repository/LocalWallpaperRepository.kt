package com.duskwall.app.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.duskwall.app.data.local.LocalMediaManager
import com.duskwall.app.data.local.VideoMetadataInspector
import com.duskwall.app.data.local.db.LocalWallpaperDao
import com.duskwall.app.data.local.db.LocalWallpaperEntity
import com.duskwall.app.data.preferences.DuskWallPreferencesRepository
import com.duskwall.app.domain.model.LocalMediaType
import com.duskwall.app.domain.model.LocalWallpaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class LocalWallpaperRepository(
    private val context: Context,
    private val localWallpaperDao: LocalWallpaperDao,
    private val preferencesRepository: DuskWallPreferencesRepository,
    private val localMediaManager: LocalMediaManager,
    private val videoMetadataInspector: VideoMetadataInspector
) {
    fun observeLocalWallpapers(): Flow<List<LocalWallpaper>> {
        return localWallpaperDao.observeAll().map { list ->
            list.map { it.toDomain() }
        }
    }

    suspend fun recordLocalWallpaper(
        uri: Uri,
        isPersistableUri: Boolean,
        mediaType: LocalMediaType = LocalMediaType.IMAGE,
        thumbnailUri: String? = null,
        durationMs: Long? = null,
        width: Int? = null,
        height: Int? = null
    ) = withContext(Dispatchers.IO) {
        val uriString = uri.toString()
        val now = System.currentTimeMillis()
        val existing = localWallpaperDao.getByUri(uriString)
        val displayName = existing?.displayName ?: resolveDisplayName(uri)

        localWallpaperDao.upsert(
            LocalWallpaperEntity(
                uri = uriString,
                displayName = displayName,
                isPersistableUri = isPersistableUri || (existing?.isPersistableUri == true),
                isFavorite = existing?.isFavorite ?: false,
                addedAtEpochMs = existing?.addedAtEpochMs ?: now,
                lastUsedAtEpochMs = now,
                mediaType = if (mediaType == LocalMediaType.VIDEO) {
                    LocalWallpaperEntity.MEDIA_TYPE_VIDEO
                } else {
                    LocalWallpaperEntity.MEDIA_TYPE_IMAGE
                },
                thumbnailUri = thumbnailUri ?: existing?.thumbnailUri,
                durationMs = durationMs ?: existing?.durationMs,
                width = width ?: existing?.width,
                height = height ?: existing?.height
            )
        )
    }

    suspend fun toggleFavorite(uri: String): Boolean {
        val existing = localWallpaperDao.getByUri(uri) ?: return false
        val newState = !existing.isFavorite
        localWallpaperDao.setFavorite(uri, newState)
        return newState
    }

    suspend fun removeLocalWallpaper(uri: String) = withContext(Dispatchers.IO) {
        val existing = localWallpaperDao.getByUri(uri)
        localWallpaperDao.deleteByUri(uri)

        val prefs = preferencesRepository.getSnapshot()
        val stillInActiveSlot = prefs.lightSlot.imageUri == uri ||
            prefs.darkSlot.imageUri == uri ||
            prefs.liveLightSlot.videoUri == uri ||
            prefs.liveDarkSlot.videoUri == uri
        if (!stillInActiveSlot) {
            localMediaManager.deleteOwnedFileIfAny(uri)
            videoMetadataInspector.deleteThumbnailIfOwned(existing?.thumbnailUri)
            if (existing?.isPersistableUri == true) {
                runCatching {
                    context.contentResolver.releasePersistableUriPermission(
                        Uri.parse(uri),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
        }
    }

    suspend fun isSavedInLocalHistory(uri: String?): Boolean {
        if (uri.isNullOrBlank()) return false
        return localWallpaperDao.getByUri(uri) != null
    }

    private fun resolveDisplayName(uri: Uri): String? {
        if (uri.scheme == "file") {
            return uri.lastPathSegment
        }
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull() ?: uri.lastPathSegment
    }
}

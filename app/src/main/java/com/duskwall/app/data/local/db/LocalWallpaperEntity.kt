package com.duskwall.app.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.duskwall.app.domain.model.LocalMediaType
import com.duskwall.app.domain.model.LocalWallpaper

@Entity(tableName = "local_wallpapers")
data class LocalWallpaperEntity(
    @PrimaryKey val uri: String,
    val displayName: String?,
    val isPersistableUri: Boolean,
    val isFavorite: Boolean = false,
    val addedAtEpochMs: Long,
    val lastUsedAtEpochMs: Long,
    val mediaType: String = MEDIA_TYPE_IMAGE,
    val thumbnailUri: String? = null,
    val durationMs: Long? = null,
    val width: Int? = null,
    val height: Int? = null
) {
    fun toDomain(): LocalWallpaper = LocalWallpaper(
        uri = uri,
        displayName = displayName,
        isPersistableUri = isPersistableUri,
        isFavorite = isFavorite,
        addedAtEpochMs = addedAtEpochMs,
        lastUsedAtEpochMs = lastUsedAtEpochMs,
        mediaType = if (mediaType == MEDIA_TYPE_VIDEO) LocalMediaType.VIDEO else LocalMediaType.IMAGE,
        thumbnailUri = thumbnailUri,
        durationMs = durationMs,
        width = width,
        height = height
    )

    companion object {
        const val MEDIA_TYPE_IMAGE = "IMAGE"
        const val MEDIA_TYPE_VIDEO = "VIDEO"
    }
}

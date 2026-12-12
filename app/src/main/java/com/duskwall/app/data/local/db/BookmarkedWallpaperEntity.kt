package com.duskwall.app.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.duskwall.app.domain.model.SavedUnsplashWallpaper
import com.duskwall.app.domain.model.UnsplashPhoto

@Entity(tableName = "bookmarked_wallpapers")
data class BookmarkedWallpaperEntity(
    @PrimaryKey val photoId: String,
    val description: String?,
    val photographerName: String,
    val photographerUsername: String,
    val photographerProfileUrl: String,
    val thumbUrl: String,
    val regularUrl: String,
    val fullUrl: String,
    val downloadLocationUrl: String,
    val colorHex: String?,
    val width: Int,
    val height: Int,
    val savedAtEpochMs: Long,
    val isFavorite: Boolean = false
) {
    fun toDomain(): UnsplashPhoto = UnsplashPhoto(
        id = photoId,
        description = description,
        photographerName = photographerName,
        photographerUsername = photographerUsername,
        photographerProfileUrl = photographerProfileUrl,
        thumbUrl = thumbUrl,
        regularUrl = regularUrl,
        fullUrl = fullUrl,
        downloadLocationUrl = downloadLocationUrl,
        colorHex = colorHex,
        width = width,
        height = height
    )

    fun toSavedDomain(): SavedUnsplashWallpaper = SavedUnsplashWallpaper(
        photo = toDomain(),
        isFavorite = isFavorite
    )

    companion object {
        fun fromDomain(
            photo: UnsplashPhoto,
            savedAtEpochMs: Long = System.currentTimeMillis(),
            isFavorite: Boolean = false
        ): BookmarkedWallpaperEntity {
            return BookmarkedWallpaperEntity(
                photoId = photo.id,
                description = photo.description,
                photographerName = photo.photographerName,
                photographerUsername = photo.photographerUsername,
                photographerProfileUrl = photo.photographerProfileUrl,
                thumbUrl = photo.thumbUrl,
                regularUrl = photo.regularUrl,
                fullUrl = photo.fullUrl,
                downloadLocationUrl = photo.downloadLocationUrl,
                colorHex = photo.colorHex,
                width = photo.width,
                height = photo.height,
                savedAtEpochMs = savedAtEpochMs,
                isFavorite = isFavorite
            )
        }
    }
}

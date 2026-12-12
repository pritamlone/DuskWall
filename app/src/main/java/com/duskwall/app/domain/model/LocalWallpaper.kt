package com.duskwall.app.domain.model

enum class LocalMediaType {
    IMAGE,
    VIDEO
}

data class LocalWallpaper(
    val uri: String,
    val displayName: String?,
    val isPersistableUri: Boolean,
    val isFavorite: Boolean,
    val addedAtEpochMs: Long,
    val lastUsedAtEpochMs: Long,
    val mediaType: LocalMediaType = LocalMediaType.IMAGE,
    val thumbnailUri: String? = null,
    val durationMs: Long? = null,
    val width: Int? = null,
    val height: Int? = null
)

package com.duskwall.app.domain.model

data class WallpaperSlotConfig(
    val imageUri: String? = null,
    val folderUri: String? = null,
    val photographerName: String? = null,
    val photographerUrl: String? = null,
    val edit: StaticImageEdit = StaticImageEdit()
) {
    val isFolderMode: Boolean
        get() = !folderUri.isNullOrBlank()

    val isConfigured: Boolean
        get() = !imageUri.isNullOrBlank() || !folderUri.isNullOrBlank()
}

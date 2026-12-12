package com.duskwall.app.data.remote

import com.duskwall.app.domain.model.UnsplashPhoto
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UnsplashSearchResponse(
    val total: Int = 0,
    @SerialName("total_pages") val totalPages: Int = 0,
    val results: List<UnsplashPhotoDto> = emptyList()
)

@Serializable
data class UnsplashPhotoDto(
    val id: String,
    @SerialName("alt_description") val altDescription: String? = null,
    val description: String? = null,
    val width: Int = 1080,
    val height: Int = 1920,
    val color: String? = null,
    val urls: UnsplashPhotoUrlsDto,
    val links: UnsplashPhotoLinksDto,
    val user: UnsplashUserDto
) {
    fun toDomain(): UnsplashPhoto {
        val rawProfile = user.links.html.ifBlank {
            "https://unsplash.com/@${user.username}"
        }
        return UnsplashPhoto(
            id = id,
            description = altDescription ?: description,
            photographerName = user.name.ifBlank { user.username },
            photographerUsername = user.username,
            photographerProfileUrl = rawProfile,
            thumbUrl = urls.small,
            regularUrl = urls.regular,
            fullUrl = urls.full.ifBlank { urls.regular },
            downloadLocationUrl = links.downloadLocation,
            colorHex = color,
            width = width,
            height = height
        )
    }
}

@Serializable
data class UnsplashPhotoUrlsDto(
    val raw: String = "",
    val full: String = "",
    val regular: String = "",
    val small: String = "",
    val thumb: String = ""
)

@Serializable
data class UnsplashPhotoLinksDto(
    val html: String = "",
    @SerialName("download_location") val downloadLocation: String = ""
)

@Serializable
data class UnsplashUserDto(
    val id: String = "",
    val username: String = "",
    val name: String = "",
    val links: UnsplashUserLinksDto = UnsplashUserLinksDto()
)

@Serializable
data class UnsplashUserLinksDto(
    val html: String = ""
)

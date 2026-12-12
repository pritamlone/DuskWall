package com.duskwall.app.domain.model

data class UnsplashPhoto(
    val id: String,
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
    val height: Int
) {
    val attributionText: String
        get() = "Photo by $photographerName on Unsplash"

    val attributionUrlWithUtm: String
        get() {
            val separator = if (photographerProfileUrl.contains("?")) "&" else "?"
            return "${photographerProfileUrl}${separator}utm_source=duskwall&utm_medium=referral"
        }

    val aspectRatio: Float
        get() = if (width > 0 && height > 0) {
            (width.toFloat() / height.toFloat()).coerceIn(0.45f, 1.5f)
        } else {
            0.7f
        }
}

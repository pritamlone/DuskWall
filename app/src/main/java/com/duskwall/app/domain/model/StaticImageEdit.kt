package com.duskwall.app.domain.model

import kotlin.math.abs

enum class StaticCropPreset(val label: String) {
    SCREEN_FIT("Screen Fit"),
    FILL_CROP("Fill / Crop"),
    FREE("Free"),
    RATIO_9_16("9:16"),
    RATIO_16_9("16:9")
}

data class StaticImageEdit(
    val cropPreset: StaticCropPreset = StaticCropPreset.FILL_CROP,
    val cropScale: Float = 1f,
    val cropOffsetX: Float = 0f,
    val cropOffsetY: Float = 0f,
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val blurRadius: Float = 0f
) {
    val normalizedRotation: Int
        get() = normalizeRotationDegrees(rotationDegrees)

    val hasCustomCropOrOrientation: Boolean
        get() = cropPreset != StaticCropPreset.FILL_CROP ||
            abs(cropScale - 1f) > 0.01f ||
            abs(cropOffsetX) > 0.005f ||
            abs(cropOffsetY) > 0.005f ||
            normalizedRotation != 0 ||
            flipHorizontal ||
            flipVertical

    val hasCustomAdjustments: Boolean
        get() = abs(brightness) > 0.005f ||
            abs(contrast - 1f) > 0.005f ||
            abs(saturation - 1f) > 0.005f ||
            blurRadius > 0.25f

    val hasCustomEdits: Boolean
        get() = hasCustomCropOrOrientation || hasCustomAdjustments

    fun clamped(): StaticImageEdit {
        val minScale = if (cropPreset == StaticCropPreset.FREE) MIN_FREE_SCALE else 1f
        return copy(
            cropScale = cropScale.coerceIn(minScale, MAX_CROP_SCALE),
            cropOffsetX = cropOffsetX.coerceIn(-MAX_CROP_OFFSET, MAX_CROP_OFFSET),
            cropOffsetY = cropOffsetY.coerceIn(-MAX_CROP_OFFSET, MAX_CROP_OFFSET),
            rotationDegrees = normalizedRotation,
            brightness = brightness.coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS),
            contrast = contrast.coerceIn(MIN_CONTRAST, MAX_CONTRAST),
            saturation = saturation.coerceIn(MIN_SATURATION, MAX_SATURATION),
            blurRadius = blurRadius.coerceIn(0f, MAX_BLUR_RADIUS)
        )
    }

    fun signature(): String {
        val c = clamped()
        return buildString {
            append(c.cropPreset.name).append('|')
            append((c.cropScale * 1000).toInt()).append('|')
            append((c.cropOffsetX * 1000).toInt()).append('|')
            append((c.cropOffsetY * 1000).toInt()).append('|')
            append(c.normalizedRotation).append('|')
            append(c.flipHorizontal).append('|')
            append(c.flipVertical).append('|')
            append((c.brightness * 1000).toInt()).append('|')
            append((c.contrast * 1000).toInt()).append('|')
            append((c.saturation * 1000).toInt()).append('|')
            append((c.blurRadius * 100).toInt())
        }
    }

    companion object {
        const val MIN_FREE_SCALE = 0.5f
        const val MAX_CROP_SCALE = 4.0f
        const val MAX_CROP_OFFSET = 3.0f
        const val MIN_BRIGHTNESS = -0.5f
        const val MAX_BRIGHTNESS = 0.5f
        const val MIN_CONTRAST = 0.5f
        const val MAX_CONTRAST = 1.5f
        const val MIN_SATURATION = 0.0f
        const val MAX_SATURATION = 2.0f
        const val MAX_BLUR_RADIUS = 25f

        fun normalizeRotationDegrees(degrees: Int): Int {
            val mod = ((degrees % 360) + 360) % 360
            return when {
                mod < 45 || mod >= 315 -> 0
                mod < 135 -> 90
                mod < 225 -> 180
                else -> 270
            }
        }
    }
}

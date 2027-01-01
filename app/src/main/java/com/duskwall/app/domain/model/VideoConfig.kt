package com.duskwall.app.domain.model

enum class VideoScalingMode(val label: String) {
    FILL("Fill"),
    FIT("Fit")
}

enum class VideoBlurStyle(val label: String) {
    NORMAL("Normal"),
    LIQUID_GLASS("Liquid Glass");

    companion object {
        fun fromName(name: String?): VideoBlurStyle {
            return entries.firstOrNull { it.name == name } ?: NORMAL
        }
    }
}

enum class VideoPlaybackSpeed(val multiplier: Float, val label: String) {
    SPEED_0_5(0.5f, "0.5x"),
    SPEED_0_75(0.75f, "0.75x"),
    SPEED_1_0(1.0f, "1.0x"),
    SPEED_1_25(1.25f, "1.25x");

    companion object {
        fun fromMultiplier(value: Float): VideoPlaybackSpeed {
            return entries.minByOrNull { kotlin.math.abs(it.multiplier - value) } ?: SPEED_1_0
        }
    }
}

data class VideoTransformEdits(
    val trimStartMs: Long = 0L,
    val trimEndMs: Long? = null,
    val cropPreset: StaticCropPreset = StaticCropPreset.FILL_CROP,
    val cropScale: Float = 1f,
    val cropOffsetX: Float = 0f,
    val cropOffsetY: Float = 0f,
    val rotationDegrees: Int = 0,
    val isMirrored: Boolean = false,
    val flipVertical: Boolean = false,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val blurRadius: Float = 0f,
    val blurStyle: VideoBlurStyle = VideoBlurStyle.NORMAL
)

data class VideoSlotConfig(
    val videoUri: String? = null,
    val folderUri: String? = null,
    val thumbnailUri: String? = null,
    val durationMs: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long? = null,
    val cropPreset: StaticCropPreset = StaticCropPreset.FILL_CROP,
    val cropScale: Float = 1f,
    val cropOffsetX: Float = 0f,
    val cropOffsetY: Float = 0f,
    val rotationDegrees: Int = 0,
    val isMirrored: Boolean = false,
    val flipVertical: Boolean = false,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val blurRadius: Float = 0f,
    val blurStyle: VideoBlurStyle = VideoBlurStyle.NORMAL
) {
    val isFolderMode: Boolean
        get() = !folderUri.isNullOrBlank()

    val isConfigured: Boolean
        get() = !videoUri.isNullOrBlank() || !folderUri.isNullOrBlank()

    val normalizedRotation: Int
        get() = normalizeRotationDegrees(rotationDegrees)

    val hasCustomTrim: Boolean
        get() {
            val end = trimEndMs
            val hasCustomEnd = end != null && end > trimStartMs + MIN_TRIM_DURATION_MS &&
                (durationMs == null || end < durationMs - 250L)
            return trimStartMs > 0L || hasCustomEnd
        }

    val hasCustomCrop: Boolean
        get() = cropPreset != StaticCropPreset.FILL_CROP ||
            kotlin.math.abs(cropScale - 1f) > 0.01f ||
            kotlin.math.abs(cropOffsetX) > 0.01f ||
            kotlin.math.abs(cropOffsetY) > 0.01f

    val hasCustomAdjustments: Boolean
        get() = kotlin.math.abs(brightness) > 0.005f ||
            kotlin.math.abs(contrast - 1f) > 0.005f ||
            kotlin.math.abs(saturation - 1f) > 0.005f ||
            blurRadius > 0.25f ||
            blurStyle != VideoBlurStyle.NORMAL

    val hasCustomTransform: Boolean
        get() = hasCustomTrim ||
            hasCustomCrop ||
            normalizedRotation != 0 ||
            isMirrored ||
            flipVertical ||
            hasCustomAdjustments

    val effectiveDurationMs: Long?
        get() {
            val rawEnd = when {
                durationMs != null && trimEndMs != null -> trimEndMs.coerceAtMost(durationMs)
                trimEndMs != null -> trimEndMs
                else -> durationMs
            } ?: return null
            return (rawEnd - trimStartMs).coerceAtLeast(0L)
        }

    val exceedsDurationLimit: Boolean
        get() = (effectiveDurationMs ?: 0L) > MAX_RECOMMENDED_DURATION_MS

    val exceedsResolutionLimit: Boolean
        get() {
            val w = width ?: return false
            val h = height ?: return false
            val shortSide = minOf(w, h)
            val longSide = maxOf(w, h)
            return shortSide > 1080 || longSide > 1920
        }

    val exceedsRecommendedLimits: Boolean
        get() = exceedsDurationLimit || exceedsResolutionLimit

    val metadataSummary: String?
        get() {
            val sec = effectiveDurationMs?.let { ((it + 500L) / 1000L).coerceAtLeast(1L) }
            val res = if (width != null && height != null && width > 0 && height > 0) {
                "${width}×${height}"
            } else {
                null
            }
            return when {
                sec != null && res != null -> "${sec}s • $res"
                sec != null -> "${sec}s"
                res != null -> res
                else -> null
            }
        }

    companion object {
        const val MAX_RECOMMENDED_DURATION_MS = 30_000L
        const val MIN_TRIM_DURATION_MS = 500L
        const val MAX_CROP_SCALE = 3.0f
        const val MAX_CROP_OFFSET = 1.5f

        fun normalizeRotationDegrees(degrees: Int): Int {
            val wrapped = ((degrees % 360) + 360) % 360
            return when {
                wrapped < 45 -> 0
                wrapped < 135 -> 90
                wrapped < 225 -> 180
                wrapped < 315 -> 270
                else -> 0
            }
        }
    }
}

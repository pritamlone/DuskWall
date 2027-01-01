package com.duskwall.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoConfigTest {

    @Test
    fun `effectiveDurationMs and hasCustomTrim compute trimmed bounds`() {
        val defaultSlot = VideoSlotConfig(videoUri = "content://test/1", durationMs = 12_000L)
        assertFalse(defaultSlot.hasCustomTrim)
        assertEquals(12_000L, defaultSlot.effectiveDurationMs)

        val trimmedSlot = defaultSlot.copy(trimStartMs = 2_000L, trimEndMs = 8_000L)
        assertTrue(trimmedSlot.hasCustomTrim)
        assertEquals(6_000L, trimmedSlot.effectiveDurationMs)
    }

    @Test
    fun `hasCustomCrop detects scale or offset adjustments`() {
        val uncropped = VideoSlotConfig(videoUri = "content://test/2")
        assertFalse(uncropped.hasCustomCrop)
        assertFalse(uncropped.hasCustomTransform)

        assertTrue(uncropped.copy(cropScale = 1.5f).hasCustomCrop)
        assertTrue(uncropped.copy(cropOffsetX = 0.25f).hasCustomCrop)
        assertTrue(uncropped.copy(cropOffsetY = -0.15f).hasCustomCrop)
        assertTrue(uncropped.copy(cropPreset = StaticCropPreset.RATIO_9_16).hasCustomCrop)
        assertTrue(uncropped.copy(rotationDegrees = 90).hasCustomTransform)
        assertTrue(uncropped.copy(isMirrored = true).hasCustomTransform)
        assertTrue(uncropped.copy(flipVertical = true).hasCustomTransform)
        assertTrue(uncropped.copy(brightness = 0.15f).hasCustomAdjustments)
        assertTrue(uncropped.copy(contrast = 1.25f).hasCustomAdjustments)
        assertTrue(uncropped.copy(saturation = 0.5f).hasCustomAdjustments)
        assertTrue(uncropped.copy(blurRadius = 8f).hasCustomAdjustments)
        assertTrue(uncropped.copy(blurStyle = VideoBlurStyle.LIQUID_GLASS).hasCustomAdjustments)
        assertEquals(VideoBlurStyle.NORMAL, VideoBlurStyle.fromName(null))
        assertEquals(VideoBlurStyle.NORMAL, VideoBlurStyle.fromName("UNKNOWN"))
        assertEquals(VideoBlurStyle.LIQUID_GLASS, VideoBlurStyle.fromName("LIQUID_GLASS"))
    }

    @Test
    fun `normalizeRotationDegrees wraps 360 to 0 and snaps quadrants`() {
        assertEquals(0, VideoSlotConfig.normalizeRotationDegrees(0))
        assertEquals(90, VideoSlotConfig.normalizeRotationDegrees(90))
        assertEquals(180, VideoSlotConfig.normalizeRotationDegrees(180))
        assertEquals(270, VideoSlotConfig.normalizeRotationDegrees(270))
        assertEquals(0, VideoSlotConfig.normalizeRotationDegrees(360))
        assertEquals(270, VideoSlotConfig.normalizeRotationDegrees(-90))
    }
}

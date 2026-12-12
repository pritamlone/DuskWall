package com.duskwall.app.wallpaper

import android.app.WallpaperManager
import com.duskwall.app.domain.model.DuskWallPreferences
import com.duskwall.app.domain.model.StaticCropPreset
import com.duskwall.app.domain.model.StaticImageEdit
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.VideoPlaybackSpeed
import com.duskwall.app.domain.model.VideoSlotConfig
import com.duskwall.app.domain.model.WallpaperSlotConfig
import com.duskwall.app.domain.model.WallpaperTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperEngineTest {

    @Test
    fun `calculateInSampleSize downsamples 4k image to 1080x2400 safely`() {
        val sample = WallpaperEngine.calculateInSampleSize(
            width = 4096,
            height = 4096,
            reqWidth = 1080,
            reqHeight = 2400
        )
        assertEquals(1, sample)

        val hugeSample = WallpaperEngine.calculateInSampleSize(
            width = 8000,
            height = 8000,
            reqWidth = 1080,
            reqHeight = 1920
        )
        assertEquals(4, hugeSample)
    }

    @Test
    fun `assetHash changes when dimming or target changes`() {
        val baseDarkHash = WallpaperCacheManager.computeAssetHash(
            sourceUri = "file:///dark.jpg",
            dimmingPercent = 0.20f,
            target = WallpaperTarget.BOTH
        )
        val dimmedMoreHash = WallpaperCacheManager.computeAssetHash(
            sourceUri = "file:///dark.jpg",
            dimmingPercent = 0.40f,
            target = WallpaperTarget.BOTH
        )
        val homeOnlyHash = WallpaperCacheManager.computeAssetHash(
            sourceUri = "file:///dark.jpg",
            dimmingPercent = 0.20f,
            target = WallpaperTarget.HOME_ONLY
        )

        assertNotEquals(baseDarkHash, dimmedMoreHash)
        assertNotEquals(baseDarkHash, homeOnlyHash)
    }

    @Test
    fun `target-aware tracking detects stale target or mode`() {
        val hash = "abc123"
        val homeOnlyApplied = DuskWallPreferences(
            darkSlot = WallpaperSlotConfig(imageUri = "file:///dark.jpg"),
            darkAssetHash = hash,
            target = WallpaperTarget.BOTH,
            lastAppliedMode = ThemeMode.DARK,
            lastAppliedAssetHash = hash,
            lastAppliedHomeMode = ThemeMode.DARK,
            lastAppliedHomeHash = hash,
            lastAppliedLockMode = null,
            lastAppliedLockHash = null
        )

        assertTrue(homeOnlyApplied.isAlreadyApplied(ThemeMode.DARK, hash, WallpaperTarget.HOME_ONLY))
        assertFalse(homeOnlyApplied.isAlreadyApplied(ThemeMode.DARK, hash, WallpaperTarget.LOCK_ONLY))
        assertFalse(homeOnlyApplied.isAlreadyApplied(ThemeMode.DARK, hash, WallpaperTarget.BOTH))
        assertFalse(homeOnlyApplied.isAlreadyApplied(ThemeMode.LIGHT, hash, WallpaperTarget.HOME_ONLY))
    }

    @Test
    fun `videoSlotConfig detects 30s and 1080p recommendation limits accurately`() {
        val portrait1080 = VideoSlotConfig(
            videoUri = "content://video/1",
            durationMs = 15_000L,
            width = 1080,
            height = 1920
        )
        assertFalse(portrait1080.exceedsRecommendedLimits)
        assertEquals("15s • 1080×1920", portrait1080.metadataSummary)

        val longClip = portrait1080.copy(durationMs = 35_000L)
        assertTrue(longClip.exceedsDurationLimit)
        assertTrue(longClip.exceedsRecommendedLimits)

        val fourKClip = portrait1080.copy(width = 2160, height = 3840)
        assertTrue(fourKClip.exceedsResolutionLimit)
        assertTrue(fourKClip.exceedsRecommendedLimits)

        assertEquals(VideoPlaybackSpeed.SPEED_0_75, VideoPlaybackSpeed.fromMultiplier(0.75f))
    }

    @Test
    fun `wallpaperTarget maps strictly to isolated WallpaperManager flags`() {
        assertEquals(WallpaperManager.FLAG_SYSTEM, WallpaperTarget.HOME_ONLY.toWallpaperFlags())
        assertEquals(WallpaperManager.FLAG_LOCK, WallpaperTarget.LOCK_ONLY.toWallpaperFlags())
        assertEquals(
            WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK,
            WallpaperTarget.BOTH.toWallpaperFlags()
        )
    }

    @Test
    fun `staticImageEdit updates assetHash and computes aspect frame bounds`() {
        val baseEdit = StaticImageEdit()
        val edited = StaticImageEdit(
            cropPreset = StaticCropPreset.RATIO_16_9,
            rotationDegrees = 90,
            flipHorizontal = true,
            brightness = 0.2f,
            blurRadius = 8f
        )
        assertFalse(baseEdit.hasCustomEdits)
        assertTrue(edited.hasCustomEdits)

        val h1 = WallpaperCacheManager.computeAssetHash("file:///a.jpg", 0.1f, WallpaperTarget.BOTH, baseEdit)
        val h2 = WallpaperCacheManager.computeAssetHash("file:///a.jpg", 0.1f, WallpaperTarget.BOTH, edited)
        assertNotEquals(h1, h2)

        val (fw169, fh169) = WallpaperEngine.computeStaticFrameSize(
            StaticCropPreset.RATIO_16_9,
            1080f,
            1920f
        )
        assertEquals(1080f, fw169, 0.1f)
        assertEquals(607.5f, fh169, 0.1f)
    }
}

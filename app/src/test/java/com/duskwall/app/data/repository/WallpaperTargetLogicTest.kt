package com.duskwall.app.data.repository

import com.duskwall.app.domain.model.WallpaperTarget
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperTargetLogicTest {

    @Test
    fun `matches exact target when neither screen is live returns false`() {
        WallpaperTarget.entries.forEach { target ->
            assertFalse(
                WallpaperRepository.doesSystemLiveStateMatchTarget(
                    requestedTarget = target,
                    activeOnHome = false,
                    activeOnLock = false,
                    isApi34OrHigher = true
                )
            )
        }
    }

    @Test
    fun `home active only matches HOME_ONLY and opens chooser for LOCK_ONLY and BOTH`() {
        assertTrue(
            WallpaperRepository.doesSystemLiveStateMatchTarget(
                requestedTarget = WallpaperTarget.HOME_ONLY,
                activeOnHome = true,
                activeOnLock = false,
                isApi34OrHigher = true
            )
        )
        assertFalse(
            WallpaperRepository.doesSystemLiveStateMatchTarget(
                requestedTarget = WallpaperTarget.LOCK_ONLY,
                activeOnHome = true,
                activeOnLock = false,
                isApi34OrHigher = true
            )
        )
        assertFalse(
            WallpaperRepository.doesSystemLiveStateMatchTarget(
                requestedTarget = WallpaperTarget.BOTH,
                activeOnHome = true,
                activeOnLock = false,
                isApi34OrHigher = true
            )
        )
    }

    @Test
    fun `lock active only matches LOCK_ONLY and opens chooser for HOME_ONLY and BOTH`() {
        assertFalse(
            WallpaperRepository.doesSystemLiveStateMatchTarget(
                requestedTarget = WallpaperTarget.HOME_ONLY,
                activeOnHome = false,
                activeOnLock = true,
                isApi34OrHigher = true
            )
        )
        assertTrue(
            WallpaperRepository.doesSystemLiveStateMatchTarget(
                requestedTarget = WallpaperTarget.LOCK_ONLY,
                activeOnHome = false,
                activeOnLock = true,
                isApi34OrHigher = true
            )
        )
        assertFalse(
            WallpaperRepository.doesSystemLiveStateMatchTarget(
                requestedTarget = WallpaperTarget.BOTH,
                activeOnHome = false,
                activeOnLock = true,
                isApi34OrHigher = true
            )
        )
    }

    @Test
    fun `both active matches BOTH and opens chooser when switching to single screen`() {
        assertTrue(
            WallpaperRepository.doesSystemLiveStateMatchTarget(
                requestedTarget = WallpaperTarget.BOTH,
                activeOnHome = true,
                activeOnLock = true,
                isApi34OrHigher = true
            )
        )
        assertFalse(
            WallpaperRepository.doesSystemLiveStateMatchTarget(
                requestedTarget = WallpaperTarget.HOME_ONLY,
                activeOnHome = true,
                activeOnLock = true,
                isApi34OrHigher = true
            )
        )
        assertFalse(
            WallpaperRepository.doesSystemLiveStateMatchTarget(
                requestedTarget = WallpaperTarget.LOCK_ONLY,
                activeOnHome = true,
                activeOnLock = true,
                isApi34OrHigher = true
            )
        )
    }

    @Test
    fun `pre-api34 respects lastConfirmedLiveTarget when switching between HOME_ONLY and BOTH`() {
        assertFalse(
            WallpaperRepository.doesSystemLiveStateMatchTarget(
                requestedTarget = WallpaperTarget.BOTH,
                activeOnHome = true,
                activeOnLock = true,
                isApi34OrHigher = false,
                lastConfirmedLiveTarget = WallpaperTarget.HOME_ONLY
            )
        )
        assertTrue(
            WallpaperRepository.doesSystemLiveStateMatchTarget(
                requestedTarget = WallpaperTarget.BOTH,
                activeOnHome = true,
                activeOnLock = true,
                isApi34OrHigher = false,
                lastConfirmedLiveTarget = WallpaperTarget.BOTH
            )
        )
    }
}

package com.duskwall.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LivePlaybackStateTest {

    @Test
    fun encodeAndDecodeRoundTripPreservesPausedAndPosition() {
        val pausedState = LivePlaybackState(isPaused = true, positionMs = 12_345L)
        assertEquals("true:12345", pausedState.encode())
        assertEquals(pausedState, LivePlaybackState.decode(pausedState.encode()))

        val playingState = LivePlaybackState(isPaused = false, positionMs = 4_500L)
        assertEquals("false:4500", playingState.encode())
        assertEquals(playingState, LivePlaybackState.decode(playingState.encode()))
    }

    @Test
    fun decodeFallsBackSafelyForNullOrMalformedInput() {
        assertEquals(LivePlaybackState(), LivePlaybackState.decode(null))
        assertEquals(LivePlaybackState(), LivePlaybackState.decode(""))
        assertEquals(LivePlaybackState(), LivePlaybackState.decode("invalid"))
        assertEquals(LivePlaybackState(), LivePlaybackState.decode("maybe:100"))
        assertEquals(
            LivePlaybackState(isPaused = true, positionMs = 0L),
            LivePlaybackState.decode("true:-500")
        )
    }

    @Test
    fun lightAndDarkPlaybackStatesRemainStrictlyIsolated() {
        val initial = DuskWallPreferences()
        assertFalse(initial.livePlaybackStateFor(ThemeMode.LIGHT).isPaused)
        assertEquals(0L, initial.livePlaybackStateFor(ThemeMode.LIGHT).positionMs)
        assertFalse(initial.livePlaybackStateFor(ThemeMode.DARK).isPaused)
        assertEquals(0L, initial.livePlaybackStateFor(ThemeMode.DARK).positionMs)

        val afterLightPaused = initial.withLivePlaybackState(
            mode = ThemeMode.LIGHT,
            state = LivePlaybackState(isPaused = true, positionMs = 8_200L)
        )
        assertTrue(afterLightPaused.livePlaybackStateFor(ThemeMode.LIGHT).isPaused)
        assertEquals(8_200L, afterLightPaused.livePlaybackStateFor(ThemeMode.LIGHT).positionMs)
        // Dark mode remains untouched
        assertFalse(afterLightPaused.livePlaybackStateFor(ThemeMode.DARK).isPaused)
        assertEquals(0L, afterLightPaused.livePlaybackStateFor(ThemeMode.DARK).positionMs)

        val afterDarkScrubbed = afterLightPaused.withLivePlaybackState(
            mode = ThemeMode.DARK,
            state = LivePlaybackState(isPaused = false, positionMs = 15_750L)
        )
        // Light mode remains untouched
        assertTrue(afterDarkScrubbed.livePlaybackStateFor(ThemeMode.LIGHT).isPaused)
        assertEquals(8_200L, afterDarkScrubbed.livePlaybackStateFor(ThemeMode.LIGHT).positionMs)
        // Dark mode updated independently
        assertFalse(afterDarkScrubbed.livePlaybackStateFor(ThemeMode.DARK).isPaused)
        assertEquals(15_750L, afterDarkScrubbed.livePlaybackStateFor(ThemeMode.DARK).positionMs)
    }
}

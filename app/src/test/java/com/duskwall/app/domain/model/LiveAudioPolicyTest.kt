package com.duskwall.app.domain.model

import android.media.AudioDeviceInfo
import android.media.AudioManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveAudioPolicyTest {

    private val speakerOnly = LiveAudioPolicy.OutputCapabilities(
        hasBluetooth = false,
        hasWiredHeadset = false
    )
    private val bluetoothConnected = LiveAudioPolicy.OutputCapabilities(
        hasBluetooth = true,
        hasWiredHeadset = false
    )
    private val wiredConnected = LiveAudioPolicy.OutputCapabilities(
        hasBluetooth = false,
        hasWiredHeadset = true
    )

    @Test
    fun `master audio toggle off forces zero volume`() {
        val prefs = DuskWallPreferences(isLiveAudioEnabled = false, liveAudioVolume = 0.9f)
        val volume = LiveAudioPolicy.resolveEffectiveVolume(
            prefs = prefs,
            outputCapabilities = speakerOnly,
            isExternalMediaPlaying = false,
            isCallActive = false,
            ringerMode = AudioManager.RINGER_MODE_NORMAL
        )
        assertEquals(0f, volume, 0.0001f)
    }

    @Test
    fun `audio enabled returns configured slider volume on normal speaker`() {
        val prefs = DuskWallPreferences(isLiveAudioEnabled = true, liveAudioVolume = 0.65f)
        val volume = LiveAudioPolicy.resolveEffectiveVolume(
            prefs = prefs,
            outputCapabilities = speakerOnly,
            isExternalMediaPlaying = false,
            isCallActive = false,
            ringerMode = AudioManager.RINGER_MODE_NORMAL
        )
        assertEquals(0.65f, volume, 0.0001f)
    }

    @Test
    fun `media playback and silent ringer rules mute wallpaper audio`() {
        val prefs = DuskWallPreferences(
            isLiveAudioEnabled = true,
            liveAudioVolume = 0.8f,
            liveAudioMuteWhenMediaPlaying = true,
            liveAudioMuteInSilentOrVibrate = true
        )
        assertEquals(
            0f,
            LiveAudioPolicy.resolveEffectiveVolume(
                prefs = prefs,
                outputCapabilities = speakerOnly,
                isExternalMediaPlaying = true,
                isCallActive = false,
                ringerMode = AudioManager.RINGER_MODE_NORMAL
            ),
            0.0001f
        )
        assertEquals(
            0f,
            LiveAudioPolicy.resolveEffectiveVolume(
                prefs = prefs,
                outputCapabilities = speakerOnly,
                isExternalMediaPlaying = false,
                isCallActive = false,
                ringerMode = AudioManager.RINGER_MODE_VIBRATE
            ),
            0.0001f
        )
        assertEquals(
            0f,
            LiveAudioPolicy.resolveEffectiveVolume(
                prefs = prefs,
                outputCapabilities = speakerOnly,
                isExternalMediaPlaying = false,
                isCallActive = true,
                ringerMode = AudioManager.RINGER_MODE_NORMAL
            ),
            0.0001f
        )
    }

    @Test
    fun `output routing filters mute bluetooth wired and speaker independently`() {
        val headphonesOnlyPrefs = DuskWallPreferences(
            isLiveAudioEnabled = true,
            liveAudioVolume = 0.75f,
            liveAudioMuteOnBluetooth = false,
            liveAudioMuteOnWiredHeadset = false,
            liveAudioMuteOnPhoneSpeaker = true
        )
        assertEquals(
            0f,
            LiveAudioPolicy.resolveEffectiveVolume(
                prefs = headphonesOnlyPrefs,
                outputCapabilities = speakerOnly,
                isExternalMediaPlaying = false,
                isCallActive = false,
                ringerMode = AudioManager.RINGER_MODE_NORMAL
            ),
            0.0001f
        )
        assertEquals(
            0.75f,
            LiveAudioPolicy.resolveEffectiveVolume(
                prefs = headphonesOnlyPrefs,
                outputCapabilities = bluetoothConnected,
                isExternalMediaPlaying = false,
                isCallActive = false,
                ringerMode = AudioManager.RINGER_MODE_NORMAL
            ),
            0.0001f
        )
        assertEquals(
            0.75f,
            LiveAudioPolicy.resolveEffectiveVolume(
                prefs = headphonesOnlyPrefs,
                outputCapabilities = wiredConnected,
                isExternalMediaPlaying = false,
                isCallActive = false,
                ringerMode = AudioManager.RINGER_MODE_NORMAL
            ),
            0.0001f
        )

        val muteExternalOutputsPrefs = DuskWallPreferences(
            isLiveAudioEnabled = true,
            liveAudioVolume = 0.5f,
            liveAudioMuteOnBluetooth = true,
            liveAudioMuteOnWiredHeadset = true,
            liveAudioMuteOnPhoneSpeaker = false
        )
        assertEquals(
            0f,
            LiveAudioPolicy.resolveEffectiveVolume(
                prefs = muteExternalOutputsPrefs,
                outputCapabilities = bluetoothConnected,
                isExternalMediaPlaying = false,
                isCallActive = false,
                ringerMode = AudioManager.RINGER_MODE_NORMAL
            ),
            0.0001f
        )
        assertEquals(
            0f,
            LiveAudioPolicy.resolveEffectiveVolume(
                prefs = muteExternalOutputsPrefs,
                outputCapabilities = wiredConnected,
                isExternalMediaPlaying = false,
                isCallActive = false,
                ringerMode = AudioManager.RINGER_MODE_NORMAL
            ),
            0.0001f
        )
        assertTrue(LiveAudioPolicy.isBluetoothType(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP))
        assertTrue(LiveAudioPolicy.isWiredHeadsetType(AudioDeviceInfo.TYPE_USB_HEADSET))
        assertFalse(LiveAudioPolicy.isBluetoothType(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER))
    }
}

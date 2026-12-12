package com.duskwall.app.domain.model

import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

/**
 * Pure audio-routing and mute policy evaluation for DuskWallLiveService.
 * Kept framework-agnostic at the rule level so routing & silent-mode rules
 * can be verified cleanly in JVM unit tests.
 */
object LiveAudioPolicy {

    data class OutputCapabilities(
        val hasBluetooth: Boolean,
        val hasWiredHeadset: Boolean
    ) {
        val isPhoneSpeakerOnly: Boolean
            get() = !hasBluetooth && !hasWiredHeadset
    }

    fun inspectOutputCapabilities(devices: Array<AudioDeviceInfo>): OutputCapabilities {
        var hasBluetooth = false
        var hasWired = false
        for (device in devices) {
            if (!device.isSink) continue
            when {
                isBluetoothType(device.type) -> hasBluetooth = true
                isWiredHeadsetType(device.type) -> hasWired = true
            }
        }
        return OutputCapabilities(
            hasBluetooth = hasBluetooth,
            hasWiredHeadset = hasWired
        )
    }

    fun isBluetoothType(type: Int): Boolean {
        if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        ) {
            return true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                type == AudioDeviceInfo.TYPE_HEARING_AID
            ) {
                return true
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (type == AudioDeviceInfo.TYPE_BLE_BROADCAST) {
                return true
            }
        }
        return false
    }

    fun isWiredHeadsetType(type: Int): Boolean {
        return type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            type == AudioDeviceInfo.TYPE_USB_HEADSET ||
            type == AudioDeviceInfo.TYPE_LINE_ANALOG ||
            type == AudioDeviceInfo.TYPE_AUX_LINE
    }

    fun isSilentOrVibrateRingerMode(ringerMode: Int): Boolean {
        return ringerMode == AudioManager.RINGER_MODE_SILENT ||
            ringerMode == AudioManager.RINGER_MODE_VIBRATE
    }

    fun resolveEffectiveVolume(
        prefs: DuskWallPreferences,
        outputCapabilities: OutputCapabilities,
        isExternalMediaPlaying: Boolean,
        isCallActive: Boolean,
        ringerMode: Int
    ): Float {
        if (!prefs.isLiveAudioEnabled) return 0f
        val targetVolume = prefs.liveAudioVolume.coerceIn(0f, 1f)
        if (targetVolume <= 0.001f) return 0f
        if (isCallActive) return 0f
        if (prefs.liveAudioMuteWhenMediaPlaying && isExternalMediaPlaying) return 0f
        if (prefs.liveAudioMuteInSilentOrVibrate && isSilentOrVibrateRingerMode(ringerMode)) return 0f

        val mutedByOutput = when {
            outputCapabilities.hasBluetooth && prefs.liveAudioMuteOnBluetooth -> true
            outputCapabilities.hasWiredHeadset && prefs.liveAudioMuteOnWiredHeadset -> true
            outputCapabilities.isPhoneSpeakerOnly && prefs.liveAudioMuteOnPhoneSpeaker -> true
            else -> false
        }
        return if (mutedByOutput) 0f else targetVolume
    }
}

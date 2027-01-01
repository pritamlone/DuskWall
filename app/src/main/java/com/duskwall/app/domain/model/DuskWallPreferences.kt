package com.duskwall.app.domain.model

data class LivePlaybackState(
    val isPaused: Boolean = false,
    val positionMs: Long = 0L
) {
    fun encode(): String = "$isPaused:${positionMs.coerceAtLeast(0L)}"

    companion object {
        fun decode(raw: String?): LivePlaybackState {
            if (raw.isNullOrBlank()) return LivePlaybackState()
            val parts = raw.split(':', limit = 2)
            if (parts.size != 2) return LivePlaybackState()
            val paused = parts[0].toBooleanStrictOrNull() ?: return LivePlaybackState()
            val pos = parts[1].toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            return LivePlaybackState(isPaused = paused, positionMs = pos)
        }
    }
}

data class DuskWallPreferences(
    val lightSlot: WallpaperSlotConfig = WallpaperSlotConfig(),
    val darkSlot: WallpaperSlotConfig = WallpaperSlotConfig(),
    val lightAssetHash: String? = null,
    val darkAssetHash: String? = null,
    val darkDimmingPercent: Float = 0.15f,
    val target: WallpaperTarget = WallpaperTarget.BOTH,
    val autoSyncEnabled: Boolean = true,
    val lastAppliedMode: ThemeMode? = null,
    val lastAppliedAssetHash: String? = null,
    val lastAppliedHomeMode: ThemeMode? = null,
    val lastAppliedHomeHash: String? = null,
    val lastAppliedLockMode: ThemeMode? = null,
    val lastAppliedLockHash: String? = null,
    val hasCustomUnsplashKey: Boolean = false,
    // Live Video Wallpaper configuration
    val liveLightSlot: VideoSlotConfig = VideoSlotConfig(),
    val liveDarkSlot: VideoSlotConfig = VideoSlotConfig(),
    val lightLiveState: LivePlaybackState = LivePlaybackState(),
    val darkLiveState: LivePlaybackState = LivePlaybackState(),
    val liveWallpaperTarget: WallpaperTarget = WallpaperTarget.BOTH,
    val lastConfirmedLiveTarget: WallpaperTarget? = null,
    val videoScalingMode: VideoScalingMode = VideoScalingMode.FILL,
    val videoPlaybackSpeed: VideoPlaybackSpeed = VideoPlaybackSpeed.SPEED_1_0,
    val videoDarkDimmingPercent: Float = 0.15f,
    val videoSmoothLoopCrossfade: Boolean = true,
    val videoPauseInBatterySaver: Boolean = true,
    val videoDoubleTapPause: Boolean = true,
    // Live Audio configuration (strictly muted by default)
    val isLiveAudioEnabled: Boolean = false,
    val liveAudioVolume: Float = 0.70f,
    val liveAudioMuteWhenMediaPlaying: Boolean = true,
    val liveAudioMuteOnBluetooth: Boolean = true,
    val liveAudioMuteOnWiredHeadset: Boolean = true,
    val liveAudioMuteOnPhoneSpeaker: Boolean = false,
    val liveAudioMuteInSilentOrVibrate: Boolean = true,
    // Onboarding & reliability setup flags
    val onboardingCompleted: Boolean = false,
    val lockScreenCarouselReviewed: Boolean = false,
    // App update preferences
    val autoCheckUpdatesEnabled: Boolean = true,
    val autoUpdateEnabled: Boolean = false,
    val updateSourceGithubEnabled: Boolean = true,
    val updateSourcePhonePeEnabled: Boolean = true,
    val lastUpdateCheckEpochMs: Long = 0L
) {
    fun slotFor(mode: ThemeMode): WallpaperSlotConfig = when (mode) {
        ThemeMode.LIGHT -> lightSlot
        ThemeMode.DARK -> darkSlot
    }

    fun videoSlotFor(mode: ThemeMode): VideoSlotConfig = when (mode) {
        ThemeMode.LIGHT -> liveLightSlot
        ThemeMode.DARK -> liveDarkSlot
    }

    fun livePlaybackStateFor(mode: ThemeMode): LivePlaybackState = when (mode) {
        ThemeMode.LIGHT -> lightLiveState
        ThemeMode.DARK -> darkLiveState
    }

    fun withLivePlaybackState(
        mode: ThemeMode,
        state: LivePlaybackState
    ): DuskWallPreferences = when (mode) {
        ThemeMode.LIGHT -> copy(lightLiveState = state.copy(positionMs = state.positionMs.coerceAtLeast(0L)))
        ThemeMode.DARK -> copy(darkLiveState = state.copy(positionMs = state.positionMs.coerceAtLeast(0L)))
    }

    fun assetHashFor(mode: ThemeMode): String? = when (mode) {
        ThemeMode.LIGHT -> lightAssetHash
        ThemeMode.DARK -> darkAssetHash
    }

    fun isAlreadyApplied(
        liveMode: ThemeMode,
        currentAssetHash: String?,
        targetScreen: WallpaperTarget = target
    ): Boolean {
        if (currentAssetHash.isNullOrBlank()) return false
        return when (targetScreen) {
            WallpaperTarget.HOME_ONLY ->
                lastAppliedHomeMode == liveMode && lastAppliedHomeHash == currentAssetHash
            WallpaperTarget.LOCK_ONLY ->
                lastAppliedLockMode == liveMode && lastAppliedLockHash == currentAssetHash
            WallpaperTarget.BOTH ->
                lastAppliedMode == liveMode &&
                    lastAppliedAssetHash == currentAssetHash &&
                    lastAppliedHomeMode == liveMode &&
                    lastAppliedHomeHash == currentAssetHash &&
                    lastAppliedLockMode == liveMode &&
                    lastAppliedLockHash == currentAssetHash
        }
    }
}

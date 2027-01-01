package com.duskwall.app.ui.settings

import com.duskwall.app.domain.model.DuskWallPreferences
import com.duskwall.app.domain.model.UpdateCheckSummary

data class SettingsUiState(
    val preferences: DuskWallPreferences = DuskWallPreferences(),
    val liveAudioVolumeSlider: Float = 0.70f,
    val isUnsplashAvailable: Boolean = false,
    val isCheckingUpdates: Boolean = false,
    val updateSummary: UpdateCheckSummary? = null,
    val isChangelogSheetVisible: Boolean = false,
    val statusMessage: String? = null
)

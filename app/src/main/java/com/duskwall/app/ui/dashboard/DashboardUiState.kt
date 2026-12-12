package com.duskwall.app.ui.dashboard

import com.duskwall.app.domain.model.DuskWallPreferences
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.WallpaperTarget

data class DashboardUiState(
    val preferences: DuskWallPreferences = DuskWallPreferences(),
    val activeSystemTheme: ThemeMode = ThemeMode.DARK,
    val previewMode: ThemeMode = ThemeMode.DARK,
    val isPreviewDialogVisible: Boolean = false,
    val editingStaticMode: ThemeMode? = null,
    val isSettingsVisible: Boolean = false,
    val liveDimmingSlider: Float = 0.15f,
    val isUnsplashAvailable: Boolean = false,
    val statusMessage: String? = null,
    val isApplying: Boolean = false
)

package com.duskwall.app.domain.usecase

import android.content.res.Configuration
import com.duskwall.app.domain.model.ThemeMode

class ResolveActiveThemeUseCase {
    operator fun invoke(configuration: Configuration): ThemeMode {
        val nightMask = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return if (nightMask == Configuration.UI_MODE_NIGHT_YES) {
            ThemeMode.DARK
        } else {
            ThemeMode.LIGHT
        }
    }
}

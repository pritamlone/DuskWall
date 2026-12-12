package com.duskwall.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DuskDarkColorScheme = darkColorScheme(
    primary = DuskMoonIndigo,
    onPrimary = Color(0xFF0E1530),
    primaryContainer = DuskMoonIndigoContainer,
    onPrimaryContainer = DuskTextPrimaryDark,
    secondary = DuskHorizonGold,
    onSecondary = DuskHorizonGoldDark,
    secondaryContainer = Color(0xFF332717),
    onSecondaryContainer = DuskHorizonGold,
    background = DuskObsidian,
    onBackground = DuskTextPrimaryDark,
    surface = DuskSurfaceDark,
    onSurface = DuskTextPrimaryDark,
    surfaceVariant = DuskSurfaceContainerDark,
    onSurfaceVariant = DuskTextSecondaryDark,
    surfaceContainerLowest = DuskObsidian,
    surfaceContainerLow = DuskSurfaceDark,
    surfaceContainer = DuskSurfaceContainerDark,
    surfaceContainerHigh = DuskSurfaceHighDark,
    outline = DuskOutlineDark,
    outlineVariant = Color(0xFF262A39)
)

private val DuskLightColorScheme = lightColorScheme(
    primary = Color(0xFF3B53B5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E6FF),
    onPrimaryContainer = Color(0xFF101C4D),
    secondary = Color(0xFFA86519),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE5C7),
    onSecondaryContainer = Color(0xFF3E2200),
    background = DuskDayBackground,
    onBackground = DuskDayTextPrimary,
    surface = DuskDaySurface,
    onSurface = DuskDayTextPrimary,
    surfaceVariant = DuskDaySurfaceContainer,
    onSurfaceVariant = DuskDayTextSecondary,
    surfaceContainerLowest = DuskDaySurface,
    surfaceContainerLow = Color(0xFFF4F5F9),
    surfaceContainer = DuskDaySurfaceContainer,
    surfaceContainerHigh = Color(0xFFE5E7F0),
    outline = DuskDayOutline,
    outlineVariant = Color(0xFFE2E5F0)
)

@Composable
fun DuskWallTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DuskDarkColorScheme
        else -> DuskLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DuskWallTypography,
        shapes = DuskWallShapes,
        content = content
    )
}

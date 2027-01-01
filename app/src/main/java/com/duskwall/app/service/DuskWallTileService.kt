package com.duskwall.app.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.duskwall.app.DuskWallApplication
import com.duskwall.app.domain.model.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class DuskWallTileService : TileService() {

    private var tileScope: CoroutineScope? = null

    override fun onStartListening() {
        super.onStartListening()
        val app = application as? DuskWallApplication
        app?.triggerThemeSync(resources.configuration)

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        tileScope = scope
        scope.launch {
            refreshTileState()
        }
    }

    override fun onStopListening() {
        tileScope?.cancel()
        tileScope = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val app = application as? DuskWallApplication ?: return
        val container = app.container
        val activeMode = container.themeDetectionManager.currentThemeMode(resources.configuration)

        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
            val prefs = container.preferencesRepository.getSnapshot()
            val slot = prefs.slotFor(activeMode)
            val isLiveActive = container.wallpaperRepository.isSystemLiveWallpaperActive()
            if (isLiveActive || slot.isFolderMode) {
                container.wallpaperRepository.syncFromSystemSurface(shuffleFolder = true)
                refreshTileState()
            } else {
                openDisplaySettings()
            }
        }
    }

    private suspend fun refreshTileState() {
        val tile = qsTile ?: return
        val app = application as? DuskWallApplication ?: return
        val container = app.container
        val activeMode = container.themeDetectionManager.currentThemeMode(resources.configuration)
        val prefs = container.preferencesRepository.getSnapshot()
        val slot = prefs.slotFor(activeMode)
        val videoSlot = prefs.videoSlotFor(activeMode)
        val isLiveActive = container.wallpaperRepository.isSystemLiveWallpaperActive()

        tile.label = if (activeMode == ThemeMode.DARK) {
            "DuskWall: Dark"
        } else {
            "DuskWall: Light"
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                isLiveActive && (videoSlot.isFolderMode || slot.isFolderMode) -> "Live • Tap to shuffle"
                isLiveActive -> "Live • Tap to refresh"
                slot.isFolderMode -> "Tap to shuffle"
                slot.isConfigured -> "Tap for Display"
                else -> "Tap to set theme"
            }
        }

        tile.state = if (activeMode == ThemeMode.DARK) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openDisplaySettings() {
        val displayIntent = Intent(Settings.ACTION_DISPLAY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallbackIntent = Intent(Settings.ACTION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val launched = runCatching {
                val pendingIntent = PendingIntent.getActivity(
                    this,
                    REQUEST_DISPLAY_SETTINGS,
                    displayIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                startActivityAndCollapse(pendingIntent)
            }.isSuccess
            if (!launched) {
                runCatching {
                    val fallbackPending = PendingIntent.getActivity(
                        this,
                        REQUEST_DISPLAY_SETTINGS + 1,
                        fallbackIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    startActivityAndCollapse(fallbackPending)
                }
            }
        } else {
            @Suppress("DEPRECATION")
            val launched = runCatching {
                startActivityAndCollapse(displayIntent)
            }.isSuccess
            if (!launched) {
                @Suppress("DEPRECATION")
                runCatching { startActivityAndCollapse(fallbackIntent) }
            }
        }
    }

    companion object {
        private const val REQUEST_DISPLAY_SETTINGS = 401
    }
}

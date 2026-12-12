package com.duskwall.app.wallpaper

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.duskwall.app.DuskWallApplication
import com.duskwall.app.data.repository.WallpaperRepository

/**
 * Wake-up observer backed by JobScheduler ContentUriTrigger on system night-mode
 * settings (`ui_night_mode`, `display_night_theme`). Allows DuskWall to detect
 * Light <-> Dark theme switches even after the app process is killed or swiped
 * from Recents, without restricted permissions or persistent foreground services.
 */
class ThemeObserverWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? DuskWallApplication ?: return Result.success()
        val container = app.container

        if (!container.themeDetectionManager.isCredentialStorageUnlocked()) {
            return Result.success()
        }

        val prefs = container.preferencesRepository.getSnapshot()
        if (!prefs.autoSyncEnabled) {
            return Result.success()
        }

        val liveMode = container.resolveActiveThemeUseCase(applicationContext.resources.configuration)
        Log.d(TAG, "ContentUriTrigger woke DuskWall; liveMode=$liveMode")

        val outcome = container.syncWallpaperUseCase(force = false, shuffleFolder = false)
        Log.d(TAG, "ThemeObserver sync outcome=$outcome")

        if (outcome is WallpaperRepository.ApplyOutcome.Applied ||
            outcome is WallpaperRepository.ApplyOutcome.SkippedUnchanged
        ) {
            container.notifySystemSurfacesUpdated()
        }

        // Re-arm observer for the next system theme change without cancelling this worker
        container.themeDetectionManager.armThemeObserver(appendNext = true)

        return if (outcome is WallpaperRepository.ApplyOutcome.Failed && runAttemptCount < 2) {
            Result.retry()
        } else {
            Result.success()
        }
    }

    companion object {
        const val UNIQUE_OBSERVER_WORK = "duskwall_theme_uri_observer"
        private const val TAG = "DuskWallObserver"
    }
}

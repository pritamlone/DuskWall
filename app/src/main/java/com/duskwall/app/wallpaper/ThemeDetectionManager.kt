package com.duskwall.app.wallpaper

import android.content.Context
import android.content.res.Configuration
import android.os.UserManager
import android.provider.Settings
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import com.duskwall.app.data.preferences.DuskWallPreferencesRepository
import com.duskwall.app.data.repository.WallpaperRepository
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.usecase.ResolveActiveThemeUseCase
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

class ThemeDetectionManager(
    private val context: Context,
    private val preferencesRepository: DuskWallPreferencesRepository,
    private val wallpaperRepository: WallpaperRepository,
    private val resolveActiveThemeUseCase: ResolveActiveThemeUseCase,
    private val onApplied: () -> Unit
) {
    private val syncMutex = Mutex()

    fun currentThemeMode(configuration: Configuration = context.resources.configuration): ThemeMode {
        return resolveActiveThemeUseCase(configuration)
    }

    fun isCredentialStorageUnlocked(): Boolean {
        val userManager = context.getSystemService(UserManager::class.java)
        return userManager?.isUserUnlocked ?: true
    }

    /**
     * Fast, serialized in-process sync used by live lifecycle hooks
     * (Application.onConfigurationChanged, TileService, Activity.onResume, USER_PRESENT).
     * Avoids JobScheduler cancel-and-replace churn and thermal background throttling.
     */
    suspend fun syncNowInProcess(
        configuration: Configuration = context.resources.configuration,
        force: Boolean = false,
        shuffleFolder: Boolean = false
    ) = syncMutex.withLock {
        if (!isCredentialStorageUnlocked()) return@withLock

        val prefs = preferencesRepository.getSnapshot()
        if (prefs.autoSyncEnabled) {
            armThemeObserver(appendNext = false)
        } else {
            cancelThemeObserver()
        }

        val liveMode = currentThemeMode(configuration)
        if (!force && !prefs.autoSyncEnabled) return@withLock
        if (!prefs.slotFor(liveMode).isConfigured) return@withLock

        val currentHash = prefs.assetHashFor(liveMode)
        if (!force && !shuffleFolder && prefs.isAlreadyApplied(liveMode, currentHash, prefs.target)) {
            return@withLock
        }

        val outcome = wallpaperRepository.applyCurrentLiveWallpaper(
            force = force,
            shuffleFolder = shuffleFolder
        )
        if (outcome is WallpaperRepository.ApplyOutcome.Applied) {
            onApplied()
        } else if (outcome is WallpaperRepository.ApplyOutcome.Failed) {
            // Fall back to expedited WorkManager retry if direct write failed
            enqueueSyncWork(force = force, shuffleFolder = shuffleFolder)
        }
    }

    suspend fun syncIfNeeded(
        configuration: Configuration = context.resources.configuration,
        force: Boolean = false,
        shuffleFolder: Boolean = false
    ) {
        syncNowInProcess(
            configuration = configuration,
            force = force,
            shuffleFolder = shuffleFolder
        )
    }

    fun enqueueSyncWork(
        force: Boolean = false,
        shuffleFolder: Boolean = false,
        allowReplaceLive: Boolean = false
    ) {
        if (!isCredentialStorageUnlocked()) return

        val input = Data.Builder()
            .putBoolean(WallpaperSyncWorker.KEY_FORCE, force)
            .putBoolean(WallpaperSyncWorker.KEY_SHUFFLE_FOLDER, shuffleFolder)
            .putBoolean(WallpaperSyncWorker.KEY_ALLOW_REPLACE_LIVE, allowReplaceLive)
            .build()

        val request = OneTimeWorkRequestBuilder<WallpaperSyncWorker>()
            .setInputData(input)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            WallpaperSyncWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun armThemeObserver(appendNext: Boolean = false) {
        if (!isCredentialStorageUnlocked()) return

        val constraints = Constraints.Builder()
            .addContentUriTrigger(Settings.Secure.getUriFor("ui_night_mode"), false)
            .addContentUriTrigger(Settings.Secure.getUriFor("ui_night_mode_override_on"), false)
            .addContentUriTrigger(Settings.System.getUriFor("display_night_theme"), false)
            .setTriggerContentUpdateDelay(150L, TimeUnit.MILLISECONDS)
            .setTriggerContentMaxDelay(600L, TimeUnit.MILLISECONDS)
            .build()

        val request = OneTimeWorkRequestBuilder<ThemeObserverWorker>()
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            ThemeObserverWorker.UNIQUE_OBSERVER_WORK,
            if (appendNext) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun cancelThemeObserver() {
        WorkManager.getInstance(context).cancelUniqueWork(ThemeObserverWorker.UNIQUE_OBSERVER_WORK)
    }
}

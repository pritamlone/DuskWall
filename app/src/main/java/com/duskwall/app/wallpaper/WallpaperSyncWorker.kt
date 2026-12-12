package com.duskwall.app.wallpaper

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.res.Configuration
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.duskwall.app.DuskWallApplication
import com.duskwall.app.R
import com.duskwall.app.data.repository.WallpaperRepository
import com.duskwall.app.domain.model.ThemeMode

class WallpaperSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as DuskWallApplication).container
        val force = inputData.getBoolean(KEY_FORCE, false)
        val shuffleFolder = inputData.getBoolean(KEY_SHUFFLE_FOLDER, false)
        val allowReplaceLive = inputData.getBoolean(KEY_ALLOW_REPLACE_LIVE, false)

        val outcome = container.syncWallpaperUseCase(
            force = force,
            shuffleFolder = shuffleFolder,
            allowReplaceLive = allowReplaceLive
        )
        Log.d(TAG, "WallpaperSyncWorker outcome=$outcome")

        return when (outcome) {
            is WallpaperRepository.ApplyOutcome.Applied,
            is WallpaperRepository.ApplyOutcome.SkippedUnchanged,
            is WallpaperRepository.ApplyOutcome.SkippedDisabled,
            is WallpaperRepository.ApplyOutcome.SkippedUnconfigured -> {
                container.notifySystemSurfacesUpdated()
                Result.success()
            }
            is WallpaperRepository.ApplyOutcome.Failed -> {
                Log.w(TAG, "WallpaperSyncWorker failed", outcome.error)
                if (runAttemptCount < 2) Result.retry() else Result.failure()
            }
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        ensureNotificationChannel()
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_duskwall_tile)
            .setContentTitle("DuskWall")
            .setContentText("Updating theme wallpaper")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setSilent(true)
            .setOngoing(true)
            .build()

        return ForegroundInfo(NOTIFICATION_ID, notification)
    }

    private fun ensureNotificationChannel() {
        val manager = applicationContext.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Wallpaper Sync",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Background wallpaper synchronization status"
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "duskwall_wallpaper_sync"
        const val KEY_FORCE = "force"
        const val KEY_SHUFFLE_FOLDER = "shuffle_folder"
        const val KEY_ALLOW_REPLACE_LIVE = "allow_replace_live"
        private const val TAG = "DuskWallSync"
        private const val CHANNEL_ID = "duskwall_sync_channel"
        private const val NOTIFICATION_ID = 1001

        fun resolveModeFromConfig(configuration: Configuration): ThemeMode {
            val mask = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            return if (mask == Configuration.UI_MODE_NIGHT_YES) ThemeMode.DARK else ThemeMode.LIGHT
        }
    }
}

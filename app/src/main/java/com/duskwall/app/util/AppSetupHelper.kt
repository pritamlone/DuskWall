package com.duskwall.app.util

import android.Manifest
import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.duskwall.app.domain.model.AppSetupStatus

/**
 * Evaluates Play-compliant reliability & setup checks and launches Android System
 * Settings cleanly with ActivityNotFoundException fallbacks across OEM ROMs.
 */
object AppSetupHelper {

    fun inspectStatus(
        context: Context,
        lockScreenCarouselReviewed: Boolean
    ): AppSetupStatus {
        val notificationsOk = isNotificationsEnabled(context)
        val batteryOk = isIgnoringBatteryOptimizations(context)
        val autoRevokeSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        val autoRevokeOk = if (autoRevokeSupported) {
            runCatching { context.packageManager.isAutoRevokeWhitelisted }.getOrDefault(false)
        } else {
            true
        }
        return AppSetupStatus(
            notificationsEnabled = notificationsOk,
            unrestrictedBatteryEnabled = batteryOk,
            autoRevokeExempt = autoRevokeOk,
            autoRevokeSupported = autoRevokeSupported,
            lockScreenCarouselReviewed = lockScreenCarouselReviewed
        )
    }

    fun isNotificationsEnabled(context: Context): Boolean {
        val osEnabled = runCatching {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }.getOrDefault(false)
        if (!osEnabled) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    fun shouldRequestNotificationRuntimePermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) != PackageManager.PERMISSION_GRANTED
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(PowerManager::class.java) ?: return false
        return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(false)
    }

    fun openNotificationSettings(context: Context) {
        val primary = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!tryStartActivity(context, primary)) {
            openAppInfoSettings(context)
        }
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val primary = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!tryStartActivity(context, primary)) {
            openAppInfoSettings(context)
        }
    }

    fun openAppInfoSettings(context: Context) {
        val appInfo = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!tryStartActivity(context, appInfo)) {
            tryStartActivity(
                context,
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openLockScreenSettings(context: Context) {
        val candidates = listOf(
            Intent(Settings.ACTION_DISPLAY_SETTINGS),
            Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (tryStartActivity(context, intent)) return
        }
    }

    fun oemLockCarouselHint(): String {
        val mfg = Build.MANUFACTURER.orEmpty().lowercase()
        val featureName = when {
            mfg.contains("samsung") -> "Dynamic Lock screen"
            mfg.contains("xiaomi") || mfg.contains("redmi") || mfg.contains("poco") -> "Wallpaper Carousel"
            mfg.contains("oppo") || mfg.contains("realme") || mfg.contains("oneplus") -> "Lock Screen Magazine"
            mfg.contains("vivo") || mfg.contains("iqoo") -> "Lock Screen Poster"
            else -> "Lock Screen Carousel / Magazine"
        }
        return "Turn off $featureName in Display settings so it doesn't override DuskWall."
    }

    fun oemBatteryOptimizationHint(): String {
        val mfg = Build.MANUFACTURER.orEmpty().lowercase()
        return when {
            mfg.contains("samsung") -> "Allow Unrestricted battery & remove DuskWall from Sleeping apps (Device Care)."
            mfg.contains("xiaomi") || mfg.contains("redmi") || mfg.contains("poco") -> "Enable Autostart and set Battery saver to No restrictions in App Info."
            mfg.contains("oppo") || mfg.contains("realme") || mfg.contains("oneplus") -> "Allow background activity & auto-launch in Battery settings."
            mfg.contains("vivo") || mfg.contains("iqoo") -> "Enable high background power consumption & Autostart in Battery settings."
            else -> "Set Battery usage to Unrestricted so theme sync isn't delayed after closing the app."
        }
    }

    fun hasLiveWallpaperSupport(context: Context): Boolean {
        return runCatching {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_LIVE_WALLPAPER)
        }.getOrDefault(false)
    }

    private fun tryStartActivity(context: Context, intent: Intent): Boolean {
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}

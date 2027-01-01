package com.duskwall.app.util

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment

/**
 * Inspects package install origin and safely dispatches GitHub APK downloads or
 * PhonePe Appstore deep links without requesting restricted install permissions.
 */
object AppUpdateActionHelper {

    data class InstallOriginInfo(
        val installerPackage: String?,
        val displayLabel: String,
        val isSideloadedOrigin: Boolean
    )

    private val phonePeStorePackages = listOf(
        "com.indus.appstore",
        "com.phonepe.appstore",
        "com.indusappstore"
    )

    fun inspectInstallOrigin(context: Context): InstallOriginInfo {
        val installerPkg = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getInstallerPackageName(context.packageName)
            }
        }.getOrNull()

        return when {
            installerPkg.isNullOrBlank() -> InstallOriginInfo(
                installerPackage = null,
                displayLabel = "ADB / Local Sideload",
                isSideloadedOrigin = true
            )
            installerPkg in phonePeStorePackages -> InstallOriginInfo(
                installerPackage = installerPkg,
                displayLabel = "PhonePe Appstore",
                isSideloadedOrigin = false
            )
            installerPkg == "com.android.vending" -> InstallOriginInfo(
                installerPackage = installerPkg,
                displayLabel = "Google Play Store",
                isSideloadedOrigin = false
            )
            installerPkg == "com.android.chrome" ||
                installerPkg == "com.google.android.packageinstaller" ||
                installerPkg == "com.android.packageinstaller" -> InstallOriginInfo(
                installerPackage = installerPkg,
                displayLabel = if (installerPkg == "com.android.chrome") {
                    "Google Chrome (Sideloaded)"
                } else {
                    "Package Installer (Sideloaded)"
                },
                isSideloadedOrigin = true
            )
            else -> InstallOriginInfo(
                installerPackage = installerPkg,
                displayLabel = installerPkg,
                isSideloadedOrigin = true
            )
        }
    }

    fun isPhonePeStoreInstalled(context: Context): Boolean {
        return installedPhonePeStorePackage(context) != null
    }

    private fun installedPhonePeStorePackage(context: Context): String? {
        val pm = context.packageManager
        return phonePeStorePackages.firstOrNull { pkg ->
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                true
            }.getOrDefault(false)
        }
    }

    fun openPhonePeAppstoreListing(context: Context, fallbackWebUrl: String): Boolean {
        val storePkg = installedPhonePeStorePackage(context)
        if (storePkg != null) {
            val marketIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("market://details?id=${context.packageName}")
            ).apply {
                setPackage(storePkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStartActivity(context, marketIntent)) return true
        }
        return openExternalUrl(context, fallbackWebUrl)
    }

    /**
     * Enqueues a system DownloadManager download on API 29+ (scoped Downloads requires
     * zero storage permissions) and falls back to opening the URL in the browser.
     */
    fun downloadGitHubApk(
        context: Context,
        downloadUrl: String,
        assetName: String?,
        fallbackReleaseUrl: String
    ): String {
        val fileName = assetName?.takeIf { it.endsWith(".apk", ignoreCase = true) }
            ?: "DuskWall-release.apk"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val queued = runCatching {
                val dm = context.getSystemService(DownloadManager::class.java)
                if (dm != null) {
                    val request = DownloadManager.Request(Uri.parse(downloadUrl))
                        .setTitle(fileName)
                        .setDescription("Downloading DuskWall update from GitHub")
                        .setNotificationVisibility(
                            DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                        )
                        .setDestinationInExternalPublicDir(
                            Environment.DIRECTORY_DOWNLOADS,
                            fileName
                        )
                        .setAllowedOverMetered(true)
                        .setAllowedOverRoaming(true)
                    dm.enqueue(request)
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
            if (queued) {
                return "Downloading $fileName to Downloads. Tap the notification to install."
            }
        }

        val opened = openExternalUrl(context, downloadUrl.ifBlank { fallbackReleaseUrl })
        return if (opened) {
            "Opened GitHub download link in browser."
        } else {
            "Could not open download link."
        }
    }

    fun openExternalUrl(context: Context, url: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return tryStartActivity(context, intent)
    }

    private fun tryStartActivity(context: Context, intent: Intent): Boolean {
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}

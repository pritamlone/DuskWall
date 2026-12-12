package com.duskwall.app.domain.model

import android.app.WallpaperManager

enum class WallpaperTarget(val label: String) {
    HOME_ONLY("Home"),
    LOCK_ONLY("Lock"),
    BOTH("Both");

    fun toWallpaperFlags(): Int = when (this) {
        HOME_ONLY -> WallpaperManager.FLAG_SYSTEM
        LOCK_ONLY -> WallpaperManager.FLAG_LOCK
        BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
    }
}

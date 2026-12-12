package com.duskwall.app.domain.usecase

import com.duskwall.app.data.repository.WallpaperRepository

class SyncWallpaperUseCase(
    private val wallpaperRepository: WallpaperRepository
) {
    suspend operator fun invoke(
        force: Boolean = false,
        shuffleFolder: Boolean = false,
        allowReplaceLive: Boolean = false
    ): WallpaperRepository.ApplyOutcome {
        return wallpaperRepository.applyCurrentLiveWallpaper(
            force = force,
            shuffleFolder = shuffleFolder,
            allowReplaceLive = allowReplaceLive
        )
    }
}

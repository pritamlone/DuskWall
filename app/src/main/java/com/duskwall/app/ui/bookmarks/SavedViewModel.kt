package com.duskwall.app.ui.bookmarks

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.duskwall.app.BuildConfig
import com.duskwall.app.data.local.LocalMediaManager
import com.duskwall.app.data.local.VideoMetadataInspector
import com.duskwall.app.data.preferences.DuskWallPreferencesRepository
import com.duskwall.app.data.repository.LocalWallpaperRepository
import com.duskwall.app.data.repository.UnsplashRepository
import com.duskwall.app.data.repository.WallpaperRepository
import com.duskwall.app.domain.model.LocalMediaType
import com.duskwall.app.domain.model.LocalWallpaper
import com.duskwall.app.domain.model.SavedUnsplashWallpaper
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.UnsplashPhoto
import com.duskwall.app.wallpaper.ThemeDetectionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SavedSection(val label: String) {
    LOCAL("Local"),
    UNSPLASH("Unsplash")
}

data class SavedUiState(
    val isUnsplashAvailable: Boolean = hasBuiltInUnsplashAccess(),
    val selectedSection: SavedSection = SavedSection.LOCAL,
    val localWallpapers: List<LocalWallpaper> = emptyList(),
    val unsplashWallpapers: List<SavedUnsplashWallpaper> = emptyList(),
    val localFavoritesOnly: Boolean = false,
    val unsplashFavoritesOnly: Boolean = false,
    val selectedUnsplashDetail: SavedUnsplashWallpaper? = null,
    val isApplying: Boolean = false,
    val statusMessage: String? = null
) {
    companion object {
        private fun hasBuiltInUnsplashAccess(): Boolean {
            return BuildConfig.UNSPLASH_PROXY_BASE_URL.isNotBlank() ||
                BuildConfig.UNSPLASH_ACCESS_KEY.isNotBlank()
        }
    }
}

class SavedViewModel(
    private val localWallpaperRepository: LocalWallpaperRepository,
    private val unsplashRepository: UnsplashRepository,
    private val wallpaperRepository: WallpaperRepository,
    private val preferencesRepository: DuskWallPreferencesRepository,
    private val localMediaManager: LocalMediaManager,
    private val videoMetadataInspector: VideoMetadataInspector,
    private val themeDetectionManager: ThemeDetectionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(SavedUiState())
    val uiState: StateFlow<SavedUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                val available = hasUnsplashAccess(prefs.hasCustomUnsplashKey)
                _uiState.update { state ->
                    state.copy(
                        isUnsplashAvailable = available,
                        selectedSection = if (available) state.selectedSection else SavedSection.LOCAL,
                        selectedUnsplashDetail = if (available) state.selectedUnsplashDetail else null,
                        unsplashFavoritesOnly = if (available) state.unsplashFavoritesOnly else false
                    )
                }
            }
        }
        viewModelScope.launch {
            localWallpaperRepository.observeLocalWallpapers().collect { items ->
                _uiState.update { it.copy(localWallpapers = items) }
            }
        }
        viewModelScope.launch {
            unsplashRepository.observeSavedWallpapers().collect { items ->
                _uiState.update { state ->
                    val updatedDetail = if (state.isUnsplashAvailable) {
                        state.selectedUnsplashDetail?.let { current ->
                            items.firstOrNull { it.photo.id == current.photo.id }
                        }
                    } else {
                        null
                    }
                    state.copy(
                        unsplashWallpapers = items,
                        selectedUnsplashDetail = updatedDetail
                    )
                }
            }
        }
    }

    fun selectSection(section: SavedSection) {
        _uiState.update { state ->
            val effective = if (state.isUnsplashAvailable) section else SavedSection.LOCAL
            state.copy(
                selectedSection = effective,
                selectedUnsplashDetail = if (effective == SavedSection.UNSPLASH) {
                    state.selectedUnsplashDetail
                } else {
                    null
                }
            )
        }
    }

    fun toggleLocalFavoritesFilter() {
        _uiState.update { it.copy(localFavoritesOnly = !it.localFavoritesOnly) }
    }

    fun toggleUnsplashFavoritesFilter() {
        _uiState.update { it.copy(unsplashFavoritesOnly = !it.unsplashFavoritesOnly) }
    }

    fun toggleLocalFavorite(item: LocalWallpaper) {
        viewModelScope.launch {
            val favorited = localWallpaperRepository.toggleFavorite(item.uri)
            _uiState.update {
                it.copy(
                    statusMessage = if (favorited) "Added to Local Favorites" else "Removed from Favorites"
                )
            }
        }
    }

    fun removeLocalWallpaper(item: LocalWallpaper) {
        viewModelScope.launch {
            localWallpaperRepository.removeLocalWallpaper(item.uri)
            _uiState.update { it.copy(statusMessage = "Removed from Saved Local") }
        }
    }

    fun applyLocalWallpaper(item: LocalWallpaper, mode: ThemeMode) {
        viewModelScope.launch {
            _uiState.update { it.copy(isApplying = true) }
            val uri = runCatching { Uri.parse(item.uri) }.getOrNull()
            if (uri == null) {
                _uiState.update {
                    it.copy(isApplying = false, statusMessage = "Invalid local wallpaper URI.")
                }
                return@launch
            }

            if (item.mediaType == LocalMediaType.VIDEO) {
                val hasValidThumb = videoMetadataInspector.isThumbnailValid(item.thumbnailUri)
                val meta = if (!hasValidThumb || item.durationMs == null) {
                    videoMetadataInspector.inspect(uri)
                } else {
                    null
                }
                val thumb = when {
                    meta?.thumbnailUri != null -> meta.thumbnailUri
                    hasValidThumb -> item.thumbnailUri
                    else -> null
                }
                val duration = meta?.durationMs ?: item.durationMs
                val width = meta?.width ?: item.width
                val height = meta?.height ?: item.height

                preferencesRepository.setSingleVideoWallpaper(
                    mode = mode,
                    videoUri = item.uri,
                    thumbnailUri = thumb,
                    durationMs = duration,
                    width = width,
                    height = height
                )
                localWallpaperRepository.recordLocalWallpaper(
                    uri = uri,
                    isPersistableUri = item.isPersistableUri,
                    mediaType = LocalMediaType.VIDEO,
                    thumbnailUri = thumb,
                    durationMs = duration,
                    width = width,
                    height = height
                )
                _uiState.update {
                    it.copy(
                        isApplying = false,
                        statusMessage = "Set as Live ${mode.displayLabel()} video."
                    )
                }
                return@launch
            }

            val bakeResult = wallpaperRepository.saveAndBakeSingleWallpaper(
                mode = mode,
                persistedUri = uri
            )
            if (bakeResult.isFailure) {
                _uiState.update {
                    it.copy(
                        isApplying = false,
                        statusMessage = "Couldn't read that file anymore. It may have been moved."
                    )
                }
                return@launch
            }

            localWallpaperRepository.recordLocalWallpaper(
                uri = uri,
                isPersistableUri = item.isPersistableUri,
                mediaType = LocalMediaType.IMAGE
            )

            if (mode == themeDetectionManager.currentThemeMode()) {
                themeDetectionManager.enqueueSyncWork(force = true)
            }

            _uiState.update {
                it.copy(
                    isApplying = false,
                    statusMessage = "Set as ${mode.displayLabel()} wallpaper."
                )
            }
        }
    }

    fun toggleUnsplashFavorite(item: SavedUnsplashWallpaper) {
        viewModelScope.launch {
            val favorited = unsplashRepository.toggleFavoriteBookmark(item.photo.id)
            _uiState.update {
                it.copy(
                    statusMessage = if (favorited) "Added to Unsplash Favorites" else "Removed from Favorites"
                )
            }
        }
    }

    fun removeUnsplashBookmark(photo: UnsplashPhoto) {
        viewModelScope.launch {
            unsplashRepository.removeBookmark(photo.id)
            _uiState.update {
                it.copy(
                    selectedUnsplashDetail = null,
                    statusMessage = "Removed from Saved Unsplash"
                )
            }
        }
    }

    fun applyUnsplashWallpaper(photo: UnsplashPhoto, mode: ThemeMode) {
        if (!_uiState.value.isUnsplashAvailable) return
        viewModelScope.launch {
            _uiState.update { it.copy(isApplying = true) }
            val previousUri = preferencesRepository.getSnapshot().slotFor(mode).imageUri
            val downloadResult = unsplashRepository.downloadAndPrepareForSlot(photo, mode)

            downloadResult.fold(
                onSuccess = { localUri ->
                    if (!localWallpaperRepository.isSavedInLocalHistory(previousUri)) {
                        localMediaManager.deleteOwnedFileIfAny(previousUri)
                    }
                    wallpaperRepository.saveAndBakeSingleWallpaper(
                        mode = mode,
                        persistedUri = localUri,
                        photographerName = photo.photographerName,
                        photographerUrl = photo.attributionUrlWithUtm
                    )
                    if (mode == themeDetectionManager.currentThemeMode()) {
                        themeDetectionManager.enqueueSyncWork(force = true)
                    }
                    _uiState.update {
                        it.copy(
                            isApplying = false,
                            selectedUnsplashDetail = null,
                            statusMessage = "Set as ${mode.displayLabel()} wallpaper."
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isApplying = false,
                            statusMessage = error.message ?: "Failed to download Unsplash photo."
                        )
                    }
                }
            )
        }
    }

    fun selectUnsplashDetail(item: SavedUnsplashWallpaper?) {
        _uiState.update { it.copy(selectedUnsplashDetail = item) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun hasUnsplashAccess(hasCustomKey: Boolean): Boolean {
        return BuildConfig.UNSPLASH_PROXY_BASE_URL.isNotBlank() ||
            BuildConfig.UNSPLASH_ACCESS_KEY.isNotBlank() ||
            hasCustomKey
    }

    private fun ThemeMode.displayLabel(): String = when (this) {
        ThemeMode.LIGHT -> "Light"
        ThemeMode.DARK -> "Dark"
    }

    class Factory(
        private val localWallpaperRepository: LocalWallpaperRepository,
        private val unsplashRepository: UnsplashRepository,
        private val wallpaperRepository: WallpaperRepository,
        private val preferencesRepository: DuskWallPreferencesRepository,
        private val localMediaManager: LocalMediaManager,
        private val videoMetadataInspector: VideoMetadataInspector,
        private val themeDetectionManager: ThemeDetectionManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SavedViewModel(
                localWallpaperRepository = localWallpaperRepository,
                unsplashRepository = unsplashRepository,
                wallpaperRepository = wallpaperRepository,
                preferencesRepository = preferencesRepository,
                localMediaManager = localMediaManager,
                videoMetadataInspector = videoMetadataInspector,
                themeDetectionManager = themeDetectionManager
            ) as T
        }
    }
}

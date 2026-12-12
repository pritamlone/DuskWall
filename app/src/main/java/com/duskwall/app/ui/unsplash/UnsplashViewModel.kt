package com.duskwall.app.ui.unsplash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.duskwall.app.data.local.LocalMediaManager
import com.duskwall.app.data.preferences.DuskWallPreferencesRepository
import com.duskwall.app.data.repository.LocalWallpaperRepository
import com.duskwall.app.data.repository.UnsplashRepository
import com.duskwall.app.data.repository.WallpaperRepository
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.UnsplashPhoto
import com.duskwall.app.wallpaper.ThemeDetectionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class UnsplashCategory(val label: String, val query: String) {
    MINIMAL("Minimal", "minimalist wallpaper aesthetic"),
    DARK_OLED("Dark OLED", "dark black minimalist abstract"),
    NATURE("Nature", "calm mountain landscape"),
    ARCHITECTURE("Architecture", "modern minimalist architecture")
}

data class UnsplashUiState(
    val searchQuery: String = "",
    val selectedCategory: UnsplashCategory? = UnsplashCategory.MINIMAL,
    val photos: List<UnsplashPhoto> = emptyList(),
    val bookmarkedPhotos: List<UnsplashPhoto> = emptyList(),
    val bookmarkedIds: Set<String> = emptySet(),
    val favoriteIds: Set<String> = emptySet(),
    val selectedPhoto: UnsplashPhoto? = null,
    val isLoading: Boolean = false,
    val isApplyingPhoto: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

class UnsplashViewModel(
    private val unsplashRepository: UnsplashRepository,
    private val preferencesRepository: DuskWallPreferencesRepository,
    private val localMediaManager: LocalMediaManager,
    private val localWallpaperRepository: LocalWallpaperRepository,
    private val wallpaperRepository: WallpaperRepository,
    private val themeDetectionManager: ThemeDetectionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(UnsplashUiState())
    val uiState: StateFlow<UnsplashUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            unsplashRepository.observeSavedWallpapers().collect { saved ->
                _uiState.update { state ->
                    state.copy(
                        bookmarkedPhotos = saved.map { it.photo },
                        bookmarkedIds = saved.map { it.photo.id }.toSet(),
                        favoriteIds = saved.filter { it.isFavorite }.map { it.photo.id }.toSet()
                    )
                }
            }
        }
        loadCategory(UnsplashCategory.MINIMAL)
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun submitSearch() {
        val query = _uiState.value.searchQuery.trim()
        if (query.isEmpty()) return
        _uiState.update { it.copy(selectedCategory = null) }
        executeSearch(query)
    }

    fun loadCategory(category: UnsplashCategory) {
        _uiState.update { it.copy(selectedCategory = category, searchQuery = "") }
        executeSearch(category.query)
    }

    fun refreshIfIdle() {
        if (_uiState.value.photos.isEmpty() && !_uiState.value.isLoading) {
            val activeQuery = _uiState.value.searchQuery.takeIf { it.isNotBlank() }
                ?: _uiState.value.selectedCategory?.query
                ?: UnsplashCategory.MINIMAL.query
            executeSearch(activeQuery)
        }
    }

    private fun executeSearch(query: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = unsplashRepository.searchWallpapers(query = query, page = 1)
            result.fold(
                onSuccess = { list ->
                    _uiState.update {
                        it.copy(
                            photos = list,
                            isLoading = false,
                            errorMessage = if (list.isEmpty()) "No wallpapers found for \"$query\"." else null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Unable to reach Unsplash."
                        )
                    }
                }
            )
        }
    }

    fun onSelectPhoto(photo: UnsplashPhoto?) {
        _uiState.update { it.copy(selectedPhoto = photo) }
    }

    fun onToggleBookmark(photo: UnsplashPhoto) {
        viewModelScope.launch {
            val saved = unsplashRepository.toggleBookmark(photo)
            _uiState.update {
                it.copy(
                    statusMessage = if (saved) "Saved to Bookmarks" else "Removed from Bookmarks"
                )
            }
        }
    }

    fun onToggleFavorite(photo: UnsplashPhoto) {
        viewModelScope.launch {
            val favorited = unsplashRepository.toggleFavoritePhoto(photo)
            _uiState.update {
                it.copy(
                    statusMessage = if (favorited) {
                        "Saved to Favorites"
                    } else {
                        "Removed from Favorites"
                    }
                )
            }
        }
    }

    fun onApplyPhotoToSlot(photo: UnsplashPhoto, mode: ThemeMode) {
        viewModelScope.launch {
            _uiState.update { it.copy(isApplyingPhoto = true) }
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
                    val activeMode = themeDetectionManager.currentThemeMode()
                    if (mode == activeMode) {
                        themeDetectionManager.enqueueSyncWork(force = true)
                    }
                    _uiState.update {
                        it.copy(
                            isApplyingPhoto = false,
                            selectedPhoto = null,
                            statusMessage = "Set as ${if (mode == ThemeMode.DARK) "Dark" else "Light"} wallpaper."
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isApplyingPhoto = false,
                            statusMessage = error.message ?: "Failed to download wallpaper."
                        )
                    }
                }
            )
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    class Factory(
        private val unsplashRepository: UnsplashRepository,
        private val preferencesRepository: DuskWallPreferencesRepository,
        private val localMediaManager: LocalMediaManager,
        private val localWallpaperRepository: LocalWallpaperRepository,
        private val wallpaperRepository: WallpaperRepository,
        private val themeDetectionManager: ThemeDetectionManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return UnsplashViewModel(
                unsplashRepository = unsplashRepository,
                preferencesRepository = preferencesRepository,
                localMediaManager = localMediaManager,
                localWallpaperRepository = localWallpaperRepository,
                wallpaperRepository = wallpaperRepository,
                themeDetectionManager = themeDetectionManager
            ) as T
        }
    }
}

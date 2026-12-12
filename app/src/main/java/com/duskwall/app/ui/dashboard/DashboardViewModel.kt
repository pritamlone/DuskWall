package com.duskwall.app.ui.dashboard

import android.content.res.Configuration
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.duskwall.app.BuildConfig
import com.duskwall.app.data.local.LocalMediaManager
import com.duskwall.app.data.preferences.DuskWallPreferencesRepository
import com.duskwall.app.data.repository.LocalWallpaperRepository
import com.duskwall.app.data.repository.WallpaperRepository
import com.duskwall.app.domain.model.StaticImageEdit
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.WallpaperTarget
import com.duskwall.app.wallpaper.ThemeDetectionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DashboardViewModel(
    private val preferencesRepository: DuskWallPreferencesRepository,
    private val localMediaManager: LocalMediaManager,
    private val localWallpaperRepository: LocalWallpaperRepository,
    private val wallpaperRepository: WallpaperRepository,
    private val themeDetectionManager: ThemeDetectionManager,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        DashboardUiState(
            activeSystemTheme = themeDetectionManager.currentThemeMode(),
            previewMode = themeDetectionManager.currentThemeMode(),
            isUnsplashAvailable = hasBuiltInUnsplashAccess()
        )
    )
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                _uiState.update { state ->
                    state.copy(
                        preferences = prefs,
                        liveDimmingSlider = prefs.darkDimmingPercent,
                        isUnsplashAvailable = hasBuiltInUnsplashAccess() || prefs.hasCustomUnsplashKey
                    )
                }
            }
        }
    }

    fun onConfigurationUpdated(configuration: Configuration) {
        val currentMode = themeDetectionManager.currentThemeMode(configuration)
        _uiState.update { it.copy(activeSystemTheme = currentMode) }
        viewModelScope.launch {
            themeDetectionManager.syncIfNeeded(configuration = configuration, force = false)
        }
    }

    fun onPhotoPicked(mode: ThemeMode, sourceUri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isApplying = true) }
            val previousUri = preferencesRepository.getSnapshot().slotFor(mode).imageUri
            val persisted = localMediaManager.persistPickedImage(
                sourceUri = sourceUri,
                prefix = mode.name.lowercase()
            )
            if (persisted == null) {
                _uiState.update {
                    it.copy(
                        isApplying = false,
                        statusMessage = "Couldn't read the selected image."
                    )
                }
                return@launch
            }

            if (previousUri != persisted.toString() &&
                !localWallpaperRepository.isSavedInLocalHistory(previousUri)
            ) {
                localMediaManager.deleteOwnedFileIfAny(previousUri)
            }

            localWallpaperRepository.recordLocalWallpaper(
                uri = persisted,
                isPersistableUri = false
            )

            val bakeResult = wallpaperRepository.saveAndBakeSingleWallpaper(
                mode = mode,
                persistedUri = persisted
            )
            if (bakeResult.isFailure) {
                _uiState.update {
                    it.copy(
                        isApplying = false,
                        statusMessage = "Failed to pre-process wallpaper."
                    )
                }
                return@launch
            }

            if (mode == _uiState.value.activeSystemTheme) {
                themeDetectionManager.enqueueSyncWork(force = true)
            }
            _uiState.update {
                it.copy(
                    isApplying = false,
                    statusMessage = "${mode.displayName()} wallpaper baked & ready."
                )
            }
        }
    }

    fun onDocumentImagePicked(mode: ThemeMode, documentUri: Uri, hasPersistableGrant: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isApplying = true) }
            val previousUri = preferencesRepository.getSnapshot().slotFor(mode).imageUri
            val resolvedUri = if (hasPersistableGrant) {
                documentUri
            } else {
                localMediaManager.persistPickedImage(
                    sourceUri = documentUri,
                    prefix = mode.name.lowercase()
                )
            }
            if (resolvedUri == null) {
                _uiState.update {
                    it.copy(
                        isApplying = false,
                        statusMessage = "Couldn't read the selected image file."
                    )
                }
                return@launch
            }

            if (previousUri != resolvedUri.toString() &&
                !localWallpaperRepository.isSavedInLocalHistory(previousUri)
            ) {
                localMediaManager.deleteOwnedFileIfAny(previousUri)
            }

            localWallpaperRepository.recordLocalWallpaper(
                uri = resolvedUri,
                isPersistableUri = hasPersistableGrant
            )

            val bakeResult = wallpaperRepository.saveAndBakeSingleWallpaper(
                mode = mode,
                persistedUri = resolvedUri
            )
            if (bakeResult.isFailure) {
                _uiState.update {
                    it.copy(
                        isApplying = false,
                        statusMessage = "Failed to pre-process selected image."
                    )
                }
                return@launch
            }

            if (mode == _uiState.value.activeSystemTheme) {
                themeDetectionManager.enqueueSyncWork(force = true)
            }
            _uiState.update {
                it.copy(
                    isApplying = false,
                    statusMessage = "${mode.displayName()} image updated & pre-baked."
                )
            }
        }
    }

    fun onFolderPicked(mode: ThemeMode, folderUri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isApplying = true) }
            val result = wallpaperRepository.saveAndBakeFolderWallpaper(mode, folderUri)
            val hasImages = result.getOrDefault(false)

            if (hasImages && mode == _uiState.value.activeSystemTheme) {
                themeDetectionManager.enqueueSyncWork(force = true, shuffleFolder = false)
            }

            _uiState.update {
                it.copy(
                    isApplying = false,
                    statusMessage = if (hasImages) {
                        "Folder rotation enabled for ${mode.displayName()}."
                    } else {
                        "Folder linked, though no supported images were found inside."
                    }
                )
            }
        }
    }

    fun onShuffleSlot(mode: ThemeMode) {
        viewModelScope.launch {
            _uiState.update { it.copy(isApplying = true) }
            val shuffled = wallpaperRepository.shuffleAndBakeSlot(mode).getOrDefault(false)
            if (!shuffled) {
                _uiState.update {
                    it.copy(
                        isApplying = false,
                        statusMessage = "No images found in selected folder."
                    )
                }
                return@launch
            }
            if (mode == _uiState.value.activeSystemTheme) {
                themeDetectionManager.enqueueSyncWork(force = true, shuffleFolder = false)
            }
            _uiState.update {
                it.copy(
                    isApplying = false,
                    statusMessage = "Shuffled ${mode.displayName()} wallpaper."
                )
            }
        }
    }

    fun onClearSlot(mode: ThemeMode) {
        viewModelScope.launch {
            wallpaperRepository.clearSlotAndCache(
                mode = mode,
                keepOwnedFileIfSaved = { uri ->
                    localWallpaperRepository.isSavedInLocalHistory(uri)
                }
            )
            _uiState.update { it.copy(statusMessage = "Cleared ${mode.displayName()} slot.") }
        }
    }

    fun onTargetSelected(target: WallpaperTarget) {
        viewModelScope.launch {
            wallpaperRepository.updateTargetAndRefreshHashes(target)
            val activeMode = _uiState.value.activeSystemTheme
            if (_uiState.value.preferences.slotFor(activeMode).isConfigured) {
                themeDetectionManager.enqueueSyncWork(force = true)
            }
        }
    }

    fun onDimmingSliderChanged(value: Float) {
        _uiState.update {
            it.copy(liveDimmingSlider = value.coerceIn(0f, DuskWallPreferencesRepository.MAX_DARK_DIMMING))
        }
    }

    fun onDimmingSliderCommit() {
        val committed = _uiState.value.liveDimmingSlider
        viewModelScope.launch {
            wallpaperRepository.updateDarkDimmingAndRebake(committed)
            if (_uiState.value.activeSystemTheme == ThemeMode.DARK &&
                _uiState.value.preferences.darkSlot.isConfigured
            ) {
                themeDetectionManager.enqueueSyncWork(force = true)
            }
        }
    }

    fun onSyncNow() {
        val activeMode = _uiState.value.activeSystemTheme
        if (!_uiState.value.preferences.slotFor(activeMode).isConfigured) {
            _uiState.update {
                it.copy(statusMessage = "Pick a ${activeMode.displayName()} wallpaper first.")
            }
            return
        }
        themeDetectionManager.enqueueSyncWork(force = true, allowReplaceLive = true)
        _uiState.update {
            it.copy(statusMessage = "Applying ${activeMode.displayName()} wallpaper…")
        }
    }

    fun onTogglePreviewDialog(visible: Boolean, initialMode: ThemeMode? = null) {
        _uiState.update { state ->
            state.copy(
                isPreviewDialogVisible = visible,
                previewMode = initialMode ?: state.activeSystemTheme
            )
        }
    }

    fun onPreviewModeSelected(mode: ThemeMode) {
        _uiState.update { it.copy(previewMode = mode) }
    }

    fun onOpenStaticEditor(mode: ThemeMode?) {
        if (mode != null && _uiState.value.preferences.slotFor(mode).imageUri.isNullOrBlank()) {
            _uiState.update {
                it.copy(statusMessage = "Select a ${mode.displayName()} wallpaper first.")
            }
            return
        }
        _uiState.update { it.copy(editingStaticMode = mode) }
    }

    fun onSaveStaticEdit(mode: ThemeMode, edit: StaticImageEdit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isApplying = true, editingStaticMode = null) }
            val result = wallpaperRepository.saveStaticImageEditAndRebake(mode, edit)
            if (result.isFailure) {
                _uiState.update {
                    it.copy(
                        isApplying = false,
                        statusMessage = "Failed to bake ${mode.displayName()} edits."
                    )
                }
                return@launch
            }
            if (mode == _uiState.value.activeSystemTheme) {
                themeDetectionManager.enqueueSyncWork(force = true)
            }
            _uiState.update {
                it.copy(
                    isApplying = false,
                    statusMessage = "${mode.displayName()} wallpaper edits saved."
                )
            }
        }
    }

    fun onToggleSettingsSheet(visible: Boolean) {
        _uiState.update { it.copy(isSettingsVisible = visible) }
    }

    fun onAutoSyncToggled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoSyncEnabled(enabled)
            if (enabled) {
                themeDetectionManager.syncIfNeeded(force = false)
            } else {
                themeDetectionManager.cancelThemeObserver()
            }
        }
    }

    fun onSaveCustomUnsplashKey(key: String) {
        viewModelScope.launch {
            preferencesRepository.saveCustomUnsplashKey(key)
            val trimmed = key.trim()
            _uiState.update {
                it.copy(
                    statusMessage = if (trimmed.isEmpty()) {
                        "Personal Unsplash key removed."
                    } else {
                        "Personal Unsplash key encrypted & saved."
                    }
                )
            }
        }
    }

    suspend fun loadDecryptedCustomUnsplashKey(): String {
        return preferencesRepository.getCustomUnsplashKey().orEmpty()
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun setPendingPickerMode(mode: ThemeMode) {
        savedStateHandle[KEY_PENDING_PICKER_MODE] = mode.name
    }

    fun currentPendingPickerMode(): ThemeMode {
        return savedStateHandle.get<String>(KEY_PENDING_PICKER_MODE)
            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.LIGHT
    }

    private fun hasBuiltInUnsplashAccess(): Boolean {
        return BuildConfig.UNSPLASH_PROXY_BASE_URL.isNotBlank() ||
            BuildConfig.UNSPLASH_ACCESS_KEY.isNotBlank()
    }

    private fun ThemeMode.displayName(): String = when (this) {
        ThemeMode.LIGHT -> "Light"
        ThemeMode.DARK -> "Dark"
    }

    companion object {
        private const val KEY_PENDING_PICKER_MODE = "pending_static_picker_mode"
    }

    class Factory(
        private val preferencesRepository: DuskWallPreferencesRepository,
        private val localMediaManager: LocalMediaManager,
        private val localWallpaperRepository: LocalWallpaperRepository,
        private val wallpaperRepository: WallpaperRepository,
        private val themeDetectionManager: ThemeDetectionManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            return DashboardViewModel(
                preferencesRepository = preferencesRepository,
                localMediaManager = localMediaManager,
                localWallpaperRepository = localWallpaperRepository,
                wallpaperRepository = wallpaperRepository,
                themeDetectionManager = themeDetectionManager,
                savedStateHandle = extras.createSavedStateHandle()
            ) as T
        }
    }
}

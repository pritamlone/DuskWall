package com.duskwall.app.ui.live

import android.content.res.Configuration
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.duskwall.app.data.local.LocalMediaManager
import com.duskwall.app.data.local.VideoMetadataInspector
import com.duskwall.app.data.preferences.DuskWallPreferencesRepository
import com.duskwall.app.data.repository.LocalWallpaperRepository
import com.duskwall.app.data.repository.WallpaperRepository
import com.duskwall.app.domain.model.DuskWallPreferences
import com.duskwall.app.domain.model.LocalMediaType
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.VideoPlaybackSpeed
import com.duskwall.app.domain.model.VideoScalingMode
import com.duskwall.app.domain.model.VideoSlotConfig
import com.duskwall.app.domain.model.WallpaperTarget
import com.duskwall.app.service.DuskWallLiveService
import com.duskwall.app.wallpaper.ThemeDetectionManager
import com.duskwall.app.wallpaper.WallpaperEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

data class LiveUiState(
    val preferences: DuskWallPreferences = DuskWallPreferences(),
    val activeSystemTheme: ThemeMode = ThemeMode.DARK,
    val liveDimmingSlider: Float = 0.15f,
    val liveAudioVolumeSlider: Float = 0.70f,
    val isAudioSettingsVisible: Boolean = false,
    val isPreviewDialogVisible: Boolean = false,
    val previewMode: ThemeMode = ThemeMode.DARK,
    val editingTrimCropMode: ThemeMode? = null,
    val isProcessing: Boolean = false,
    val statusMessage: String? = null,
    val thumbnailRevision: Int = 0
)

class LiveViewModel(
    private val preferencesRepository: DuskWallPreferencesRepository,
    private val localMediaManager: LocalMediaManager,
    private val localWallpaperRepository: LocalWallpaperRepository,
    private val wallpaperRepository: WallpaperRepository,
    private val videoMetadataInspector: VideoMetadataInspector,
    private val wallpaperEngine: WallpaperEngine,
    private val themeDetectionManager: ThemeDetectionManager,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LiveUiState(
            activeSystemTheme = themeDetectionManager.currentThemeMode(),
            previewMode = themeDetectionManager.currentThemeMode()
        )
    )
    val uiState: StateFlow<LiveUiState> = _uiState.asStateFlow()
    private val attemptedThumbnailRepairs = ConcurrentHashMap.newKeySet<String>()

    init {
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                _uiState.update { state ->
                    state.copy(
                        preferences = prefs,
                        liveDimmingSlider = prefs.videoDarkDimmingPercent,
                        liveAudioVolumeSlider = prefs.liveAudioVolume
                    )
                }
                maybeRepairSlotThumbnail(ThemeMode.LIGHT, prefs.liveLightSlot)
                maybeRepairSlotThumbnail(ThemeMode.DARK, prefs.liveDarkSlot)
            }
        }
    }

    private fun maybeRepairSlotThumbnail(mode: ThemeMode, slot: VideoSlotConfig) {
        val videoUriStr = slot.videoUri?.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            if (videoMetadataInspector.isThumbnailValid(slot.thumbnailUri)) return@launch
            val repairKey = "${mode.name}:$videoUriStr"
            if (!attemptedThumbnailRepairs.add(repairKey)) return@launch
            val parsedUri = runCatching { Uri.parse(videoUriStr) }.getOrNull() ?: return@launch
            val meta = videoMetadataInspector.inspect(parsedUri)
            if (meta.thumbnailUri != null || (meta.durationMs != null && slot.durationMs == null)) {
                preferencesRepository.updateVideoSlotMetadata(
                    mode = mode,
                    expectedVideoUri = videoUriStr,
                    thumbnailUri = meta.thumbnailUri,
                    durationMs = meta.durationMs,
                    width = meta.width,
                    height = meta.height
                )
                if (localWallpaperRepository.isSavedInLocalHistory(videoUriStr)) {
                    localWallpaperRepository.recordLocalWallpaper(
                        uri = parsedUri,
                        isPersistableUri = false,
                        mediaType = LocalMediaType.VIDEO,
                        thumbnailUri = meta.thumbnailUri,
                        durationMs = meta.durationMs,
                        width = meta.width,
                        height = meta.height
                    )
                }
                _uiState.update { it.copy(thumbnailRevision = it.thumbnailRevision + 1) }
            }
        }
    }

    fun onConfigurationUpdated(configuration: Configuration) {
        _uiState.update {
            it.copy(activeSystemTheme = themeDetectionManager.currentThemeMode(configuration))
        }
    }

    fun onGalleryVideoPicked(mode: ThemeMode, sourceUri: Uri, hasPersistableGrant: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            val previousUri = preferencesRepository.getSnapshot().videoSlotFor(mode).videoUri
            val resolvedUri = if (hasPersistableGrant) {
                sourceUri
            } else {
                localMediaManager.persistPickedVideo(sourceUri)
            }
            if (resolvedUri == null) {
                _uiState.update {
                    it.copy(isProcessing = false, statusMessage = "Couldn't read the selected video.")
                }
                return@launch
            }

            if (previousUri != resolvedUri.toString() &&
                !localWallpaperRepository.isSavedInLocalHistory(previousUri)
            ) {
                localMediaManager.deleteOwnedFileIfAny(previousUri)
            }

            val meta = videoMetadataInspector.inspect(resolvedUri)
            localWallpaperRepository.recordLocalWallpaper(
                uri = resolvedUri,
                isPersistableUri = hasPersistableGrant,
                mediaType = LocalMediaType.VIDEO,
                thumbnailUri = meta.thumbnailUri,
                durationMs = meta.durationMs,
                width = meta.width,
                height = meta.height
            )

            preferencesRepository.setSingleVideoWallpaper(
                mode = mode,
                videoUri = resolvedUri.toString(),
                thumbnailUri = meta.thumbnailUri,
                durationMs = meta.durationMs,
                width = meta.width,
                height = meta.height
            )

            _uiState.update {
                it.copy(
                    isProcessing = false,
                    statusMessage = "${mode.displayName()} video ready."
                )
            }
        }
    }

    fun onDocumentVideoPicked(mode: ThemeMode, documentUri: Uri, hasPersistableGrant: Boolean) {
        onGalleryVideoPicked(mode, documentUri, hasPersistableGrant)
    }

    fun onVideoFolderPicked(mode: ThemeMode, folderUri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            val picked = wallpaperEngine.pickRandomVideoFromFolder(folderUri)
            val meta = picked?.let { videoMetadataInspector.inspect(it) }

            preferencesRepository.setFolderVideoWallpaper(
                mode = mode,
                folderUri = folderUri.toString(),
                pickedVideoUri = picked?.toString(),
                thumbnailUri = meta?.thumbnailUri,
                durationMs = meta?.durationMs,
                width = meta?.width,
                height = meta?.height
            )

            _uiState.update {
                it.copy(
                    isProcessing = false,
                    statusMessage = if (picked != null) {
                        "Video folder shuffle enabled for ${mode.displayName()}."
                    } else {
                        "Folder linked, though no video files were found inside."
                    }
                )
            }
        }
    }

    fun onShuffleVideoSlot(mode: ThemeMode) {
        viewModelScope.launch {
            val slot = _uiState.value.preferences.videoSlotFor(mode)
            val folderUriString = slot.folderUri ?: return@launch
            val folderUri = runCatching { Uri.parse(folderUriString) }.getOrNull() ?: return@launch
            _uiState.update { it.copy(isProcessing = true) }
            val picked = wallpaperEngine.pickRandomVideoFromFolder(folderUri, excludeUri = slot.videoUri)
            if (picked == null) {
                _uiState.update {
                    it.copy(isProcessing = false, statusMessage = "No video files found in folder.")
                }
                return@launch
            }
            val meta = videoMetadataInspector.inspect(picked)
            preferencesRepository.setFolderVideoWallpaper(
                mode = mode,
                folderUri = folderUriString,
                pickedVideoUri = picked.toString(),
                thumbnailUri = meta.thumbnailUri,
                durationMs = meta.durationMs,
                width = meta.width,
                height = meta.height
            )
            _uiState.update {
                it.copy(isProcessing = false, statusMessage = "Shuffled ${mode.displayName()} video.")
            }
        }
    }

    fun onClearVideoSlot(mode: ThemeMode) {
        viewModelScope.launch {
            val previousUri = preferencesRepository.getSnapshot().videoSlotFor(mode).videoUri
            if (!localWallpaperRepository.isSavedInLocalHistory(previousUri)) {
                localMediaManager.deleteOwnedFileIfAny(previousUri)
            }
            preferencesRepository.clearVideoSlot(mode)
            _uiState.update { it.copy(statusMessage = "Cleared ${mode.displayName()} video slot.") }
        }
    }

    fun onScalingModeSelected(scalingMode: VideoScalingMode) {
        viewModelScope.launch {
            preferencesRepository.setVideoScalingMode(scalingMode)
        }
    }

    fun onPlaybackSpeedSelected(speed: VideoPlaybackSpeed) {
        viewModelScope.launch {
            preferencesRepository.setVideoPlaybackSpeed(speed)
        }
    }

    fun onDimmingSliderChanged(value: Float) {
        _uiState.update {
            it.copy(liveDimmingSlider = value.coerceIn(0f, DuskWallPreferencesRepository.MAX_DARK_DIMMING))
        }
    }

    fun onDimmingSliderCommitted() {
        val committed = _uiState.value.liveDimmingSlider
        viewModelScope.launch {
            preferencesRepository.setVideoDarkDimmingPercent(committed)
        }
    }

    fun onSmoothLoopToggled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setVideoSmoothLoopCrossfade(enabled)
        }
    }

    fun onPauseInBatterySaverToggled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setVideoPauseInBatterySaver(enabled)
        }
    }

    fun onDoubleTapPauseToggled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setVideoDoubleTapPause(enabled)
        }
    }

    fun onLiveTargetSelected(target: WallpaperTarget) {
        viewModelScope.launch {
            preferencesRepository.setLiveWallpaperTarget(target)
            DuskWallLiveService.requestActiveRefresh()
        }
    }

    fun onApplyLiveWallpaper(launchSystemChooser: () -> Unit) {
        viewModelScope.launch {
            val target = _uiState.value.preferences.liveWallpaperTarget
            preferencesRepository.setLiveWallpaperTarget(target)
            val snapshot = preferencesRepository.getSnapshot()

            val isExactTargetAlreadyActive = wallpaperRepository.isDuskWallLiveServiceExactTargetActive(
                target = target,
                lastConfirmedLiveTarget = snapshot.lastConfirmedLiveTarget
            )
            if (isExactTargetAlreadyActive) {
                val activeMode = _uiState.value.activeSystemTheme
                val slot = _uiState.value.preferences.videoSlotFor(activeMode)
                if (slot.isFolderMode && !slot.folderUri.isNullOrBlank() && slot.videoUri.isNullOrBlank()) {
                    val folderUri = runCatching { Uri.parse(slot.folderUri) }.getOrNull()
                    if (folderUri != null) {
                        wallpaperEngine.pickRandomVideoFromFolder(folderUri)?.let { picked ->
                            val meta = videoMetadataInspector.inspect(picked)
                            preferencesRepository.setFolderVideoWallpaper(
                                mode = activeMode,
                                folderUri = slot.folderUri,
                                pickedVideoUri = picked.toString(),
                                thumbnailUri = meta.thumbnailUri,
                                durationMs = meta.durationMs,
                                width = meta.width,
                                height = meta.height
                            )
                        }
                    }
                }
                DuskWallLiveService.requestActiveRefresh(forceReload = true)
                _uiState.update {
                    it.copy(statusMessage = "Live wallpaper updated!")
                }
            } else {
                savedStateHandle[KEY_PENDING_CHOOSER_TARGET] = target.name
                DuskWallLiveService.requestActiveRefresh(forceReload = true)
                if (target == WallpaperTarget.LOCK_ONLY) {
                    _uiState.update {
                        it.copy(
                            statusMessage = "Choose Lock screen in Android's live wallpaper chooser."
                        )
                    }
                } else if (target == WallpaperTarget.BOTH) {
                    _uiState.update {
                        it.copy(
                            statusMessage = "Choose Home screen and lock screen in Android's chooser."
                        )
                    }
                }
                launchSystemChooser()
            }
        }
    }

    fun reconcileSystemLiveStateOnResume() {
        viewModelScope.launch {
            val pendingTarget = savedStateHandle.remove<String>(KEY_PENDING_CHOOSER_TARGET)
                ?.let { runCatching { WallpaperTarget.valueOf(it) }.getOrNull() }
            val currentConfirmed = preferencesRepository.getSnapshot().lastConfirmedLiveTarget
            val observed = wallpaperRepository.resolveObservedSystemLiveTarget(
                lastOrPendingTarget = pendingTarget ?: currentConfirmed
            )
            if (observed != currentConfirmed) {
                preferencesRepository.setLastConfirmedLiveTarget(observed)
            }
        }
    }

    fun onToggleAudioSettingsSheet(visible: Boolean) {
        _uiState.update { it.copy(isAudioSettingsVisible = visible) }
    }

    fun onLiveAudioEnabledToggled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setLiveAudioEnabled(enabled)
        }
    }

    fun onLiveAudioVolumeChanged(value: Float) {
        _uiState.update {
            it.copy(liveAudioVolumeSlider = value.coerceIn(0f, 1f))
        }
    }

    fun onLiveAudioVolumeCommitted() {
        val committed = _uiState.value.liveAudioVolumeSlider
        viewModelScope.launch {
            preferencesRepository.setLiveAudioVolume(committed)
        }
    }

    fun onLiveAudioMuteWhenMediaPlayingToggled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setLiveAudioMuteWhenMediaPlaying(enabled)
        }
    }

    fun onLiveAudioMuteOnBluetoothToggled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setLiveAudioMuteOnBluetooth(enabled)
        }
    }

    fun onLiveAudioMuteOnWiredHeadsetToggled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setLiveAudioMuteOnWiredHeadset(enabled)
        }
    }

    fun onLiveAudioMuteOnPhoneSpeakerToggled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setLiveAudioMuteOnPhoneSpeaker(enabled)
        }
    }

    fun onLiveAudioMuteInSilentOrVibrateToggled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setLiveAudioMuteInSilentOrVibrate(enabled)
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

    fun onOpenTrimCropEditor(mode: ThemeMode?) {
        if (mode != null && _uiState.value.preferences.videoSlotFor(mode).videoUri.isNullOrBlank()) {
            _uiState.update {
                it.copy(statusMessage = "Select a ${mode.displayName()} video first.")
            }
            return
        }
        _uiState.update { it.copy(editingTrimCropMode = mode) }
    }

    fun onSaveVideoTrimAndCrop(
        mode: ThemeMode,
        trimStartMs: Long,
        trimEndMs: Long?,
        cropScale: Float,
        cropOffsetX: Float,
        cropOffsetY: Float,
        rotationDegrees: Int,
        isMirrored: Boolean
    ) {
        viewModelScope.launch {
            preferencesRepository.setVideoTrimAndCrop(
                mode = mode,
                trimStartMs = trimStartMs,
                trimEndMs = trimEndMs,
                cropScale = cropScale,
                cropOffsetX = cropOffsetX,
                cropOffsetY = cropOffsetY,
                rotationDegrees = rotationDegrees,
                isMirrored = isMirrored
            )
            _uiState.update {
                it.copy(
                    editingTrimCropMode = null,
                    statusMessage = "${mode.displayName()} trim & framing saved."
                )
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun setPendingVideoPickerMode(mode: ThemeMode) {
        savedStateHandle[KEY_PENDING_VIDEO_PICKER_MODE] = mode.name
    }

    fun currentPendingVideoPickerMode(): ThemeMode {
        return savedStateHandle.get<String>(KEY_PENDING_VIDEO_PICKER_MODE)
            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.LIGHT
    }

    private fun ThemeMode.displayName(): String = when (this) {
        ThemeMode.LIGHT -> "Light"
        ThemeMode.DARK -> "Dark"
    }

    companion object {
        private const val KEY_PENDING_VIDEO_PICKER_MODE = "pending_video_picker_mode"
        private const val KEY_PENDING_CHOOSER_TARGET = "pending_live_chooser_target"
    }

    class Factory(
        private val preferencesRepository: DuskWallPreferencesRepository,
        private val localMediaManager: LocalMediaManager,
        private val localWallpaperRepository: LocalWallpaperRepository,
        private val wallpaperRepository: WallpaperRepository,
        private val videoMetadataInspector: VideoMetadataInspector,
        private val wallpaperEngine: WallpaperEngine,
        private val themeDetectionManager: ThemeDetectionManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            return LiveViewModel(
                preferencesRepository = preferencesRepository,
                localMediaManager = localMediaManager,
                localWallpaperRepository = localWallpaperRepository,
                wallpaperRepository = wallpaperRepository,
                videoMetadataInspector = videoMetadataInspector,
                wallpaperEngine = wallpaperEngine,
                themeDetectionManager = themeDetectionManager,
                savedStateHandle = extras.createSavedStateHandle()
            ) as T
        }
    }
}

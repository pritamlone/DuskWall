package com.duskwall.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.duskwall.app.BuildConfig
import com.duskwall.app.data.preferences.DuskWallPreferencesRepository
import com.duskwall.app.data.remote.AppUpdateRepository
import com.duskwall.app.domain.model.UpdateSource
import com.duskwall.app.wallpaper.ThemeDetectionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val preferencesRepository: DuskWallPreferencesRepository,
    private val appUpdateRepository: AppUpdateRepository,
    private val themeDetectionManager: ThemeDetectionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private var hasTriggeredInitialAutoCheck = false
    private var autoHandledReleaseVersion: String? = null

    var onAutoUpdateActionRequested: ((source: UpdateSource, downloadOrStoreUrl: String, assetName: String?) -> Unit)? =
        null

    init {
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collectLatest { prefs ->
                val unsplashAvailable = hasBuiltInUnsplashAccess() || prefs.hasCustomUnsplashKey
                _uiState.update { state ->
                    state.copy(
                        preferences = prefs,
                        liveAudioVolumeSlider = prefs.liveAudioVolume,
                        isUnsplashAvailable = unsplashAvailable
                    )
                }

                if (BuildConfig.ALLOW_GITHUB_SELF_UPDATE &&
                    !hasTriggeredInitialAutoCheck &&
                    prefs.autoCheckUpdatesEnabled
                ) {
                    hasTriggeredInitialAutoCheck = true
                    val elapsedMs = System.currentTimeMillis() - prefs.lastUpdateCheckEpochMs
                    if (elapsedMs >= AUTO_CHECK_INTERVAL_MS) {
                        checkForUpdates(manual = false)
                    }
                }
            }
        }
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

    fun onAutoCheckUpdatesToggled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoCheckUpdatesEnabled(enabled)
        }
    }

    fun onAutoUpdateToggled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoUpdateEnabled(enabled)
        }
    }

    fun onToggleUpdateSource(source: UpdateSource, enabled: Boolean) {
        if (!BuildConfig.ALLOW_GITHUB_SELF_UPDATE) return
        if (source != UpdateSource.GITHUB) return
        if (!enabled) {
            _uiState.update {
                it.copy(statusMessage = "GitHub is required as the update source for this build.")
            }
            return
        }
        viewModelScope.launch {
            preferencesRepository.setUpdateSourceGithubEnabled(true)
        }
    }

    fun checkForUpdates(manual: Boolean = true) {
        if (!BuildConfig.ALLOW_GITHUB_SELF_UPDATE) return
        if (_uiState.value.isCheckingUpdates) return
        val prefs = _uiState.value.preferences

        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingUpdates = true) }
            val summary = appUpdateRepository.checkForUpdates(
                checkGithub = true,
                checkPhonePe = false,
                installedVersion = BuildConfig.VERSION_NAME
            )
            preferencesRepository.setLastUpdateCheckEpochMs(summary.checkedAtEpochMs)

            val githubStatus = summary.githubStatus
            val statusMsg = when {
                !manual && githubStatus?.hasUpdate != true -> null
                githubStatus?.hasUpdate == true ->
                    "Update available: v${githubStatus.latestVersion.orEmpty()} — tap Changelogs to compare."
                githubStatus?.errorMessage != null ->
                    "Could not reach GitHub Releases. Check your internet connection."
                manual -> "You're on the latest version (v${BuildConfig.VERSION_NAME})."
                else -> null
            }

            _uiState.update {
                it.copy(
                    isCheckingUpdates = false,
                    updateSummary = summary,
                    isChangelogSheetVisible = false,
                    statusMessage = statusMsg
                )
            }

            if (prefs.autoUpdateEnabled && githubStatus?.hasUpdate == true) {
                val targetVersion = githubStatus.latestVersion
                if (targetVersion != null && autoHandledReleaseVersion != targetVersion) {
                    autoHandledReleaseVersion = targetVersion
                    val url = githubStatus.apkDownloadUrl ?: githubStatus.actionUrl.orEmpty()
                    if (url.isNotBlank()) {
                        onAutoUpdateActionRequested?.invoke(
                            UpdateSource.GITHUB,
                            url,
                            githubStatus.assetName
                        )
                    }
                }
            }
        }
    }

    fun setChangelogSheetVisible(visible: Boolean) {
        if (visible && !BuildConfig.ALLOW_GITHUB_SELF_UPDATE) return
        _uiState.update { it.copy(isChangelogSheetVisible = visible) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun hasBuiltInUnsplashAccess(): Boolean {
        return BuildConfig.UNSPLASH_PROXY_BASE_URL.isNotBlank() ||
            BuildConfig.UNSPLASH_ACCESS_KEY.isNotBlank()
    }

    companion object {
        private const val AUTO_CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L

        fun Factory(
            preferencesRepository: DuskWallPreferencesRepository,
            appUpdateRepository: AppUpdateRepository,
            themeDetectionManager: ThemeDetectionManager
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return SettingsViewModel(
                    preferencesRepository = preferencesRepository,
                    appUpdateRepository = appUpdateRepository,
                    themeDetectionManager = themeDetectionManager
                ) as T
            }
        }
    }
}

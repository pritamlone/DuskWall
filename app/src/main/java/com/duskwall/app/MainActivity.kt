package com.duskwall.app

import android.Manifest
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.duskwall.app.domain.model.AppSetupStatus
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.service.DuskWallLiveService
import com.duskwall.app.ui.bookmarks.SavedViewModel
import com.duskwall.app.ui.dashboard.DashboardViewModel
import com.duskwall.app.ui.live.LiveViewModel
import com.duskwall.app.ui.navigation.DuskWallNavHost
import com.duskwall.app.ui.onboarding.OnboardingScreen
import com.duskwall.app.ui.theme.DuskWallTheme
import com.duskwall.app.ui.unsplash.UnsplashViewModel
import com.duskwall.app.util.AppSetupHelper
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val dashboardViewModel: DashboardViewModel by viewModels {
        val container = (application as DuskWallApplication).container
        DashboardViewModel.Factory(
            preferencesRepository = container.preferencesRepository,
            localMediaManager = container.localMediaManager,
            localWallpaperRepository = container.localWallpaperRepository,
            wallpaperRepository = container.wallpaperRepository,
            themeDetectionManager = container.themeDetectionManager
        )
    }

    private val liveViewModel: LiveViewModel by viewModels {
        val container = (application as DuskWallApplication).container
        LiveViewModel.Factory(
            preferencesRepository = container.preferencesRepository,
            localMediaManager = container.localMediaManager,
            localWallpaperRepository = container.localWallpaperRepository,
            wallpaperRepository = container.wallpaperRepository,
            videoMetadataInspector = container.videoMetadataInspector,
            wallpaperEngine = container.wallpaperEngine,
            themeDetectionManager = container.themeDetectionManager
        )
    }

    private val unsplashViewModel: UnsplashViewModel by viewModels {
        val container = (application as DuskWallApplication).container
        UnsplashViewModel.Factory(
            unsplashRepository = container.unsplashRepository,
            preferencesRepository = container.preferencesRepository,
            localMediaManager = container.localMediaManager,
            localWallpaperRepository = container.localWallpaperRepository,
            wallpaperRepository = container.wallpaperRepository,
            themeDetectionManager = container.themeDetectionManager
        )
    }

    private val savedViewModel: SavedViewModel by viewModels {
        val container = (application as DuskWallApplication).container
        SavedViewModel.Factory(
            localWallpaperRepository = container.localWallpaperRepository,
            unsplashRepository = container.unsplashRepository,
            wallpaperRepository = container.wallpaperRepository,
            preferencesRepository = container.preferencesRepository,
            localMediaManager = container.localMediaManager,
            videoMetadataInspector = container.videoMetadataInspector,
            themeDetectionManager = container.themeDetectionManager
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val appContainer = (application as DuskWallApplication).container
            val prefsSnapshot by appContainer.preferencesRepository.preferencesFlow
                .collectAsStateWithLifecycle(initialValue = null)
            val dashboardState by dashboardViewModel.uiState.collectAsStateWithLifecycle()
            val liveState by liveViewModel.uiState.collectAsStateWithLifecycle()
            val unsplashState by unsplashViewModel.uiState.collectAsStateWithLifecycle()
            val savedState by savedViewModel.uiState.collectAsStateWithLifecycle()
            // Pending picker modes stored in ViewModel SavedStateHandle (survives Activity relaunches)
            var showOnboardingManually by remember { mutableStateOf(false) }
            val coroutineScope = rememberCoroutineScope()

            var setupStatus by remember {
                mutableStateOf(
                    AppSetupHelper.inspectStatus(
                        context = this@MainActivity,
                        lockScreenCarouselReviewed = false
                    )
                )
            }
            var notifLaunchMs by remember { mutableLongStateOf(0L) }
            var notifPromptTried by remember { mutableStateOf(false) }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                val quickAutoDenial = SystemClock.elapsedRealtime() - notifLaunchMs < 350L
                if (!granted && (quickAutoDenial || notifPromptTried)) {
                    AppSetupHelper.openNotificationSettings(this@MainActivity)
                }
                notifPromptTried = true
                setupStatus = AppSetupHelper.inspectStatus(
                    context = this@MainActivity,
                    lockScreenCarouselReviewed = prefsSnapshot?.lockScreenCarouselReviewed ?: false
                )
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, prefsSnapshot?.lockScreenCarouselReviewed) {
                val reviewed = prefsSnapshot?.lockScreenCarouselReviewed ?: false
                setupStatus = AppSetupHelper.inspectStatus(this@MainActivity, reviewed)
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        setupStatus = AppSetupHelper.inspectStatus(
                            context = this@MainActivity,
                            lockScreenCarouselReviewed = prefsSnapshot?.lockScreenCarouselReviewed ?: false
                        )
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            val onConfigureNotifications: () -> Unit = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    AppSetupHelper.shouldRequestNotificationRuntimePermission(this@MainActivity) &&
                    !notifPromptTried
                ) {
                    notifLaunchMs = SystemClock.elapsedRealtime()
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    AppSetupHelper.openNotificationSettings(this@MainActivity)
                }
            }
            val onConfigureBattery: () -> Unit = {
                AppSetupHelper.openBatteryOptimizationSettings(this@MainActivity)
            }
            val onConfigureAutoRevoke: () -> Unit = {
                AppSetupHelper.openAppInfoSettings(this@MainActivity)
            }
            val onOpenLockScreenSettings: () -> Unit = {
                AppSetupHelper.openLockScreenSettings(this@MainActivity)
            }
            val onToggleLockCarouselDone: (Boolean) -> Unit = { done ->
                coroutineScope.launch {
                    appContainer.preferencesRepository.setLockScreenCarouselReviewed(done)
                }
            }

            val photoPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickVisualMedia()
            ) { uri ->
                if (uri != null) {
                    dashboardViewModel.onPhotoPicked(
                        mode = dashboardViewModel.currentPendingPickerMode(),
                        sourceUri = uri
                    )
                }
            }

            val documentImageLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    val hasPersistableGrant = tryTakePersistableReadPermission(uri)
                    dashboardViewModel.onDocumentImagePicked(
                        mode = dashboardViewModel.currentPendingPickerMode(),
                        documentUri = uri,
                        hasPersistableGrant = hasPersistableGrant
                    )
                }
            }

            val folderPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocumentTree()
            ) { treeUri ->
                if (treeUri != null) {
                    tryTakePersistableReadPermission(treeUri)
                    dashboardViewModel.onFolderPicked(
                        mode = dashboardViewModel.currentPendingPickerMode(),
                        folderUri = treeUri
                    )
                }
            }

            val videoGalleryPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickVisualMedia()
            ) { uri ->
                if (uri != null) {
                    val hasPersistableGrant = tryTakePersistableReadPermission(uri)
                    liveViewModel.onGalleryVideoPicked(
                        mode = liveViewModel.currentPendingVideoPickerMode(),
                        sourceUri = uri,
                        hasPersistableGrant = hasPersistableGrant
                    )
                }
            }

            val videoDocumentLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    val hasPersistableGrant = tryTakePersistableReadPermission(uri)
                    liveViewModel.onDocumentVideoPicked(
                        mode = liveViewModel.currentPendingVideoPickerMode(),
                        documentUri = uri,
                        hasPersistableGrant = hasPersistableGrant
                    )
                }
            }

            val videoFolderPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocumentTree()
            ) { treeUri ->
                if (treeUri != null) {
                    tryTakePersistableReadPermission(treeUri)
                    liveViewModel.onVideoFolderPicked(
                        mode = liveViewModel.currentPendingVideoPickerMode(),
                        folderUri = treeUri
                    )
                }
            }

            val loadedPrefs = prefsSnapshot
            DuskWallTheme {
                when {
                    loadedPrefs == null -> {
                        Box(modifier = Modifier.fillMaxSize())
                    }
                    !loadedPrefs.onboardingCompleted || showOnboardingManually -> {
                        OnboardingScreen(
                            status = setupStatus,
                            onConfigureNotifications = onConfigureNotifications,
                            onConfigureBattery = onConfigureBattery,
                            onConfigureAutoRevoke = onConfigureAutoRevoke,
                            onOpenLockScreenSettings = onOpenLockScreenSettings,
                            onToggleLockCarouselDone = onToggleLockCarouselDone,
                            onContinue = {
                                showOnboardingManually = false
                                coroutineScope.launch {
                                    appContainer.preferencesRepository.setOnboardingCompleted(true)
                                }
                            },
                            onSkip = {
                                showOnboardingManually = false
                                coroutineScope.launch {
                                    appContainer.preferencesRepository.setOnboardingCompleted(true)
                                }
                            }
                        )
                    }
                    else -> {
                        DuskWallNavHost(
                    dashboardState = dashboardState,
                    liveState = liveState,
                    unsplashState = unsplashState,
                    savedState = savedState,
                    onPickImage = { mode ->
                        dashboardViewModel.setPendingPickerMode(mode)
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onSelectImageFile = { mode ->
                        dashboardViewModel.setPendingPickerMode(mode)
                        documentImageLauncher.launch(arrayOf("image/*"))
                    },
                    onPickFolder = { mode ->
                        dashboardViewModel.setPendingPickerMode(mode)
                        folderPickerLauncher.launch(null)
                    },
                    onShuffleSlot = dashboardViewModel::onShuffleSlot,
                    onClearSlot = dashboardViewModel::onClearSlot,
                    onTargetSelected = dashboardViewModel::onTargetSelected,
                    onDimmingChanged = dashboardViewModel::onDimmingSliderChanged,
                    onDimmingCommitted = dashboardViewModel::onDimmingSliderCommit,
                    onSyncNow = dashboardViewModel::onSyncNow,
                    onOpenDisplaySettings = ::openSystemDisplaySettings,
                    onEnableInstantEngine = ::launchInstantLiveWallpaperPicker,
                    onOpenStaticEditor = dashboardViewModel::onOpenStaticEditor,
                    onSaveStaticEdit = dashboardViewModel::onSaveStaticEdit,
                    onOpenPreview = { mode ->
                        dashboardViewModel.onTogglePreviewDialog(true, mode)
                    },
                    onDismissPreview = {
                        dashboardViewModel.onTogglePreviewDialog(false)
                    },
                    onPreviewModeSelected = dashboardViewModel::onPreviewModeSelected,
                    onOpenSettings = {
                        dashboardViewModel.onToggleSettingsSheet(true)
                    },
                    onDismissSettings = {
                        dashboardViewModel.onToggleSettingsSheet(false)
                    },
                    onToggleAutoSync = dashboardViewModel::onAutoSyncToggled,
                    onLoadCustomKey = dashboardViewModel::loadDecryptedCustomUnsplashKey,
                    onSaveCustomKey = { key ->
                        dashboardViewModel.onSaveCustomUnsplashKey(key)
                        unsplashViewModel.refreshIfIdle()
                    },
                    setupStatus = setupStatus,
                    onConfigureNotifications = onConfigureNotifications,
                    onConfigureBattery = onConfigureBattery,
                    onConfigureAutoRevoke = onConfigureAutoRevoke,
                    onOpenLockScreenSettings = onOpenLockScreenSettings,
                    onToggleLockCarouselDone = onToggleLockCarouselDone,
                    onReopenSetup = { showOnboardingManually = true },
                    onDashboardStatusShown = dashboardViewModel::clearStatusMessage,
                    onPickGalleryVideo = { mode ->
                        liveViewModel.setPendingVideoPickerMode(mode)
                        videoGalleryPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    onSelectVideoFile = { mode ->
                        liveViewModel.setPendingVideoPickerMode(mode)
                        videoDocumentLauncher.launch(arrayOf("video/*"))
                    },
                    onPickVideoFolder = { mode ->
                        liveViewModel.setPendingVideoPickerMode(mode)
                        videoFolderPickerLauncher.launch(null)
                    },
                    onShuffleVideoSlot = liveViewModel::onShuffleVideoSlot,
                    onClearVideoSlot = liveViewModel::onClearVideoSlot,
                    onOpenTrimCropEditor = liveViewModel::onOpenTrimCropEditor,
                    onSaveVideoTrimAndCrop = liveViewModel::onSaveVideoTrimAndCrop,
                    onLiveTargetSelected = liveViewModel::onLiveTargetSelected,
                    onApplyLiveWallpaper = {
                        liveViewModel.onApplyLiveWallpaper(::launchInstantLiveWallpaperPicker)
                    },
                    onOpenLivePreview = { mode ->
                        liveViewModel.onTogglePreviewDialog(true, mode)
                    },
                    onDismissLivePreview = {
                        liveViewModel.onTogglePreviewDialog(false)
                    },
                    onLivePreviewModeSelected = liveViewModel::onPreviewModeSelected,
                    onOpenLiveAudioSettings = {
                        liveViewModel.onToggleAudioSettingsSheet(true)
                    },
                    onDismissLiveAudioSettings = {
                        liveViewModel.onToggleAudioSettingsSheet(false)
                    },
                    onLiveAudioEnabledToggled = liveViewModel::onLiveAudioEnabledToggled,
                    onLiveAudioVolumeChanged = liveViewModel::onLiveAudioVolumeChanged,
                    onLiveAudioVolumeCommitted = liveViewModel::onLiveAudioVolumeCommitted,
                    onLiveAudioMuteWhenMediaPlayingToggled = liveViewModel::onLiveAudioMuteWhenMediaPlayingToggled,
                    onLiveAudioMuteOnBluetoothToggled = liveViewModel::onLiveAudioMuteOnBluetoothToggled,
                    onLiveAudioMuteOnWiredHeadsetToggled = liveViewModel::onLiveAudioMuteOnWiredHeadsetToggled,
                    onLiveAudioMuteOnPhoneSpeakerToggled = liveViewModel::onLiveAudioMuteOnPhoneSpeakerToggled,
                    onLiveAudioMuteInSilentOrVibrateToggled = liveViewModel::onLiveAudioMuteInSilentOrVibrateToggled,
                    onVideoScalingSelected = liveViewModel::onScalingModeSelected,
                    onVideoSpeedSelected = liveViewModel::onPlaybackSpeedSelected,
                    onVideoDimmingChanged = liveViewModel::onDimmingSliderChanged,
                    onVideoDimmingCommitted = liveViewModel::onDimmingSliderCommitted,
                    onVideoSmoothLoopToggled = liveViewModel::onSmoothLoopToggled,
                    onVideoBatterySaverToggled = liveViewModel::onPauseInBatterySaverToggled,
                    onVideoDoubleTapToggled = liveViewModel::onDoubleTapPauseToggled,
                    onLiveStatusShown = liveViewModel::clearStatusMessage,
                    onSearchQueryChanged = unsplashViewModel::onSearchQueryChanged,
                    onSubmitSearch = unsplashViewModel::submitSearch,
                    onSelectCategory = unsplashViewModel::loadCategory,
                    onSelectUnsplashPhoto = unsplashViewModel::onSelectPhoto,
                    onToggleBookmark = unsplashViewModel::onToggleBookmark,
                    onToggleUnsplashFavorite = unsplashViewModel::onToggleFavorite,
                    onApplyUnsplashPhoto = unsplashViewModel::onApplyPhotoToSlot,
                    onUnsplashRefresh = unsplashViewModel::refreshIfIdle,
                    onUnsplashStatusShown = unsplashViewModel::clearStatusMessage,
                    onSelectSavedSection = savedViewModel::selectSection,
                    onToggleLocalFavoritesFilter = savedViewModel::toggleLocalFavoritesFilter,
                    onToggleUnsplashFavoritesFilter = savedViewModel::toggleUnsplashFavoritesFilter,
                    onToggleLocalFavorite = savedViewModel::toggleLocalFavorite,
                    onRemoveLocal = savedViewModel::removeLocalWallpaper,
                    onApplyLocal = savedViewModel::applyLocalWallpaper,
                    onToggleSavedUnsplashFavorite = savedViewModel::toggleUnsplashFavorite,
                    onRemoveSavedUnsplash = savedViewModel::removeUnsplashBookmark,
                    onApplySavedUnsplash = savedViewModel::applyUnsplashWallpaper,
                    onSelectSavedUnsplashDetail = savedViewModel::selectUnsplashDetail,
                    onSavedStatusShown = savedViewModel::clearStatusMessage
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        dashboardViewModel.onConfigurationUpdated(resources.configuration)
        liveViewModel.onConfigurationUpdated(resources.configuration)
        liveViewModel.reconcileSystemLiveStateOnResume()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        dashboardViewModel.onConfigurationUpdated(newConfig)
        liveViewModel.onConfigurationUpdated(newConfig)
    }

    private fun tryTakePersistableReadPermission(uri: android.net.Uri): Boolean {
        return runCatching {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            true
        }.getOrDefault(false)
    }

    private fun openSystemDisplaySettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
        }
    }

    private fun launchInstantLiveWallpaperPicker() {
        val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                ComponentName(this@MainActivity, DuskWallLiveService::class.java)
            )
        }
        runCatching {
            startActivity(intent)
        }.onFailure {
            runCatching {
                startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
            }
        }
    }
}

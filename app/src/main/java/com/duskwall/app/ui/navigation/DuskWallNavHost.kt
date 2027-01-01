package com.duskwall.app.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.duskwall.app.domain.model.AppSetupStatus
import com.duskwall.app.domain.model.LocalWallpaper
import com.duskwall.app.domain.model.SavedUnsplashWallpaper
import com.duskwall.app.domain.model.StaticImageEdit
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.UnsplashPhoto
import com.duskwall.app.domain.model.UpdateSource
import com.duskwall.app.domain.model.VideoPlaybackSpeed
import com.duskwall.app.domain.model.VideoScalingMode
import com.duskwall.app.domain.model.VideoTransformEdits
import com.duskwall.app.domain.model.WallpaperTarget
import com.duskwall.app.ui.bookmarks.BookmarksScreen
import com.duskwall.app.ui.bookmarks.SavedSection
import com.duskwall.app.ui.bookmarks.SavedUiState
import com.duskwall.app.ui.components.StaticImageEditorDialog
import com.duskwall.app.ui.components.WallpaperPreviewDialog
import com.duskwall.app.ui.dashboard.DashboardScreen
import com.duskwall.app.ui.dashboard.DashboardUiState
import com.duskwall.app.ui.live.LiveScreen
import com.duskwall.app.ui.live.LiveUiState
import com.duskwall.app.ui.live.LiveVideoPreviewDialog
import com.duskwall.app.ui.live.LiveVideoTrimCropDialog
import com.duskwall.app.ui.settings.SettingsScreen
import com.duskwall.app.ui.settings.SettingsUiState
import com.duskwall.app.ui.unsplash.UnsplashCategory
import com.duskwall.app.ui.unsplash.UnsplashScreen
import com.duskwall.app.ui.unsplash.UnsplashUiState

enum class DuskWallRoute(val route: String, val label: String, val icon: ImageVector) {
    STATIC("static", "Static", Icons.Rounded.Wallpaper),
    LIVE("live", "Live", Icons.Rounded.PlayCircle),
    DISCOVER("discover", "Discover", Icons.Rounded.Explore),
    BOOKMARKS("bookmarks", "Saved", Icons.Rounded.Bookmark),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings)
}

@Composable
fun DuskWallNavHost(
    dashboardState: DashboardUiState,
    liveState: LiveUiState,
    unsplashState: UnsplashUiState,
    savedState: SavedUiState,
    settingsState: SettingsUiState,
    onPickImage: (ThemeMode) -> Unit,
    onSelectImageFile: (ThemeMode) -> Unit,
    onPickFolder: (ThemeMode) -> Unit,
    onShuffleSlot: (ThemeMode) -> Unit,
    onClearSlot: (ThemeMode) -> Unit,
    onTargetSelected: (WallpaperTarget) -> Unit,
    onDimmingChanged: (Float) -> Unit,
    onDimmingCommitted: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenDisplaySettings: () -> Unit,
    onEnableInstantEngine: () -> Unit,
    onOpenStaticEditor: (ThemeMode?) -> Unit,
    onSaveStaticEdit: (ThemeMode, StaticImageEdit) -> Unit,
    onOpenPreview: (ThemeMode?) -> Unit,
    onDismissPreview: () -> Unit,
    onPreviewModeSelected: (ThemeMode) -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onLoadCustomKey: suspend () -> String,
    onSaveCustomKey: (String) -> Unit,
    setupStatus: AppSetupStatus,
    onConfigureNotifications: () -> Unit,
    onConfigureBattery: () -> Unit,
    onConfigureAutoRevoke: () -> Unit,
    onOpenLockScreenSettings: () -> Unit,
    onToggleLockCarouselDone: (Boolean) -> Unit,
    onReopenSetup: () -> Unit,
    onDashboardStatusShown: () -> Unit,
    onPickGalleryVideo: (ThemeMode) -> Unit,
    onSelectVideoFile: (ThemeMode) -> Unit,
    onPickVideoFolder: (ThemeMode) -> Unit,
    onShuffleVideoSlot: (ThemeMode) -> Unit,
    onClearVideoSlot: (ThemeMode) -> Unit,
    onOpenTrimCropEditor: (ThemeMode?) -> Unit,
    onSaveVideoTrimAndCrop: (mode: ThemeMode, edits: VideoTransformEdits) -> Unit,
    onLiveTargetSelected: (WallpaperTarget) -> Unit,
    onApplyLiveWallpaper: () -> Unit,
    onOpenLivePreview: (ThemeMode?) -> Unit,
    onDismissLivePreview: () -> Unit,
    onLivePreviewModeSelected: (ThemeMode) -> Unit,
    onLiveAudioEnabledToggled: (Boolean) -> Unit,
    onLiveAudioVolumeChanged: (Float) -> Unit,
    onLiveAudioVolumeCommitted: () -> Unit,
    onLiveAudioMuteWhenMediaPlayingToggled: (Boolean) -> Unit,
    onLiveAudioMuteOnBluetoothToggled: (Boolean) -> Unit,
    onLiveAudioMuteOnWiredHeadsetToggled: (Boolean) -> Unit,
    onLiveAudioMuteOnPhoneSpeakerToggled: (Boolean) -> Unit,
    onLiveAudioMuteInSilentOrVibrateToggled: (Boolean) -> Unit,
    onVideoScalingSelected: (VideoScalingMode) -> Unit,
    onVideoSpeedSelected: (VideoPlaybackSpeed) -> Unit,
    onVideoDimmingChanged: (Float) -> Unit,
    onVideoDimmingCommitted: () -> Unit,
    onVideoSmoothLoopToggled: (Boolean) -> Unit,
    onVideoBatterySaverToggled: (Boolean) -> Unit,
    onVideoDoubleTapToggled: (Boolean) -> Unit,
    onLiveStatusShown: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onSelectCategory: (UnsplashCategory) -> Unit,
    onSelectUnsplashPhoto: (UnsplashPhoto?) -> Unit,
    onToggleBookmark: (UnsplashPhoto) -> Unit,
    onToggleUnsplashFavorite: (UnsplashPhoto) -> Unit,
    onApplyUnsplashPhoto: (UnsplashPhoto, ThemeMode) -> Unit,
    onUnsplashRefresh: () -> Unit,
    onUnsplashStatusShown: () -> Unit,
    onSelectSavedSection: (SavedSection) -> Unit,
    onToggleLocalFavoritesFilter: () -> Unit,
    onToggleUnsplashFavoritesFilter: () -> Unit,
    onToggleLocalFavorite: (LocalWallpaper) -> Unit,
    onRemoveLocal: (LocalWallpaper) -> Unit,
    onApplyLocal: (LocalWallpaper, ThemeMode) -> Unit,
    onToggleSavedUnsplashFavorite: (SavedUnsplashWallpaper) -> Unit,
    onRemoveSavedUnsplash: (UnsplashPhoto) -> Unit,
    onApplySavedUnsplash: (UnsplashPhoto, ThemeMode) -> Unit,
    onSelectSavedUnsplashDetail: (SavedUnsplashWallpaper?) -> Unit,
    onSavedStatusShown: () -> Unit,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onToggleAutoUpdate: (Boolean) -> Unit,
    onToggleUpdateSource: (UpdateSource, Boolean) -> Unit,
    onCheckUpdatesNow: () -> Unit,
    onDismissChangelogSheet: () -> Unit,
    onOpenChangelogSheet: () -> Unit,
    onTriggerUpdateInstall: (UpdateSource, String, String?) -> Unit,
    onSettingsStatusShown: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: DuskWallRoute.STATIC.route

    // Lifted scroll states preserve exact scroll offsets across tab switches without reload/re-query
    val staticScrollState = rememberScrollState()
    val liveScrollState = rememberScrollState()
    val discoverCategoryRowState = rememberLazyListState()
    val discoverGridState = rememberLazyStaggeredGridState()
    val savedLocalGridState = rememberLazyGridState()
    val savedUnsplashGridState = rememberLazyGridState()
    val settingsListState = rememberLazyListState()

    val showDiscover = dashboardState.isUnsplashAvailable

    // Bottom bar order: Static | Live | (Discover) | Saved | Settings
    val visibleDestinations = remember(showDiscover) {
        buildList {
            add(DuskWallRoute.STATIC)
            add(DuskWallRoute.LIVE)
            if (showDiscover) add(DuskWallRoute.DISCOVER)
            add(DuskWallRoute.BOOKMARKS)
            add(DuskWallRoute.SETTINGS)
        }
    }

    LaunchedEffect(showDiscover, currentRoute) {
        if (!showDiscover && currentRoute == DuskWallRoute.DISCOVER.route) {
            navController.navigate(DuskWallRoute.STATIC.route) {
                popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                launchSingleTop = true
            }
        }
        if (showDiscover && currentRoute == DuskWallRoute.DISCOVER.route) {
            onUnsplashRefresh()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing.only(
                WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
            ),
            bottomBar = {
                NavigationBar(
                    windowInsets = WindowInsets.navigationBars
                        .union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                ) {
                    visibleDestinations.forEach { dest ->
                        NavigationBarItem(
                            selected = currentRoute == dest.route,
                            onClick = {
                                navController.navigate(dest.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(imageVector = dest.icon, contentDescription = dest.label) },
                            label = { Text(dest.label) }
                        )
                    }
                }
            }
        ) { navPadding ->
            NavHost(
                navController = navController,
                startDestination = DuskWallRoute.STATIC.route,
                enterTransition = { fadeIn(animationSpec = tween(150)) },
                exitTransition = { fadeOut(animationSpec = tween(150)) },
                popEnterTransition = { fadeIn(animationSpec = tween(150)) },
                popExitTransition = { fadeOut(animationSpec = tween(150)) },
                modifier = Modifier.padding(bottom = navPadding.calculateBottomPadding())
            ) {
                composable(DuskWallRoute.STATIC.route) {
                    DashboardScreen(
                        uiState = dashboardState,
                        scrollState = staticScrollState,
                        onPickImage = onPickImage,
                        onSelectImageFile = onSelectImageFile,
                        onPickFolder = onPickFolder,
                        onShuffleSlot = onShuffleSlot,
                        onClearSlot = onClearSlot,
                        onTargetSelected = onTargetSelected,
                        onDimmingChanged = onDimmingChanged,
                        onDimmingCommitted = onDimmingCommitted,
                        onSyncNow = onSyncNow,
                        onOpenDisplaySettings = onOpenDisplaySettings,
                        onOpenStaticEditor = onOpenStaticEditor,
                        onOpenPreview = onOpenPreview,
                        onStatusShown = onDashboardStatusShown
                    )
                }

                composable(DuskWallRoute.LIVE.route) {
                    LiveScreen(
                        uiState = liveState,
                        scrollState = liveScrollState,
                        isLiveTabActive = currentRoute == DuskWallRoute.LIVE.route,
                        onPickGalleryVideo = onPickGalleryVideo,
                        onSelectVideoFile = onSelectVideoFile,
                        onPickVideoFolder = onPickVideoFolder,
                        onShuffleVideoSlot = onShuffleVideoSlot,
                        onClearVideoSlot = onClearVideoSlot,
                        onOpenTrimCropEditor = onOpenTrimCropEditor,
                        onLiveTargetSelected = onLiveTargetSelected,
                        onApplyLiveWallpaper = onApplyLiveWallpaper,
                        onOpenPreview = onOpenLivePreview,
                        onScalingModeSelected = onVideoScalingSelected,
                        onPlaybackSpeedSelected = onVideoSpeedSelected,
                        onDimmingChanged = onVideoDimmingChanged,
                        onDimmingCommitted = onVideoDimmingCommitted,
                        onSmoothLoopToggled = onVideoSmoothLoopToggled,
                        onPauseInBatterySaverToggled = onVideoBatterySaverToggled,
                        onDoubleTapPauseToggled = onVideoDoubleTapToggled,
                        onStatusShown = onLiveStatusShown
                    )
                }

                composable(DuskWallRoute.DISCOVER.route) {
                    UnsplashScreen(
                        uiState = unsplashState,
                        categoryListState = discoverCategoryRowState,
                        gridState = discoverGridState,
                        onSearchQueryChanged = onSearchQueryChanged,
                        onSubmitSearch = onSubmitSearch,
                        onSelectCategory = onSelectCategory,
                        onSelectPhoto = onSelectUnsplashPhoto,
                        onToggleBookmark = onToggleBookmark,
                        onToggleFavorite = onToggleUnsplashFavorite,
                        onApplyPhoto = onApplyUnsplashPhoto,
                        onStatusShown = onUnsplashStatusShown
                    )
                }

                composable(DuskWallRoute.BOOKMARKS.route) {
                    BookmarksScreen(
                        uiState = savedState,
                        isUnsplashAvailable = dashboardState.isUnsplashAvailable,
                        localGridState = savedLocalGridState,
                        unsplashGridState = savedUnsplashGridState,
                        onSelectSection = onSelectSavedSection,
                        onToggleLocalFavoritesFilter = onToggleLocalFavoritesFilter,
                        onToggleUnsplashFavoritesFilter = onToggleUnsplashFavoritesFilter,
                        onToggleLocalFavorite = onToggleLocalFavorite,
                        onRemoveLocal = onRemoveLocal,
                        onApplyLocal = onApplyLocal,
                        onToggleUnsplashFavorite = onToggleSavedUnsplashFavorite,
                        onRemoveUnsplash = onRemoveSavedUnsplash,
                        onApplyUnsplash = onApplySavedUnsplash,
                        onSelectUnsplashDetail = onSelectSavedUnsplashDetail,
                        onStatusShown = onSavedStatusShown
                    )
                }

                composable(DuskWallRoute.SETTINGS.route) {
                    SettingsScreen(
                        uiState = settingsState,
                        setupStatus = setupStatus,
                        listState = settingsListState,
                        onConfigureNotifications = onConfigureNotifications,
                        onConfigureBattery = onConfigureBattery,
                        onConfigureAutoRevoke = onConfigureAutoRevoke,
                        onOpenLockScreenSettings = onOpenLockScreenSettings,
                        onToggleLockCarouselDone = onToggleLockCarouselDone,
                        onReopenSetup = onReopenSetup,
                        onToggleAutoSync = onToggleAutoSync,
                        onOpenDisplaySettings = onOpenDisplaySettings,
                        onEnableInstantEngine = onEnableInstantEngine,
                        onToggleLiveAudioEnabled = onLiveAudioEnabledToggled,
                        onLiveAudioVolumeChanged = onLiveAudioVolumeChanged,
                        onLiveAudioVolumeCommitted = onLiveAudioVolumeCommitted,
                        onToggleMuteWhenMediaPlaying = onLiveAudioMuteWhenMediaPlayingToggled,
                        onToggleMuteInSilentOrVibrate = onLiveAudioMuteInSilentOrVibrateToggled,
                        onToggleMuteOnBluetooth = onLiveAudioMuteOnBluetoothToggled,
                        onToggleMuteOnWiredHeadset = onLiveAudioMuteOnWiredHeadsetToggled,
                        onToggleMuteOnPhoneSpeaker = onLiveAudioMuteOnPhoneSpeakerToggled,
                        onLoadCustomKey = onLoadCustomKey,
                        onSaveCustomKey = onSaveCustomKey,
                        onToggleAutoCheckUpdates = onToggleAutoCheckUpdates,
                        onToggleAutoUpdate = onToggleAutoUpdate,
                        onToggleUpdateSource = onToggleUpdateSource,
                        onCheckUpdatesNow = onCheckUpdatesNow,
                        onDismissChangelogSheet = onDismissChangelogSheet,
                        onOpenChangelogSheet = onOpenChangelogSheet,
                        onTriggerUpdateInstall = onTriggerUpdateInstall,
                        onStatusShown = onSettingsStatusShown
                    )
                }
            }
        }

        // Full-screen GPU-composited overlays rendered directly inside MainActivity window
        // (avoids heavyweight OS Dialog window creation and surface allocation lag).
        AnimatedVisibility(
            visible = dashboardState.isPreviewDialogVisible,
            enter = fadeIn(animationSpec = tween(150)),
            exit = fadeOut(animationSpec = tween(120))
        ) {
            WallpaperPreviewDialog(
                preferences = dashboardState.preferences,
                previewMode = dashboardState.previewMode,
                dimmingPercent = dashboardState.liveDimmingSlider,
                onSelectPreviewMode = onPreviewModeSelected,
                onDismiss = onDismissPreview
            )
        }

        val editingStaticMode = dashboardState.editingStaticMode
        AnimatedVisibility(
            visible = editingStaticMode != null,
            enter = fadeIn(animationSpec = tween(150)),
            exit = fadeOut(animationSpec = tween(120))
        ) {
            if (editingStaticMode != null) {
                StaticImageEditorDialog(
                    mode = editingStaticMode,
                    slot = dashboardState.preferences.slotFor(editingStaticMode),
                    dimmingPercent = dashboardState.liveDimmingSlider,
                    onSave = { edit -> onSaveStaticEdit(editingStaticMode, edit) },
                    onDismiss = { onOpenStaticEditor(null) }
                )
            }
        }

        AnimatedVisibility(
            visible = liveState.isPreviewDialogVisible,
            enter = fadeIn(animationSpec = tween(150)),
            exit = fadeOut(animationSpec = tween(120))
        ) {
            LiveVideoPreviewDialog(
                preferences = liveState.preferences,
                previewMode = liveState.previewMode,
                dimmingPercent = liveState.liveDimmingSlider,
                onSelectPreviewMode = onLivePreviewModeSelected,
                onDismiss = onDismissLivePreview
            )
        }

        val editingTrimMode = liveState.editingTrimCropMode
        AnimatedVisibility(
            visible = editingTrimMode != null,
            enter = fadeIn(animationSpec = tween(150)),
            exit = fadeOut(animationSpec = tween(120))
        ) {
            if (editingTrimMode != null) {
                LiveVideoTrimCropDialog(
                    mode = editingTrimMode,
                    slot = liveState.preferences.videoSlotFor(editingTrimMode),
                    scalingMode = liveState.preferences.videoScalingMode,
                    dimmingPercent = liveState.liveDimmingSlider,
                    onSave = { edits ->
                        onSaveVideoTrimAndCrop(editingTrimMode, edits)
                    },
                    onDismiss = { onOpenTrimCropEditor(null) }
                )
            }
        }
    }
}

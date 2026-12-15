package com.duskwall.app.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.duskwall.app.domain.model.VideoPlaybackSpeed
import com.duskwall.app.domain.model.VideoScalingMode
import com.duskwall.app.domain.model.WallpaperTarget
import com.duskwall.app.ui.bookmarks.BookmarksScreen
import com.duskwall.app.ui.bookmarks.SavedSection
import com.duskwall.app.ui.bookmarks.SavedUiState
import com.duskwall.app.ui.dashboard.DashboardScreen
import com.duskwall.app.ui.dashboard.DashboardUiState
import com.duskwall.app.ui.live.LiveScreen
import com.duskwall.app.ui.live.LiveUiState
import com.duskwall.app.ui.unsplash.UnsplashCategory
import com.duskwall.app.ui.unsplash.UnsplashScreen
import com.duskwall.app.ui.unsplash.UnsplashUiState

enum class DuskWallRoute(val route: String, val label: String, val icon: ImageVector) {
    STATIC("static", "Static", Icons.Rounded.Wallpaper),
    LIVE("live", "Live", Icons.Rounded.PlayCircle),
    DISCOVER("discover", "Discover", Icons.Rounded.Explore),
    BOOKMARKS("bookmarks", "Saved", Icons.Rounded.Bookmark)
}

@Composable
fun DuskWallNavHost(
    dashboardState: DashboardUiState,
    liveState: LiveUiState,
    unsplashState: UnsplashUiState,
    savedState: SavedUiState,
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
    onOpenSettings: () -> Unit,
    onDismissSettings: () -> Unit,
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
    onSaveVideoTrimAndCrop: (
        mode: ThemeMode,
        trimStartMs: Long,
        trimEndMs: Long?,
        cropScale: Float,
        cropOffsetX: Float,
        cropOffsetY: Float,
        rotationDegrees: Int,
        isMirrored: Boolean
    ) -> Unit,
    onLiveTargetSelected: (WallpaperTarget) -> Unit,
    onApplyLiveWallpaper: () -> Unit,
    onOpenLivePreview: (ThemeMode?) -> Unit,
    onDismissLivePreview: () -> Unit,
    onLivePreviewModeSelected: (ThemeMode) -> Unit,
    onOpenLiveAudioSettings: () -> Unit,
    onDismissLiveAudioSettings: () -> Unit,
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
    onSavedStatusShown: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: DuskWallRoute.STATIC.route

    val showDiscover = dashboardState.isUnsplashAvailable

    // Required bottom bar order: Static | Live | Discover | Saved
    val visibleDestinations = buildList {
        add(DuskWallRoute.STATIC)
        add(DuskWallRoute.LIVE)
        if (showDiscover) add(DuskWallRoute.DISCOVER)
        add(DuskWallRoute.BOOKMARKS)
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

    Scaffold(
        bottomBar = {
            NavigationBar {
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
            enterTransition = { fadeIn(animationSpec = tween(220)) },
            exitTransition = { fadeOut(animationSpec = tween(180)) },
            popEnterTransition = { fadeIn(animationSpec = tween(220)) },
            popExitTransition = { fadeOut(animationSpec = tween(180)) },
            modifier = Modifier.padding(bottom = navPadding.calculateBottomPadding())
        ) {
            composable(DuskWallRoute.STATIC.route) {
                DashboardScreen(
                    uiState = dashboardState,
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
                    onEnableInstantEngine = onEnableInstantEngine,
                    onOpenStaticEditor = onOpenStaticEditor,
                    onSaveStaticEdit = onSaveStaticEdit,
                    onOpenPreview = onOpenPreview,
                    onDismissPreview = onDismissPreview,
                    onPreviewModeSelected = onPreviewModeSelected,
                    onOpenSettings = onOpenSettings,
                    onDismissSettings = onDismissSettings,
                    onToggleAutoSync = onToggleAutoSync,
                    onLoadCustomKey = onLoadCustomKey,
                    onSaveCustomKey = onSaveCustomKey,
                    setupStatus = setupStatus,
                    onConfigureNotifications = onConfigureNotifications,
                    onConfigureBattery = onConfigureBattery,
                    onConfigureAutoRevoke = onConfigureAutoRevoke,
                    onOpenLockScreenSettings = onOpenLockScreenSettings,
                    onToggleLockCarouselDone = onToggleLockCarouselDone,
                    onReopenSetup = onReopenSetup,
                    onStatusShown = onDashboardStatusShown
                )
            }

            composable(DuskWallRoute.LIVE.route) {
                LiveScreen(
                    uiState = liveState,
                    isLiveTabActive = currentRoute == DuskWallRoute.LIVE.route,
                    onPickGalleryVideo = onPickGalleryVideo,
                    onSelectVideoFile = onSelectVideoFile,
                    onPickVideoFolder = onPickVideoFolder,
                    onShuffleVideoSlot = onShuffleVideoSlot,
                    onClearVideoSlot = onClearVideoSlot,
                    onOpenTrimCropEditor = onOpenTrimCropEditor,
                    onSaveTrimAndCrop = onSaveVideoTrimAndCrop,
                    onLiveTargetSelected = onLiveTargetSelected,
                    onApplyLiveWallpaper = onApplyLiveWallpaper,
                    onOpenPreview = onOpenLivePreview,
                    onDismissPreview = onDismissLivePreview,
                    onPreviewModeSelected = onLivePreviewModeSelected,
                    onOpenAudioSettings = onOpenLiveAudioSettings,
                    onDismissAudioSettings = onDismissLiveAudioSettings,
                    onLiveAudioEnabledToggled = onLiveAudioEnabledToggled,
                    onLiveAudioVolumeChanged = onLiveAudioVolumeChanged,
                    onLiveAudioVolumeCommitted = onLiveAudioVolumeCommitted,
                    onLiveAudioMuteWhenMediaPlayingToggled = onLiveAudioMuteWhenMediaPlayingToggled,
                    onLiveAudioMuteOnBluetoothToggled = onLiveAudioMuteOnBluetoothToggled,
                    onLiveAudioMuteOnWiredHeadsetToggled = onLiveAudioMuteOnWiredHeadsetToggled,
                    onLiveAudioMuteOnPhoneSpeakerToggled = onLiveAudioMuteOnPhoneSpeakerToggled,
                    onLiveAudioMuteInSilentOrVibrateToggled = onLiveAudioMuteInSilentOrVibrateToggled,
                    onScalingModeSelected = onVideoScalingSelected,
                    onPlaybackSpeedSelected = onVideoSpeedSelected,
                    onDimmingChanged = onVideoDimmingChanged,
                    onDimmingCommitted = onVideoDimmingCommitted,
                    onSmoothLoopToggled = onVideoSmoothLoopToggled,
                    onPauseInBatterySaverToggled = onVideoBatterySaverToggled,
                    onDoubleTapPauseToggled = onVideoDoubleTapToggled,
                    setupStatus = setupStatus,
                    onConfigureNotifications = onConfigureNotifications,
                    onConfigureBattery = onConfigureBattery,
                    onConfigureAutoRevoke = onConfigureAutoRevoke,
                    onOpenLockScreenSettings = onOpenLockScreenSettings,
                    onToggleLockCarouselDone = onToggleLockCarouselDone,
                    onReopenSetup = onReopenSetup,
                    onStatusShown = onLiveStatusShown
                )
            }

            composable(DuskWallRoute.DISCOVER.route) {
                UnsplashScreen(
                    uiState = unsplashState,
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
        }
    }
}

package com.duskwall.app.ui.live

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.duskwall.app.data.preferences.DuskWallPreferencesRepository
import com.duskwall.app.domain.model.AppSetupStatus
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.VideoPlaybackSpeed
import com.duskwall.app.domain.model.VideoScalingMode
import com.duskwall.app.domain.model.WallpaperTarget
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveScreen(
    uiState: LiveUiState,
    isLiveTabActive: Boolean = true,
    onPickGalleryVideo: (ThemeMode) -> Unit,
    onSelectVideoFile: (ThemeMode) -> Unit,
    onPickVideoFolder: (ThemeMode) -> Unit,
    onShuffleVideoSlot: (ThemeMode) -> Unit,
    onClearVideoSlot: (ThemeMode) -> Unit,
    onOpenTrimCropEditor: (ThemeMode?) -> Unit,
    onSaveTrimAndCrop: (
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
    onOpenPreview: (ThemeMode?) -> Unit,
    onDismissPreview: () -> Unit,
    onPreviewModeSelected: (ThemeMode) -> Unit,
    onOpenAudioSettings: () -> Unit,
    onDismissAudioSettings: () -> Unit,
    onLiveAudioEnabledToggled: (Boolean) -> Unit,
    onLiveAudioVolumeChanged: (Float) -> Unit,
    onLiveAudioVolumeCommitted: () -> Unit,
    onLiveAudioMuteWhenMediaPlayingToggled: (Boolean) -> Unit,
    onLiveAudioMuteOnBluetoothToggled: (Boolean) -> Unit,
    onLiveAudioMuteOnWiredHeadsetToggled: (Boolean) -> Unit,
    onLiveAudioMuteOnPhoneSpeakerToggled: (Boolean) -> Unit,
    onLiveAudioMuteInSilentOrVibrateToggled: (Boolean) -> Unit,
    onScalingModeSelected: (VideoScalingMode) -> Unit,
    onPlaybackSpeedSelected: (VideoPlaybackSpeed) -> Unit,
    onDimmingChanged: (Float) -> Unit,
    onDimmingCommitted: () -> Unit,
    onSmoothLoopToggled: (Boolean) -> Unit,
    onPauseInBatterySaverToggled: (Boolean) -> Unit,
    onDoubleTapPauseToggled: (Boolean) -> Unit,
    setupStatus: AppSetupStatus,
    onConfigureNotifications: () -> Unit,
    onConfigureBattery: () -> Unit,
    onConfigureAutoRevoke: () -> Unit,
    onOpenLockScreenSettings: () -> Unit,
    onToggleLockCarouselDone: (Boolean) -> Unit,
    onReopenSetup: () -> Unit,
    onStatusShown: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onStatusShown()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
        ),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Live",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        val themeBadge = if (uiState.activeSystemTheme == ThemeMode.DARK) {
                            "System: Dark Mode"
                        } else {
                            "System: Light Mode"
                        }
                        val audioBadge = if (uiState.preferences.isLiveAudioEnabled) {
                            "Audio Enabled"
                        } else {
                            "Muted Engine"
                        }
                        Text(
                            text = "$themeBadge • $audioBadge",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenAudioSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Live Wallpaper Settings"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val isOverlayOpen = uiState.isPreviewDialogVisible ||
                uiState.editingTrimCropMode != null ||
                uiState.isAudioSettingsVisible
            val isCardPlaybackActive = isLiveTabActive && !isOverlayOpen

            // Dual Light & Dark Video Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                VideoSlotCard(
                    mode = ThemeMode.LIGHT,
                    slot = uiState.preferences.liveLightSlot,
                    isActiveTheme = uiState.activeSystemTheme == ThemeMode.LIGHT,
                    dimmingOverlayAlpha = 0f,
                    thumbnailRevision = uiState.thumbnailRevision,
                    isPlaybackActive = isCardPlaybackActive,
                    onPickGalleryVideo = { onPickGalleryVideo(ThemeMode.LIGHT) },
                    onSelectVideoFile = { onSelectVideoFile(ThemeMode.LIGHT) },
                    onPickVideoFolder = { onPickVideoFolder(ThemeMode.LIGHT) },
                    onShuffleFolder = { onShuffleVideoSlot(ThemeMode.LIGHT) },
                    onEditTrimCrop = { onOpenTrimCropEditor(ThemeMode.LIGHT) },
                    onClearSlot = { onClearVideoSlot(ThemeMode.LIGHT) },
                    modifier = Modifier.weight(1f)
                )

                VideoSlotCard(
                    mode = ThemeMode.DARK,
                    slot = uiState.preferences.liveDarkSlot,
                    isActiveTheme = uiState.activeSystemTheme == ThemeMode.DARK,
                    dimmingOverlayAlpha = uiState.liveDimmingSlider,
                    thumbnailRevision = uiState.thumbnailRevision,
                    isPlaybackActive = isCardPlaybackActive,
                    onPickGalleryVideo = { onPickGalleryVideo(ThemeMode.DARK) },
                    onSelectVideoFile = { onSelectVideoFile(ThemeMode.DARK) },
                    onPickVideoFolder = { onPickVideoFolder(ThemeMode.DARK) },
                    onShuffleFolder = { onShuffleVideoSlot(ThemeMode.DARK) },
                    onEditTrimCrop = { onOpenTrimCropEditor(ThemeMode.DARK) },
                    onClearSlot = { onClearVideoSlot(ThemeMode.DARK) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Top Action Row: Edit Light | Edit Dark | Preview
            val lightConfigured = !uiState.preferences.liveLightSlot.videoUri.isNullOrBlank()
            val darkConfigured = !uiState.preferences.liveDarkSlot.videoUri.isNullOrBlank()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = { onOpenTrimCropEditor(ThemeMode.LIGHT) },
                    enabled = lightConfigured,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    if (uiState.preferences.liveLightSlot.hasCustomTransform) {
                        Box(
                            modifier = Modifier
                                .padding(end = 5.dp)
                                .size(6.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                        )
                    }
                    Text(
                        text = "Edit Light",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FilledTonalButton(
                    onClick = { onOpenTrimCropEditor(ThemeMode.DARK) },
                    enabled = darkConfigured,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    if (uiState.preferences.liveDarkSlot.hasCustomTransform) {
                        Box(
                            modifier = Modifier
                                .padding(end = 5.dp)
                                .size(6.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                        )
                    }
                    Text(
                        text = "Edit Dark",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FilledTonalButton(
                    onClick = { onOpenPreview(null) },
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Preview,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 5.dp)
                            .size(17.dp)
                    )
                    Text(
                        text = "Preview",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Target selector: Home / Lock / Both (mirrors Static tab layout)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Apply Wallpaper To",
                        style = MaterialTheme.typography.titleMedium
                    )

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        WallpaperTarget.entries.forEachIndexed { index, target ->
                            SegmentedButton(
                                selected = uiState.preferences.liveWallpaperTarget == target,
                                onClick = { onLiveTargetSelected(target) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = WallpaperTarget.entries.size
                                )
                            ) {
                                Text(text = target.label)
                            }
                        }
                    }
                }
            }

            // Primary full-width Apply Now button (triggers ACTION_CHANGE_LIVE_WALLPAPER)
            Button(
                onClick = onApplyLiveWallpaper,
                enabled = !uiState.isProcessing,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sync,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text("Apply Now")
            }

            // Scaling Mode Card: Fill vs Fit
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AspectRatio,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Scaling Mode",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        VideoScalingMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = uiState.preferences.videoScalingMode == mode,
                                onClick = { onScalingModeSelected(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = VideoScalingMode.entries.size
                                )
                            ) {
                                Text(mode.label)
                            }
                        }
                    }
                }
            }

            // Playback Speed Card: 0.5x | 0.75x | 1.0x | 1.25x
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Playback Speed",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        VideoPlaybackSpeed.entries.forEachIndexed { index, speed ->
                            SegmentedButton(
                                selected = uiState.preferences.videoPlaybackSpeed == speed,
                                onClick = { onPlaybackSpeedSelected(speed) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = VideoPlaybackSpeed.entries.size
                                )
                            ) {
                                Text(speed.label)
                            }
                        }
                    }
                }
            }

            // Dark Mode Video Dimming Slider (0% - 60%)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Brightness4,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Dark Mode Video Dimming",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "${(uiState.liveDimmingSlider * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Slider(
                        value = uiState.liveDimmingSlider,
                        onValueChange = onDimmingChanged,
                        onValueChangeFinished = onDimmingCommitted,
                        valueRange = 0f..DuskWallPreferencesRepository.MAX_DARK_DIMMING
                    )

                    Text(
                        text = "Applies a GPU dark scrim over Dark Mode video playback without re-encoding.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Loop Transition Mode: Standard Loop vs Smooth Crossfade Loop
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Loop,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Loop Transition",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = !uiState.preferences.videoSmoothLoopCrossfade,
                            onClick = { onSmoothLoopToggled(false) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                        ) {
                            Text("Standard Loop")
                        }
                        SegmentedButton(
                            selected = uiState.preferences.videoSmoothLoopCrossfade,
                            onClick = { onSmoothLoopToggled(true) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                        ) {
                            Text("Smooth Crossfade")
                        }
                    }
                }
            }

            // Smart Battery & Gesture Toggles
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BatterySaver,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Pause in Battery Saver",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Freezes on the current frame when Battery Saver turns on.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = uiState.preferences.videoPauseInBatterySaver,
                            onCheckedChange = onPauseInBatterySaverToggled
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TouchApp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Double-Tap Home to Pause",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Double-tap empty home screen space to pause or resume playback.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = uiState.preferences.videoDoubleTapPause,
                            onCheckedChange = onDoubleTapPauseToggled
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (uiState.isPreviewDialogVisible) {
        LiveVideoPreviewDialog(
            preferences = uiState.preferences,
            previewMode = uiState.previewMode,
            dimmingPercent = uiState.liveDimmingSlider,
            onSelectPreviewMode = onPreviewModeSelected,
            onDismiss = onDismissPreview
        )
    }

    val editingMode = uiState.editingTrimCropMode
    if (editingMode != null) {
        val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LiveVideoTrimCropDialog(
            mode = editingMode,
            slot = uiState.preferences.videoSlotFor(editingMode),
            scalingMode = uiState.preferences.videoScalingMode,
            dimmingPercent = uiState.liveDimmingSlider,
            bottomInsetPadding = navBottomPadding,
            onSave = { startMs, endMs, scale, offsetX, offsetY, rotDeg, mirrored ->
                onSaveTrimAndCrop(editingMode, startMs, endMs, scale, offsetX, offsetY, rotDeg, mirrored)
            },
            onDismiss = { onOpenTrimCropEditor(null) }
        )
    }

    if (uiState.isAudioSettingsVisible) {
        LiveAudioSettingsSheet(
            setupStatus = setupStatus,
            onConfigureNotifications = onConfigureNotifications,
            onConfigureBattery = onConfigureBattery,
            onConfigureAutoRevoke = onConfigureAutoRevoke,
            onOpenLockScreenSettings = onOpenLockScreenSettings,
            onToggleLockCarouselDone = onToggleLockCarouselDone,
            onReopenSetup = {
                onDismissAudioSettings()
                onReopenSetup()
            },
            preferences = uiState.preferences,
            volumeSlider = uiState.liveAudioVolumeSlider,
            onToggleAudioEnabled = onLiveAudioEnabledToggled,
            onVolumeChanged = onLiveAudioVolumeChanged,
            onVolumeCommitted = onLiveAudioVolumeCommitted,
            onToggleMuteWhenMediaPlaying = onLiveAudioMuteWhenMediaPlayingToggled,
            onToggleMuteOnBluetooth = onLiveAudioMuteOnBluetoothToggled,
            onToggleMuteOnWiredHeadset = onLiveAudioMuteOnWiredHeadsetToggled,
            onToggleMuteOnPhoneSpeaker = onLiveAudioMuteOnPhoneSpeakerToggled,
            onToggleMuteInSilentOrVibrate = onLiveAudioMuteInSilentOrVibrateToggled,
            onDismiss = onDismissAudioSettings
        )
    }
}

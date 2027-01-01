package com.duskwall.app.ui.settings

import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.duskwall.app.BuildConfig
import com.duskwall.app.data.remote.AppUpdateRepository
import com.duskwall.app.domain.model.AppSetupStatus
import com.duskwall.app.domain.model.ReleaseChangelogEntry
import com.duskwall.app.domain.model.SourceUpdateStatus
import com.duskwall.app.domain.model.UpdateCheckSummary
import com.duskwall.app.domain.model.UpdateSource
import com.duskwall.app.ui.components.AppSetupReliabilitySection
import com.duskwall.app.util.AppUpdateActionHelper
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    setupStatus: AppSetupStatus,
    onConfigureNotifications: () -> Unit,
    onConfigureBattery: () -> Unit,
    onConfigureAutoRevoke: () -> Unit,
    onOpenLockScreenSettings: () -> Unit,
    onToggleLockCarouselDone: (Boolean) -> Unit,
    onReopenSetup: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onOpenDisplaySettings: () -> Unit,
    onEnableInstantEngine: () -> Unit,
    onToggleLiveAudioEnabled: (Boolean) -> Unit,
    onLiveAudioVolumeChanged: (Float) -> Unit,
    onLiveAudioVolumeCommitted: () -> Unit,
    onToggleMuteWhenMediaPlaying: (Boolean) -> Unit,
    onToggleMuteInSilentOrVibrate: (Boolean) -> Unit,
    onToggleMuteOnBluetooth: (Boolean) -> Unit,
    onToggleMuteOnWiredHeadset: (Boolean) -> Unit,
    onToggleMuteOnPhoneSpeaker: (Boolean) -> Unit,
    onLoadCustomKey: suspend () -> String,
    onSaveCustomKey: (String) -> Unit,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onToggleAutoUpdate: (Boolean) -> Unit,
    onToggleUpdateSource: (UpdateSource, Boolean) -> Unit,
    onCheckUpdatesNow: () -> Unit,
    onDismissChangelogSheet: () -> Unit,
    onOpenChangelogSheet: () -> Unit,
    onTriggerUpdateInstall: (UpdateSource, String, String?) -> Unit,
    onStatusShown: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState()
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val installOrigin by produceState(
        initialValue = AppUpdateActionHelper.InstallOriginInfo(
            installerPackage = null,
            displayLabel = "Local build",
            isSideloadedOrigin = false
        ),
        key1 = context
    ) {
        value = withContext(Dispatchers.IO) {
            AppUpdateActionHelper.inspectInstallOrigin(context)
        }
    }

    var keyDraft by rememberSaveable { mutableStateOf("") }
    var keyLoaded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.preferences.hasCustomUnsplashKey) {
        if (!keyLoaded) {
            keyDraft = onLoadCustomKey()
            keyLoaded = true
        }
    }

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
                            text = "Settings",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "DuskWall • v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            // 1. Collapsible App Setup Checklist
            item(key = "setup_card", contentType = "setup_card") {
                AppSetupReliabilitySection(
                    status = setupStatus,
                    onConfigureNotifications = onConfigureNotifications,
                    onConfigureBattery = onConfigureBattery,
                    onConfigureAutoRevoke = onConfigureAutoRevoke,
                    onOpenLockScreenSettings = onOpenLockScreenSettings,
                    onToggleLockCarouselDone = onToggleLockCarouselDone,
                    onReopenSetup = onReopenSetup
                )
            }

            // 2. Wallpaper Engine & Display
            item(key = "engine_label", contentType = "section_label") {
                SettingsSectionLabel(text = "WALLPAPER ENGINE")
            }
            item(key = "engine_card", contentType = "engine_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Sync,
                            title = "Auto-sync on theme change",
                            subtitle = "Update wallpaper automatically on theme switch",
                            checked = uiState.preferences.autoSyncEnabled,
                            onCheckedChange = onToggleAutoSync
                        )

                        HorizontalDivider()

                        OutlinedButton(
                            onClick = onOpenDisplaySettings,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SettingsBrightness,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(18.dp)
                                    .padding(end = 8.dp)
                            )
                            Text("Display & Dark Theme", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        FilledTonalButton(
                            onClick = onEnableInstantEngine,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(18.dp)
                                    .padding(end = 8.dp)
                            )
                            Text("Live Wallpaper Picker", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // 3. Live Wallpaper Audio
            item(key = "audio_label", contentType = "section_label") {
                SettingsSectionLabel(text = "LIVE AUDIO")
            }
            item(key = "audio_card", contentType = "audio_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(animationSpec = tween(160))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SettingsSwitchRow(
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            title = "Wallpaper Audio",
                            subtitle = if (uiState.preferences.isLiveAudioEnabled) {
                                "Plays video sound with mute rules below"
                            } else {
                                "Muted by default"
                            },
                            checked = uiState.preferences.isLiveAudioEnabled,
                            onCheckedChange = onToggleLiveAudioEnabled
                        )

                        AnimatedVisibility(
                            visible = uiState.preferences.isLiveAudioEnabled,
                            enter = fadeIn(tween(150)) + expandVertically(tween(160)),
                            exit = fadeOut(tween(120)) + shrinkVertically(tween(140))
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                HorizontalDivider()

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Volume Level",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = "${(uiState.liveAudioVolumeSlider * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Slider(
                                        value = uiState.liveAudioVolumeSlider,
                                        onValueChange = onLiveAudioVolumeChanged,
                                        onValueChangeFinished = onLiveAudioVolumeCommitted,
                                        valueRange = 0f..1f
                                    )
                                }

                                HorizontalDivider()

                                SettingsSwitchRow(
                                    icon = Icons.Rounded.MusicOff,
                                    title = "Mute during media playback",
                                    subtitle = "Pause wallpaper sound when music or video plays",
                                    checked = uiState.preferences.liveAudioMuteWhenMediaPlaying,
                                    onCheckedChange = onToggleMuteWhenMediaPlaying
                                )

                                HorizontalDivider()

                                SettingsSwitchRow(
                                    icon = Icons.Rounded.DoNotDisturbOn,
                                    title = "Mute in Silent / Vibrate",
                                    subtitle = "Follow phone ringer silent mode",
                                    checked = uiState.preferences.liveAudioMuteInSilentOrVibrate,
                                    onCheckedChange = onToggleMuteInSilentOrVibrate
                                )

                                HorizontalDivider()

                                SettingsSwitchRow(
                                    icon = Icons.Rounded.BluetoothAudio,
                                    title = "Mute on Bluetooth",
                                    subtitle = "Silent on Bluetooth audio devices",
                                    checked = uiState.preferences.liveAudioMuteOnBluetooth,
                                    onCheckedChange = onToggleMuteOnBluetooth
                                )

                                HorizontalDivider()

                                SettingsSwitchRow(
                                    icon = Icons.Rounded.Headphones,
                                    title = "Mute on Wired Headset",
                                    subtitle = "Silent when wired headphones are connected",
                                    checked = uiState.preferences.liveAudioMuteOnWiredHeadset,
                                    onCheckedChange = onToggleMuteOnWiredHeadset
                                )

                                HorizontalDivider()

                                SettingsSwitchRow(
                                    icon = Icons.Rounded.PhoneAndroid,
                                    title = "Mute on Phone Speaker",
                                    subtitle = "Only play audio on headphones or Bluetooth",
                                    checked = uiState.preferences.liveAudioMuteOnPhoneSpeaker,
                                    onCheckedChange = onToggleMuteOnPhoneSpeaker
                                )
                            }
                        }
                    }
                }
            }

            // 4. Optional Discover / Unsplash Key
            item(key = "discover_label", contentType = "section_label") {
                SettingsSectionLabel(text = "DISCOVER (OPTIONAL)")
            }
            item(key = "discover_card", contentType = "discover_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Unsplash Access Key",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (uiState.isUnsplashAvailable) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                }
                            ) {
                                Text(
                                    text = if (uiState.isUnsplashAvailable) "Active" else "Offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (uiState.isUnsplashAvailable) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Text(
                            text = "Stored locally on device to enable the Discover tab.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = keyDraft,
                            onValueChange = { keyDraft = it },
                            label = { Text("Access Key") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (uiState.preferences.hasCustomUnsplashKey || keyDraft.isNotBlank()) {
                                TextButton(
                                    onClick = {
                                        keyDraft = ""
                                        onSaveCustomKey("")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Clear")
                                }
                            }
                            Button(
                                onClick = { onSaveCustomKey(keyDraft) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Save Key")
                            }
                        }
                    }
                }
            }

            // 5. About (& Updates on GitHub flavor only)
            item(key = "updates_label", contentType = "section_label") {
                SettingsSectionLabel(
                    text = if (BuildConfig.ALLOW_GITHUB_SELF_UPDATE) "ABOUT & UPDATES" else "ABOUT"
                )
            }
            item(key = "updates_card", contentType = "updates_card") {
                AboutAndUpdatesCard(
                    uiState = uiState,
                    installOrigin = installOrigin,
                    onToggleAutoCheck = onToggleAutoCheckUpdates,
                    onToggleAutoUpdate = onToggleAutoUpdate,
                    onToggleUpdateSource = onToggleUpdateSource,
                    onCheckUpdatesNow = onCheckUpdatesNow,
                    onOpenChangelogSheet = onOpenChangelogSheet,
                    onTriggerUpdateInstall = onTriggerUpdateInstall,
                    onOpenUrl = { url -> AppUpdateActionHelper.openExternalUrl(context, url) }
                )
            }

            item(key = "copyright", contentType = "copyright") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Copyright © 2026 Pritam Ramesh Lone • All Rights Reserved",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    val summary = uiState.updateSummary
    if (BuildConfig.ALLOW_GITHUB_SELF_UPDATE && uiState.isChangelogSheetVisible && summary != null) {
        ChangelogsComparisonSheet(
            summary = summary,
            onTriggerUpdateInstall = onTriggerUpdateInstall,
            onDismiss = onDismissChangelogSheet
        )
    }
}

@Composable
private fun AboutAndUpdatesCard(
    uiState: SettingsUiState,
    installOrigin: AppUpdateActionHelper.InstallOriginInfo,
    onToggleAutoCheck: (Boolean) -> Unit,
    onToggleAutoUpdate: (Boolean) -> Unit,
    onToggleUpdateSource: (UpdateSource, Boolean) -> Unit,
    onCheckUpdatesNow: () -> Unit,
    onOpenChangelogSheet: () -> Unit,
    onTriggerUpdateInstall: (UpdateSource, String, String?) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Version + Release Date + Source
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "DuskWall v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${BuildConfig.APP_RELEASE_DATE} • ${installOrigin.displayLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Text(
                        text = "${BuildConfig.BUILD_TYPE.uppercase()} #${BuildConfig.VERSION_CODE}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            if (BuildConfig.ALLOW_GITHUB_SELF_UPDATE) {
                if (installOrigin.isSideloadedOrigin) {
                    Text(
                        text = "Sideloaded build: reinstall once from PhonePe Appstore for store-managed updates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider()

                SettingsSwitchRow(
                    icon = Icons.Rounded.Refresh,
                    title = "Auto-check updates",
                    subtitle = "Check GitHub Releases automatically on launch",
                    checked = uiState.preferences.autoCheckUpdatesEnabled,
                    onCheckedChange = onToggleAutoCheck
                )

                HorizontalDivider()

                SettingsSwitchRow(
                    icon = Icons.Rounded.SystemUpdate,
                    title = "Auto-update",
                    subtitle = "Download GitHub APK when available",
                    checked = uiState.preferences.autoUpdateEnabled,
                    onCheckedChange = onToggleAutoUpdate
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onCheckUpdatesNow,
                        enabled = !uiState.isCheckingUpdates,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (uiState.isCheckingUpdates) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .size(16.dp)
                                    .padding(end = 6.dp),
                                strokeWidth = 2.dp
                            )
                            Text("Checking...")
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(18.dp)
                                    .padding(end = 6.dp)
                            )
                            Text("Check for Updates")
                        }
                    }

                    if (uiState.updateSummary != null) {
                        FilledTonalButton(
                            onClick = onOpenChangelogSheet,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(16.dp)
                                    .padding(end = 4.dp)
                            )
                            Text("Changelogs")
                        }
                    }
                }

                val summary = uiState.updateSummary
                if (summary?.githubStatus != null) {
                    UpdateSourceSummaryRow(
                        status = summary.githubStatus,
                        onActionClick = {
                            val url = summary.githubStatus.apkDownloadUrl ?: summary.githubStatus.actionUrl
                            if (!url.isNullOrBlank()) {
                                onTriggerUpdateInstall(
                                    UpdateSource.GITHUB,
                                    url,
                                    summary.githubStatus.assetName
                                )
                            }
                        }
                    )
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                TextButton(
                    onClick = { onOpenUrl(AppUpdateRepository.WEBSITE_URL) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Website", style = MaterialTheme.typography.labelMedium)
                }
                if (BuildConfig.ALLOW_GITHUB_SELF_UPDATE) {
                    TextButton(
                        onClick = { onOpenUrl(AppUpdateRepository.PHONEPE_APPSTORE_WEB_URL) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("PhonePe Appstore", style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    TextButton(
                        onClick = { onOpenUrl(AppUpdateRepository.GITHUB_RELEASES_WEB_URL) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("GitHub", style = MaterialTheme.typography.labelMedium)
                    }
                }
                TextButton(
                    onClick = { onOpenUrl(AppUpdateRepository.PRIVACY_POLICY_URL) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Privacy Policy", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun UpdateSourceSummaryRow(
    status: SourceUpdateStatus,
    onActionClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = status.source.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                val detailText = when {
                    status.errorMessage != null -> status.errorMessage
                    status.latestVersion != null && status.hasUpdate ->
                        "v${status.latestVersion} available (${status.releaseDate ?: "recent"})"
                    status.latestVersion != null ->
                        "Up to date • v${status.latestVersion}"
                    else -> "No release found"
                }
                Text(
                    text = detailText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (status.hasUpdate) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (status.errorMessage == null && !status.actionUrl.isNullOrBlank()) {
                FilledTonalButton(
                    onClick = onActionClick,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) {
                    Text(
                        text = when {
                            status.hasUpdate && status.source == UpdateSource.GITHUB -> "Download"
                            status.hasUpdate && status.source == UpdateSource.PHONEPE_APPSTORE -> "Update"
                            status.source == UpdateSource.GITHUB -> "Releases"
                            else -> "Open"
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun ChangelogsComparisonSheet(
    summary: UpdateCheckSummary,
    onTriggerUpdateInstall: (UpdateSource, String, String?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(
                        WindowInsets.statusBars
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Version Changelogs",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Installed: v${summary.installedVersion} (${BuildConfig.APP_RELEASE_DATE})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close")
                    }
                }

                HorizontalDivider()

                val githubChangelogs = remember(summary.changelogs) {
                    summary.changelogs.filter { it.source == UpdateSource.GITHUB }
                }

                if (githubChangelogs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No GitHub changelogs could be loaded right now. Check your network connection and try again.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = githubChangelogs,
                            key = { "${it.source.name}_${it.versionName}_${it.title}" },
                            contentType = { it.source.name }
                        ) { entry ->
                            ChangelogEntryCard(
                                entry = entry,
                                onAction = {
                                    val url = entry.apkDownloadUrl ?: entry.actionUrl
                                    onTriggerUpdateInstall(UpdateSource.GITHUB, url, entry.assetName)
                                },
                                sizeFormatted = entry.assetSizeBytes?.let {
                                    Formatter.formatShortFileSize(context, it)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangelogEntryCard(
    entry: ReleaseChangelogEntry,
    sizeFormatted: String?,
    onAction: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${entry.source.label} • v${entry.versionName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = buildString {
                            append(entry.releaseDate)
                            if (!sizeFormatted.isNullOrBlank()) {
                                append(" • $sizeFormatted")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val badgeText = when {
                    entry.isNewerThanInstalled -> "Update Available"
                    entry.isInstalledVersion -> "Installed"
                    else -> "Older"
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when {
                        entry.isNewerThanInstalled -> MaterialTheme.colorScheme.primaryContainer
                        entry.isInstalledVersion -> MaterialTheme.colorScheme.secondaryContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            entry.isNewerThanInstalled -> MaterialTheme.colorScheme.onPrimaryContainer
                            entry.isInstalledVersion -> MaterialTheme.colorScheme.onSecondaryContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = entry.changelog,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                FilledTonalButton(
                    onClick = onAction,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = if (entry.source == UpdateSource.GITHUB && entry.apkDownloadUrl != null) {
                            Icons.Rounded.CloudDownload
                        } else if (entry.source == UpdateSource.PHONEPE_APPSTORE) {
                            Icons.Rounded.Storefront
                        } else {
                            Icons.AutoMirrored.Rounded.OpenInNew
                        },
                        contentDescription = null,
                        modifier = Modifier
                            .size(16.dp)
                            .padding(end = 6.dp)
                    )
                    Text(
                        text = when {
                            entry.source == UpdateSource.GITHUB && entry.apkDownloadUrl != null ->
                                "Download APK"
                            entry.source == UpdateSource.GITHUB -> "Open Release"
                            else -> "Open Store"
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

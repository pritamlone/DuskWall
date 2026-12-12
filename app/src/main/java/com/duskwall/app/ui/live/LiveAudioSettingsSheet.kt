package com.duskwall.app.ui.live

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.duskwall.app.domain.model.AppSetupStatus
import com.duskwall.app.domain.model.DuskWallPreferences
import com.duskwall.app.ui.components.AppSetupReliabilitySection
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveAudioSettingsSheet(
    setupStatus: AppSetupStatus,
    onConfigureNotifications: () -> Unit,
    onConfigureBattery: () -> Unit,
    onConfigureAutoRevoke: () -> Unit,
    onOpenLockScreenSettings: () -> Unit,
    onToggleLockCarouselDone: (Boolean) -> Unit,
    onReopenSetup: () -> Unit,
    preferences: DuskWallPreferences,
    volumeSlider: Float,
    onToggleAudioEnabled: (Boolean) -> Unit,
    onVolumeChanged: (Float) -> Unit,
    onVolumeCommitted: () -> Unit,
    onToggleMuteWhenMediaPlaying: (Boolean) -> Unit,
    onToggleMuteOnBluetooth: (Boolean) -> Unit,
    onToggleMuteOnWiredHeadset: (Boolean) -> Unit,
    onToggleMuteOnPhoneSpeaker: (Boolean) -> Unit,
    onToggleMuteInSilentOrVibrate: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Live Wallpaper Settings",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            AppSetupReliabilitySection(
                status = setupStatus,
                onConfigureNotifications = onConfigureNotifications,
                onConfigureBattery = onConfigureBattery,
                onConfigureAutoRevoke = onConfigureAutoRevoke,
                onOpenLockScreenSettings = onOpenLockScreenSettings,
                onToggleLockCarouselDone = onToggleLockCarouselDone,
                onReopenSetup = onReopenSetup
            )

            Text(
                text = "AUDIO",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )

            // Master Wallpaper Audio Toggle (OFF by default)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                AudioSwitchRow(
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    title = "Wallpaper Audio",
                    subtitle = if (preferences.isLiveAudioEnabled) {
                        "Plays video audio respecting the smart routing filters below."
                    } else {
                        "Muted by default so live wallpapers stay silent."
                    },
                    checked = preferences.isLiveAudioEnabled,
                    onCheckedChange = onToggleAudioEnabled,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                )
            }

            AnimatedVisibility(
                visible = preferences.isLiveAudioEnabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Volume Level Slider (0% - 100%)
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Volume Level",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${(volumeSlider * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = volumeSlider,
                                onValueChange = onVolumeChanged,
                                onValueChangeFinished = onVolumeCommitted,
                                valueRange = 0f..1f
                            )
                            Text(
                                text = "Scales live wallpaper volume independently of system media volume.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Media Ducking & Silent Mode
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AudioSwitchRow(
                                icon = Icons.Rounded.MusicOff,
                                title = "Mute When Media Is Playing",
                                subtitle = "Automatically mutes whenever Spotify, YouTube, calls, or other apps play audio.",
                                checked = preferences.liveAudioMuteWhenMediaPlaying,
                                onCheckedChange = onToggleMuteWhenMediaPlaying
                            )

                            HorizontalDivider()

                            AudioSwitchRow(
                                icon = Icons.Rounded.DoNotDisturbOn,
                                title = "Mute in Silent / Vibrate Mode",
                                subtitle = "Mutes wallpaper audio whenever the ringer is Silent or Vibrate.",
                                checked = preferences.liveAudioMuteInSilentOrVibrate,
                                onCheckedChange = onToggleMuteInSilentOrVibrate
                            )
                        }
                    }

                    // Output Routing Filter
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Mute on Audio Output",
                                style = MaterialTheme.typography.titleMedium
                            )

                            AudioSwitchRow(
                                icon = Icons.Rounded.BluetoothAudio,
                                title = "Bluetooth",
                                subtitle = "Mute when connected to Bluetooth headphones or speakers.",
                                checked = preferences.liveAudioMuteOnBluetooth,
                                onCheckedChange = onToggleMuteOnBluetooth
                            )

                            HorizontalDivider()

                            AudioSwitchRow(
                                icon = Icons.Rounded.Headphones,
                                title = "Wired Headset",
                                subtitle = "Mute when wired 3.5mm or USB-C headphones are plugged in.",
                                checked = preferences.liveAudioMuteOnWiredHeadset,
                                onCheckedChange = onToggleMuteOnWiredHeadset
                            )

                            HorizontalDivider()

                            AudioSwitchRow(
                                icon = Icons.Rounded.PhoneAndroid,
                                title = "Phone Speaker Only",
                                subtitle = "Mute on built-in speaker (audio plays only on headphones/Bluetooth).",
                                checked = preferences.liveAudioMuteOnPhoneSpeaker,
                                onCheckedChange = onToggleMuteOnPhoneSpeaker
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Done")
                }
            }
        }
    }
}

@Composable
private fun AudioSwitchRow(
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
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

package com.duskwall.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.duskwall.app.domain.model.AppSetupStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    setupStatus: AppSetupStatus,
    onConfigureNotifications: () -> Unit,
    onConfigureBattery: () -> Unit,
    onConfigureAutoRevoke: () -> Unit,
    onOpenLockScreenSettings: () -> Unit,
    onToggleLockCarouselDone: (Boolean) -> Unit,
    onReopenSetup: () -> Unit,
    autoSyncEnabled: Boolean,
    hasCustomUnsplashKey: Boolean,
    onLoadCustomKey: suspend () -> String,
    onToggleAutoSync: (Boolean) -> Unit,
    onSaveCustomKey: (String) -> Unit,
    onOpenDisplaySettings: () -> Unit,
    onEnableInstantEngine: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var keyDraft by remember { mutableStateOf("") }
    var keyLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(hasCustomUnsplashKey) {
        if (!keyLoaded) {
            keyDraft = onLoadCustomKey()
            keyLoaded = true
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "DuskWall Settings",
                style = MaterialTheme.typography.titleLarge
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Auto-sync on theme change",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Automatically updates your wallpaper when Android switches between Light and Dark theme.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoSyncEnabled,
                    onCheckedChange = onToggleAutoSync
                )
            }

            OutlinedButton(
                onClick = onOpenDisplaySettings,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SettingsBrightness,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text("Open Android Display & Dark Theme")
            }

            FilledTonalButton(
                onClick = onEnableInstantEngine,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text("Instant Engine Mode (Zero-Latency Live Wallpaper)")
            }

            HorizontalDivider()

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Personal Unsplash Access Key (Optional)",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Text(
                text = "Encrypted locally with Android Keystore AES-256-GCM. Only needed if you want to use your own Unsplash developer Access Key.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = keyDraft,
                onValueChange = { keyDraft = it },
                label = { Text("Unsplash Access Key") },
                placeholder = { Text("Paste personal Access Key") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (hasCustomUnsplashKey || keyDraft.isNotBlank()) {
                    TextButton(
                        onClick = {
                            keyDraft = ""
                            onSaveCustomKey("")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Clear Key")
                    }
                }
                Button(
                    onClick = { onSaveCustomKey(keyDraft) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Save Key")
                }
            }

            HorizontalDivider()

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Privacy-first: Zero storage permissions. Only your selected photos & folders are accessed.",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

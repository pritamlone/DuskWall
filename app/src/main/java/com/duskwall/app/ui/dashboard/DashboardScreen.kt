package com.duskwall.app.ui.dashboard

import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import com.duskwall.app.domain.model.StaticImageEdit
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.WallpaperTarget
import com.duskwall.app.ui.components.WallpaperSlotCard
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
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
    onOpenStaticEditor: (ThemeMode?) -> Unit,
    onOpenPreview: (ThemeMode?) -> Unit,
    onStatusShown: () -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState()
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onStatusShown()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.statusBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Static",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (uiState.activeSystemTheme == ThemeMode.DARK) {
                                "DuskWall • System: Dark Mode"
                            } else {
                                "DuskWall • System: Light Mode"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Side-by-side Light & Dark squircle wallpaper cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                WallpaperSlotCard(
                    mode = ThemeMode.LIGHT,
                    slot = uiState.preferences.lightSlot,
                    isActiveTheme = uiState.activeSystemTheme == ThemeMode.LIGHT,
                    dimmingOverlayAlpha = 0f,
                    onPickImage = { onPickImage(ThemeMode.LIGHT) },
                    onSelectImageFile = { onSelectImageFile(ThemeMode.LIGHT) },
                    onPickFolder = { onPickFolder(ThemeMode.LIGHT) },
                    onShuffleFolder = { onShuffleSlot(ThemeMode.LIGHT) },
                    onClearSlot = { onClearSlot(ThemeMode.LIGHT) },
                    modifier = Modifier.weight(1f)
                )

                WallpaperSlotCard(
                    mode = ThemeMode.DARK,
                    slot = uiState.preferences.darkSlot,
                    isActiveTheme = uiState.activeSystemTheme == ThemeMode.DARK,
                    dimmingOverlayAlpha = uiState.liveDimmingSlider,
                    onPickImage = { onPickImage(ThemeMode.DARK) },
                    onSelectImageFile = { onSelectImageFile(ThemeMode.DARK) },
                    onPickFolder = { onPickFolder(ThemeMode.DARK) },
                    onShuffleFolder = { onShuffleSlot(ThemeMode.DARK) },
                    onClearSlot = { onClearSlot(ThemeMode.DARK) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Top Action Row: Edit Light | Edit Dark | Preview (matches Live tab layout)
            val lightConfigured = !uiState.preferences.lightSlot.imageUri.isNullOrBlank()
            val darkConfigured = !uiState.preferences.darkSlot.imageUri.isNullOrBlank()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = { onOpenStaticEditor(ThemeMode.LIGHT) },
                    enabled = lightConfigured && !uiState.isApplying,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    if (uiState.preferences.lightSlot.edit.hasCustomEdits) {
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
                    onClick = { onOpenStaticEditor(ThemeMode.DARK) },
                    enabled = darkConfigured && !uiState.isApplying,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    if (uiState.preferences.darkSlot.edit.hasCustomEdits) {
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
                        .heightIn(min = 48.dp)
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

            // Target selector: Home / Lock / Both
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
                                selected = uiState.preferences.target == target,
                                onClick = { onTargetSelected(target) },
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

            // Apply Now positioned right below Apply Wallpaper To and above Dark Mode Dimming
            Button(
                onClick = onSyncNow,
                enabled = !uiState.isApplying,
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

            // Dark Mode Dimming Slider (0% - 60%)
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
                                text = "Dark Mode Dimming",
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
                        text = "Softens bright wallpapers automatically when Dark Mode turns on.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // System Display / Dark Theme Settings below dimming card (duplicate Preview button removed)
            OutlinedButton(
                onClick = onOpenDisplaySettings,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SettingsBrightness,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text("System Dark Theme Settings")
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

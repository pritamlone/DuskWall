package com.duskwall.app.ui.components

import android.net.Uri
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.duskwall.app.domain.model.DuskWallPreferences
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.wallpaper.WallpaperCacheManager
import java.io.File
import kotlin.math.abs

@Composable
fun WallpaperPreviewDialog(
    preferences: DuskWallPreferences,
    previewMode: ThemeMode,
    dimmingPercent: Float,
    onSelectPreviewMode: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val animatedDimAlpha by animateFloatAsState(
        targetValue = if (previewMode == ThemeMode.DARK) dimmingPercent.coerceIn(0f, 0.60f) else 0f,
        animationSpec = tween(durationMillis = 250),
        label = "previewDimmingAlpha"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        SideEffect {
            val window = (dialogView.parent as? DialogWindowProvider)?.window
            if (window != null) {
                WindowCompat.setDecorFitsSystemWindows(window, false)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            Crossfade(
                targetState = previewMode,
                animationSpec = tween(durationMillis = 300),
                label = "previewThemeCrossfade"
            ) { mode ->
                val slot = preferences.slotFor(mode)
                val readyFile = File(
                    context.filesDir,
                    if (mode == ThemeMode.DARK) {
                        WallpaperCacheManager.DARK_READY_FILE
                    } else {
                        WallpaperCacheManager.LIGHT_READY_FILE
                    }
                )
                val usePreBaked = readyFile.exists() && readyFile.length() > 0L
                val cacheKey = "${mode.name}_${preferences.assetHashFor(mode) ?: readyFile.lastModified()}"

                Box(modifier = Modifier.fillMaxSize()) {
                    when {
                        usePreBaked -> {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(readyFile)
                                    .memoryCacheKey(cacheKey)
                                    .diskCacheKey(cacheKey)
                                    .allowHardware(false)
                                    .build(),
                                contentDescription = "Full-screen ${mode.name.lowercase()} preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        !slot.imageUri.isNullOrBlank() -> {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(Uri.parse(slot.imageUri))
                                    .allowHardware(false)
                                    .build(),
                                contentDescription = "Full-screen ${mode.name.lowercase()} preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        else -> {
                            Text(
                                text = "No ${mode.name.lowercase()} wallpaper selected yet.",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }
                }
            }

            val darkReadyFile = File(context.filesDir, WallpaperCacheManager.DARK_READY_FILE)
            val isDarkBaked = previewMode == ThemeMode.DARK &&
                darkReadyFile.exists() &&
                darkReadyFile.length() > 0L &&
                abs(dimmingPercent - preferences.darkDimmingPercent) < 0.01f
            if (!isDarkBaked && animatedDimAlpha > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = animatedDimAlpha))
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .align(Alignment.TopCenter)
            ) {
                Column(
                    modifier = Modifier.align(Alignment.TopCenter),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = Color.Black.copy(alpha = 0.64f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier.widthIn(min = 216.dp, max = 250.dp)
                    ) {
                        val buttonColors = SegmentedButtonDefaults.colors(
                            activeContainerColor = Color.White,
                            activeContentColor = Color.Black,
                            activeBorderColor = Color.White.copy(alpha = 0.35f),
                            inactiveContainerColor = Color.Transparent,
                            inactiveContentColor = Color.White,
                            inactiveBorderColor = Color.White.copy(alpha = 0.22f)
                        )
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier.padding(4.dp)
                        ) {
                            ThemeMode.entries.forEachIndexed { index, mode ->
                                SegmentedButton(
                                    selected = previewMode == mode,
                                    onClick = { onSelectPreviewMode(mode) },
                                    colors = buttonColors,
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = ThemeMode.entries.size
                                    ),
                                    icon = {
                                        Icon(
                                            imageVector = if (mode == ThemeMode.DARK) {
                                                Icons.Rounded.DarkMode
                                            } else {
                                                Icons.Rounded.LightMode
                                            },
                                            contentDescription = null
                                        )
                                    }
                                ) {
                                    Text(text = if (mode == ThemeMode.DARK) "Dark" else "Light")
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.54f)
                    ) {
                        Text(
                            text = if (previewMode == ThemeMode.DARK) {
                                "Dark Preview • ${(dimmingPercent * 100).toInt()}% dim"
                            } else {
                                "Light Preview"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.TopEnd),
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.62f),
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close preview"
                    )
                }
            }
        }
    }
}

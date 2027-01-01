package com.duskwall.app.ui.components

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.duskwall.app.domain.model.DuskWallPreferences
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.wallpaper.WallpaperCacheManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

private data class BakedPreviewFiles(
    val lightReadyFile: File? = null,
    val darkReadyFile: File? = null
)

@Composable
fun WallpaperPreviewDialog(
    preferences: DuskWallPreferences,
    previewMode: ThemeMode,
    dimmingPercent: Float,
    onSelectPreviewMode: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val bakedFiles by produceState(
        initialValue = BakedPreviewFiles(),
        key1 = preferences.lightAssetHash,
        key2 = preferences.darkAssetHash
    ) {
        value = withContext(Dispatchers.IO) {
            val lightFile = File(context.filesDir, WallpaperCacheManager.LIGHT_READY_FILE)
                .takeIf { it.exists() && it.length() > 0L }
            val darkFile = File(context.filesDir, WallpaperCacheManager.DARK_READY_FILE)
                .takeIf { it.exists() && it.length() > 0L }
            BakedPreviewFiles(lightReadyFile = lightFile, darkReadyFile = darkFile)
        }
    }

    val animatedDimAlpha by animateFloatAsState(
        targetValue = if (previewMode == ThemeMode.DARK) dimmingPercent.coerceIn(0f, 0.60f) else 0f,
        animationSpec = tween(durationMillis = 150),
        label = "previewDimmingAlpha"
    )

    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {}
    ) {
            Crossfade(
                targetState = previewMode,
                animationSpec = tween(durationMillis = 150),
                label = "previewThemeCrossfade"
            ) { mode ->
                val slot = preferences.slotFor(mode)
                val readyFile = if (mode == ThemeMode.DARK) {
                    bakedFiles.darkReadyFile
                } else {
                    bakedFiles.lightReadyFile
                }
                val slotCacheKey = slot.imageUri?.let { "slot_${mode.name}_$it" }
                val cacheKey = "${mode.name}_${preferences.assetHashFor(mode) ?: readyFile?.lastModified() ?: 0L}"

                Box(modifier = Modifier.fillMaxSize()) {
                    when {
                        readyFile != null -> {
                            val request = remember(readyFile, cacheKey, slotCacheKey) {
                                ImageRequest.Builder(context)
                                    .data(readyFile)
                                    .memoryCacheKey(cacheKey)
                                    .diskCacheKey(cacheKey)
                                    .apply {
                                        if (slotCacheKey != null) {
                                            placeholderMemoryCacheKey(slotCacheKey)
                                        }
                                    }
                                    .crossfade(false)
                                    .allowHardware(false)
                                    .build()
                            }
                            AsyncImage(
                                model = request,
                                contentDescription = "Full-screen ${mode.name.lowercase()} preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        !slot.imageUri.isNullOrBlank() -> {
                            val request = remember(slot.imageUri, slotCacheKey) {
                                ImageRequest.Builder(context)
                                    .data(Uri.parse(slot.imageUri))
                                    .apply {
                                        if (slotCacheKey != null) {
                                            memoryCacheKey(slotCacheKey)
                                        }
                                    }
                                    .crossfade(false)
                                    .allowHardware(false)
                                    .build()
                            }
                            AsyncImage(
                                model = request,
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

            val isDarkBaked = previewMode == ThemeMode.DARK &&
                bakedFiles.darkReadyFile != null &&
                abs(dimmingPercent - preferences.darkDimmingPercent) < 0.01f
            if (!isDarkBaked) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = animatedDimAlpha }
                        .background(Color.Black)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.statusBars
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                    )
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

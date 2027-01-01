package com.duskwall.app.ui.live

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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.duskwall.app.domain.model.DuskWallPreferences
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.VideoScalingMode
import com.duskwall.app.domain.model.VideoSlotConfig
import kotlinx.coroutines.delay

@Composable
fun LiveVideoPreviewDialog(
    preferences: DuskWallPreferences,
    previewMode: ThemeMode,
    dimmingPercent: Float,
    onSelectPreviewMode: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    val animatedDimAlpha by animateFloatAsState(
        targetValue = if (previewMode == ThemeMode.DARK) dimmingPercent.coerceIn(0f, 0.60f) else 0f,
        animationSpec = tween(durationMillis = 150),
        label = "videoPreviewDimmingAlpha"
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
                label = "videoPreviewModeCrossfade"
            ) { mode ->
                val slot = preferences.videoSlotFor(mode)
                val videoUri = slot.videoUri
                if (!videoUri.isNullOrBlank()) {
                    SilentPreviewVideoPlayer(
                        slot = slot,
                        scalingMode = preferences.videoScalingMode,
                        speedMultiplier = preferences.videoPlaybackSpeed.multiplier,
                        smoothLoop = preferences.videoSmoothLoopCrossfade,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No ${mode.name.lowercase()} video selected yet.",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = animatedDimAlpha }
                    .background(Color.Black)
            )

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
                                "Dark Video • ${(dimmingPercent * 100).toInt()}% dim • ${preferences.videoPlaybackSpeed.label}"
                            } else {
                                "Light Video • ${preferences.videoPlaybackSpeed.label}"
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

@Composable
private fun SilentPreviewVideoPlayer(
    slot: VideoSlotConfig,
    scalingMode: VideoScalingMode,
    speedMultiplier: Float,
    smoothLoop: Boolean,
    modifier: Modifier = Modifier
) {
    val videoUri = slot.videoUri ?: return
    val context = LocalContext.current
    var videoWidth by remember(videoUri) { mutableIntStateOf(slot.width ?: 1080) }
    var videoHeight by remember(videoUri) { mutableIntStateOf(slot.height ?: 1920) }
    var loopAlpha by remember { mutableFloatStateOf(1f) }

    val player = remember(videoUri, slot.trimStartMs, slot.trimEndMs) {
        val silentAudio = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        ExoPlayer.Builder(context)
            .setAudioAttributes(silentAudio, false)
            .build()
            .apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ONE
                setMediaItem(
                    buildClippedMediaItem(
                        videoUri = videoUri,
                        trimStartMs = slot.trimStartMs,
                        trimEndMs = slot.trimEndMs
                    )
                )
                prepare()
                playWhenReady = true
            }
    }

    LaunchedEffect(player, speedMultiplier) {
        player.playbackParameters = PlaybackParameters(speedMultiplier)
    }

    LaunchedEffect(player, smoothLoop) {
        if (!smoothLoop) {
            loopAlpha = 1f
            return@LaunchedEffect
        }
        while (true) {
            val duration = player.duration
            val pos = player.currentPosition
            loopAlpha = if (duration != C.TIME_UNSET && duration > 1_400L) {
                when {
                    pos >= duration - 350L -> {
                        val rem = (duration - pos).coerceAtLeast(0L).toFloat()
                        (0.15f + 0.85f * (rem / 350f)).coerceIn(0.15f, 1f)
                    }
                    pos <= 350L -> {
                        (0.15f + 0.85f * (pos.toFloat() / 350f)).coerceIn(0.15f, 1f)
                    }
                    else -> 1f
                }
            } else {
                1f
            }
            delay(32L)
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    videoWidth = videoSize.width
                    videoHeight = videoSize.height
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    TransformedVideoSurfaceView(
        player = player,
        videoWidth = videoWidth,
        videoHeight = videoHeight,
        scalingMode = scalingMode,
        cropPreset = slot.cropPreset,
        cropScale = slot.cropScale,
        cropOffsetX = slot.cropOffsetX,
        cropOffsetY = slot.cropOffsetY,
        rotationDegrees = slot.normalizedRotation,
        isMirrored = slot.isMirrored,
        flipVertical = slot.flipVertical,
        brightness = slot.brightness,
        contrast = slot.contrast,
        saturation = slot.saturation,
        blurRadius = slot.blurRadius,
        blurStyle = slot.blurStyle,
        modifier = modifier.graphicsLayer { alpha = loopAlpha }
    )
}

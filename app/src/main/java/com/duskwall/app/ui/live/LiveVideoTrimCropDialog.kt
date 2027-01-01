package com.duskwall.app.ui.live

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.SurfaceTexture
import android.net.Uri
import android.os.Build
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.duskwall.app.domain.model.StaticCropPreset
import com.duskwall.app.domain.model.StaticImageEdit
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.VideoBlurStyle
import com.duskwall.app.domain.model.VideoScalingMode
import com.duskwall.app.domain.model.VideoSlotConfig
import com.duskwall.app.domain.model.VideoTransformEdits
import com.duskwall.app.ui.components.CropPresetSelectorRow
import com.duskwall.app.ui.components.OrientationControlRow
import com.duskwall.app.ui.components.ToneAndBlurControlPanel
import com.duskwall.app.wallpaper.WallpaperEngine
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

private enum class LiveEditorTab(val label: String) {
    CROP("Crop"),
    TRIM("Trim"),
    TONE("Tone")
}

@Composable
fun LiveVideoTrimCropDialog(
    mode: ThemeMode,
    slot: VideoSlotConfig,
    scalingMode: VideoScalingMode,
    dimmingPercent: Float,
    bottomInsetPadding: Dp = 0.dp,
    onSave: (VideoTransformEdits) -> Unit,
    onDismiss: () -> Unit
) {
    val videoUri = slot.videoUri ?: return
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val screenAspect = remember(config) {
        (config.screenWidthDp.toFloat() / config.screenHeightDp.toFloat().coerceAtLeast(1f))
            .coerceIn(0.42f, 0.72f)
    }

    var detectedDurationMs by remember(videoUri) {
        mutableStateOf((slot.durationMs ?: 0L).coerceAtLeast(1_000L))
    }
    val initialEndMs = remember(videoUri, slot.trimEndMs, detectedDurationMs) {
        val raw = slot.trimEndMs ?: detectedDurationMs
        raw.coerceIn(
            (slot.trimStartMs + VideoSlotConfig.MIN_TRIM_DURATION_MS).coerceAtMost(detectedDurationMs),
            detectedDurationMs
        )
    }

    var startMs by remember(videoUri) {
        mutableFloatStateOf(slot.trimStartMs.coerceAtLeast(0L).toFloat())
    }
    var endMs by remember(videoUri) {
        mutableFloatStateOf(initialEndMs.toFloat())
    }
    var committedStartMs by remember(videoUri) {
        mutableStateOf(slot.trimStartMs.coerceAtLeast(0L))
    }
    var committedEndMs by remember(videoUri) {
        mutableStateOf<Long?>(slot.trimEndMs)
    }

    var cropPreset by remember(videoUri) { mutableStateOf(slot.cropPreset) }
    val initMinScale = if (slot.cropPreset == StaticCropPreset.FREE) StaticImageEdit.MIN_FREE_SCALE else 1f
    var cropScale by remember(videoUri) {
        mutableFloatStateOf(slot.cropScale.coerceIn(initMinScale, StaticImageEdit.MAX_CROP_SCALE))
    }
    var cropOffsetX by remember(videoUri) { mutableFloatStateOf(slot.cropOffsetX) }
    var cropOffsetY by remember(videoUri) { mutableFloatStateOf(slot.cropOffsetY) }
    var rotationDegrees by remember(videoUri) { mutableIntStateOf(slot.normalizedRotation) }
    var isMirrored by remember(videoUri) { mutableStateOf(slot.isMirrored) }
    var flipVertical by remember(videoUri) { mutableStateOf(slot.flipVertical) }
    var brightness by remember(videoUri) { mutableFloatStateOf(slot.brightness) }
    var contrast by remember(videoUri) { mutableFloatStateOf(slot.contrast) }
    var saturation by remember(videoUri) { mutableFloatStateOf(slot.saturation) }
    var blurRadius by remember(videoUri) { mutableFloatStateOf(slot.blurRadius) }
    var blurStyle by remember(videoUri) { mutableStateOf(slot.blurStyle) }

    var activeTab by remember { mutableStateOf(LiveEditorTab.CROP) }
    var viewportW by remember { mutableIntStateOf(0) }
    var viewportH by remember { mutableIntStateOf(0) }
    var videoWidth by remember(videoUri) { mutableIntStateOf(slot.width ?: 1080) }
    var videoHeight by remember(videoUri) { mutableIntStateOf(slot.height ?: 1920) }

    val player = remember(videoUri) {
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
            }
    }

    LaunchedEffect(player, videoUri, committedStartMs, committedEndMs) {
        val item = buildClippedMediaItem(
            videoUri = videoUri,
            trimStartMs = committedStartMs,
            trimEndMs = committedEndMs
        )
        player.setMediaItem(item)
        player.prepare()
        player.playWhenReady = true
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY && committedEndMs == null) {
                    val dur = player.duration
                    if (dur > VideoSlotConfig.MIN_TRIM_DURATION_MS && slot.durationMs == null) {
                        detectedDurationMs = dur
                        endMs = dur.toFloat()
                    }
                }
            }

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

    BackHandler(onBack = onDismiss)

    val hasAnyChanges = cropPreset != StaticCropPreset.FILL_CROP ||
        abs(cropScale - 1f) > 0.01f ||
        abs(cropOffsetX) > 0.01f ||
        abs(cropOffsetY) > 0.01f ||
        rotationDegrees != 0 ||
        isMirrored ||
        flipVertical ||
        abs(brightness) > 0.005f ||
        abs(contrast - 1f) > 0.005f ||
        abs(saturation - 1f) > 0.005f ||
        blurRadius > 0.25f ||
        blurStyle != VideoBlurStyle.NORMAL ||
        startMs > 0f ||
        endMs < detectedDurationMs - 200f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0B0E))
            .pointerInput(Unit) {}
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 12.dp + bottomInsetPadding
            ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close live editor",
                    tint = Color.White
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White.copy(alpha = 0.10f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (mode == ThemeMode.DARK) {
                            Icons.Rounded.DarkMode
                        } else {
                            Icons.Rounded.LightMode
                        },
                        contentDescription = null,
                        tint = if (mode == ThemeMode.DARK) Color(0xFF9BB1FF) else Color(0xFFF5B971),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (mode == ThemeMode.DARK) "Dark Live Editor" else "Light Live Editor",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Button(
                onClick = {
                    val finalStart = startMs.roundToLong().coerceAtLeast(0L)
                    val rawEnd = endMs.roundToLong()
                    val finalEnd = if (rawEnd >= detectedDurationMs - 200L) null else rawEnd
                    onSave(
                        VideoTransformEdits(
                            trimStartMs = finalStart,
                            trimEndMs = finalEnd,
                            cropPreset = cropPreset,
                            cropScale = cropScale,
                            cropOffsetX = cropOffsetX,
                            cropOffsetY = cropOffsetY,
                            rotationDegrees = rotationDegrees,
                            isMirrored = isMirrored,
                            flipVertical = flipVertical,
                            brightness = brightness,
                            contrast = contrast,
                            saturation = saturation,
                            blurRadius = blurRadius,
                            blurStyle = blurStyle
                        )
                    )
                },
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Save")
            }
        }

        // Interactive Pinch/Zoom & Drag-to-Pan Frame Stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            val frameShape = RoundedCornerShape(24.dp)
            Surface(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(screenAspect)
                    .clip(frameShape)
                    .pointerInput(cropPreset, videoWidth, videoHeight, scalingMode, rotationDegrees) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val (frameW, frameH) = WallpaperEngine.computeStaticFrameSize(
                                preset = cropPreset,
                                width = size.width.toFloat(),
                                height = size.height.toFloat()
                            )
                            val minScale = if (cropPreset == StaticCropPreset.FREE) {
                                StaticImageEdit.MIN_FREE_SCALE
                            } else {
                                1f
                            }
                            val newScale = (cropScale * zoom).coerceIn(
                                minScale,
                                StaticImageEdit.MAX_CROP_SCALE
                            )
                            val (maxPanX, maxPanY) = computeMaxNormalizedPan(
                                viewWidth = frameW.toInt().coerceAtLeast(1),
                                viewHeight = frameH.toInt().coerceAtLeast(1),
                                videoWidth = videoWidth,
                                videoHeight = videoHeight,
                                scalingMode = effectiveScalingModeForPreset(cropPreset, scalingMode),
                                rotationDegrees = rotationDegrees,
                                cropScale = newScale
                            )
                            val deltaNormX = pan.x / (frameW / 2f).coerceAtLeast(1f)
                            val deltaNormY = pan.y / (frameH / 2f).coerceAtLeast(1f)
                            cropScale = newScale
                            cropOffsetX = (cropOffsetX + deltaNormX).coerceIn(-maxPanX, maxPanX)
                            cropOffsetY = (cropOffsetY + deltaNormY).coerceIn(-maxPanY, maxPanY)
                        }
                    },
                shape = frameShape,
                color = Color.Black,
                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.45f))
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val density = LocalDensity.current
                    val viewW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val viewH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                    val (frameW, frameH) = WallpaperEngine.computeStaticFrameSize(
                        preset = cropPreset,
                        width = viewW,
                        height = viewH
                    )
                    val frameWidthDp = with(density) { frameW.toDp() }
                    val frameHeightDp = with(density) { frameH.toDp() }

                    Box(
                        modifier = Modifier
                            .requiredSize(frameWidthDp, frameHeightDp)
                            .align(Alignment.Center)
                            .clipToBounds()
                    ) {
                        TransformedVideoSurfaceView(
                            player = player,
                            videoWidth = videoWidth,
                            videoHeight = videoHeight,
                            scalingMode = effectiveScalingModeForPreset(cropPreset, scalingMode),
                            cropPreset = cropPreset,
                            cropScale = cropScale,
                            cropOffsetX = cropOffsetX,
                            cropOffsetY = cropOffsetY,
                            rotationDegrees = rotationDegrees,
                            isMirrored = isMirrored,
                            flipVertical = flipVertical,
                            brightness = brightness,
                            contrast = contrast,
                            saturation = saturation,
                            blurRadius = blurRadius,
                            blurStyle = blurStyle,
                            onViewportMeasured = { w, h ->
                                viewportW = w
                                viewportH = h
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        if (mode == ThemeMode.DARK && dimmingPercent > 0.005f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = dimmingPercent.coerceIn(0f, 0.60f)))
                            )
                        }

                        // Subtle framing thirds grid
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val lineColor = Color.White.copy(alpha = 0.18f)
                            val thirdW = size.width / 3f
                            val thirdH = size.height / 3f
                            drawLine(lineColor, Offset(thirdW, 0f), Offset(thirdW, size.height), 1.dp.toPx())
                            drawLine(lineColor, Offset(thirdW * 2f, 0f), Offset(thirdW * 2f, size.height), 1.dp.toPx())
                            drawLine(lineColor, Offset(0f, thirdH), Offset(size.width, thirdH), 1.dp.toPx())
                            drawLine(lineColor, Offset(0f, thirdH * 2f), Offset(size.width, thirdH * 2f), 1.dp.toPx())
                        }
                    }

                    // Status pill
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.60f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Crop,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            val statusParts = buildList {
                                add(cropPreset.label)
                                add(String.format(Locale.US, "%.2fx", cropScale))
                                if (rotationDegrees != 0) add("${rotationDegrees}°")
                                if (isMirrored) add("Flip H")
                                if (flipVertical) add("Flip V")
                            }
                            Text(
                                text = statusParts.joinToString(" • "),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Bottom Tabs (Crop | Trim | Tone + Reset) + Controls Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF171920),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                        LiveEditorTab.entries.forEachIndexed { index, tab ->
                            SegmentedButton(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = Color(0xFF3949AB),
                                    activeContentColor = Color.White,
                                    inactiveContainerColor = Color.White.copy(alpha = 0.08f),
                                    inactiveContentColor = Color.White.copy(alpha = 0.78f),
                                    activeBorderColor = Color(0xFF6B85FF),
                                    inactiveBorderColor = Color.White.copy(alpha = 0.16f)
                                ),
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = LiveEditorTab.entries.size
                                ),
                                icon = {
                                    Icon(
                                        imageVector = when (tab) {
                                            LiveEditorTab.CROP -> Icons.Rounded.Crop
                                            LiveEditorTab.TRIM -> Icons.Rounded.ContentCut
                                            LiveEditorTab.TONE -> Icons.Rounded.Tune
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            ) {
                                Text(tab.label, maxLines = 1)
                            }
                        }
                    }

                    TextButton(
                        onClick = {
                            val safeDuration = detectedDurationMs.coerceAtLeast(VideoSlotConfig.MIN_TRIM_DURATION_MS)
                            cropPreset = StaticCropPreset.FILL_CROP
                            cropScale = 1f
                            cropOffsetX = 0f
                            cropOffsetY = 0f
                            rotationDegrees = 0
                            isMirrored = false
                            flipVertical = false
                            brightness = 0f
                            contrast = 1f
                            saturation = 1f
                            blurRadius = 0f
                            blurStyle = VideoBlurStyle.NORMAL
                            startMs = 0f
                            endMs = safeDuration.toFloat()
                            committedStartMs = 0L
                            committedEndMs = null
                        },
                        enabled = hasAnyChanges,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = Color.White,
                            disabledContentColor = Color.White.copy(alpha = 0.40f)
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Reset",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("Reset")
                    }
                }

                when (activeTab) {
                    LiveEditorTab.CROP -> {
                        CropPresetSelectorRow(
                            selectedPreset = cropPreset,
                            onSelectPreset = { preset ->
                                cropPreset = preset
                                cropScale = 1f
                                cropOffsetX = 0f
                                cropOffsetY = 0f
                            }
                        )

                        OrientationControlRow(
                            rotationDegrees = rotationDegrees,
                            flipHorizontal = isMirrored,
                            flipVertical = flipVertical,
                            onRotate = {
                                val nextRot = (rotationDegrees + 90) % 360
                                rotationDegrees = nextRot
                                val (maxPanX, maxPanY) = computeMaxNormalizedPan(
                                    viewWidth = viewportW,
                                    viewHeight = viewportH,
                                    videoWidth = videoWidth,
                                    videoHeight = videoHeight,
                                    scalingMode = effectiveScalingModeForPreset(cropPreset, scalingMode),
                                    rotationDegrees = nextRot,
                                    cropScale = cropScale
                                )
                                cropOffsetX = cropOffsetX.coerceIn(-maxPanX, maxPanX)
                                cropOffsetY = cropOffsetY.coerceIn(-maxPanY, maxPanY)
                            },
                            onToggleFlipHorizontal = { isMirrored = !isMirrored },
                            onToggleFlipVertical = { flipVertical = !flipVertical }
                        )
                    }

                    LiveEditorTab.TRIM -> {
                        val safeDuration = detectedDurationMs.coerceAtLeast(VideoSlotConfig.MIN_TRIM_DURATION_MS)
                        val activeSpanSec = ((endMs - startMs).coerceAtLeast(0f) / 1000f)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Trim Range",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "%s – %s (%.1fs)",
                                        formatMs(startMs.roundToLong()),
                                        formatMs(endMs.roundToLong()),
                                        activeSpanSec
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }

                            FilledTonalButton(
                                onClick = {
                                    startMs = 0f
                                    endMs = safeDuration.toFloat()
                                    committedStartMs = 0L
                                    committedEndMs = null
                                },
                                enabled = startMs > 0f || endMs < safeDuration - 200f,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.16f),
                                    contentColor = Color.White,
                                    disabledContainerColor = Color.White.copy(alpha = 0.08f),
                                    disabledContentColor = Color.White.copy(alpha = 0.42f)
                                )
                            ) {
                                Text("Full Clip")
                            }
                        }

                        RangeSlider(
                            value = startMs.coerceIn(0f, (endMs - VideoSlotConfig.MIN_TRIM_DURATION_MS).coerceAtLeast(0f))..
                                endMs.coerceIn(
                                    (startMs + VideoSlotConfig.MIN_TRIM_DURATION_MS).coerceAtMost(safeDuration.toFloat()),
                                    safeDuration.toFloat()
                                ),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color(0xFF9BB1FF),
                                inactiveTrackColor = Color.White.copy(alpha = 0.24f)
                            ),
                            onValueChange = { range ->
                                val minGap = VideoSlotConfig.MIN_TRIM_DURATION_MS.toFloat()
                                var s = range.start.coerceIn(0f, safeDuration.toFloat())
                                var e = range.endInclusive.coerceIn(0f, safeDuration.toFloat())
                                if (e - s < minGap) {
                                    if (abs(s - startMs) > 1f) {
                                        s = (e - minGap).coerceAtLeast(0f)
                                    } else {
                                        e = (s + minGap).coerceAtMost(safeDuration.toFloat())
                                    }
                                }
                                startMs = s
                                endMs = e
                            },
                            onValueChangeFinished = {
                                val newStart = startMs.roundToLong().coerceAtLeast(0L)
                                val rawEnd = endMs.roundToLong()
                                val newEnd = if (rawEnd >= safeDuration - 200L) null else rawEnd
                                committedStartMs = newStart
                                committedEndMs = newEnd
                            },
                            valueRange = 0f..safeDuration.toFloat()
                        )
                    }

                    LiveEditorTab.TONE -> {
                        ToneAndBlurControlPanel(
                            brightness = brightness,
                            contrast = contrast,
                            saturation = saturation,
                            blurRadius = blurRadius,
                            blurStyle = blurStyle,
                            onBrightnessChange = { brightness = it },
                            onContrastChange = { contrast = it },
                            onSaturationChange = { saturation = it },
                            onBlurRadiusChange = { blurRadius = it },
                            onBlurStyleChange = { blurStyle = it }
                        )
                    }
                }
            }
        }
    }
}

private fun effectiveScalingModeForPreset(
    cropPreset: StaticCropPreset,
    fallback: VideoScalingMode
): VideoScalingMode {
    return when (cropPreset) {
        StaticCropPreset.SCREEN_FIT -> VideoScalingMode.FIT
        StaticCropPreset.RATIO_9_16,
        StaticCropPreset.RATIO_16_9 -> VideoScalingMode.FILL
        StaticCropPreset.FILL_CROP,
        StaticCropPreset.FREE -> fallback
    }
}

/**
 * Shared TextureView wrapper applying aspect-accurate framing, 4-way rotation,
 * horizontal/vertical flips, pinch zoom, pan translation, and API 31+ RenderEffect
 * tone/blur preview so Live Editor, Preview, and Slot Cards match OpenGL output.
 */
@Composable
fun TransformedVideoSurfaceView(
    player: ExoPlayer,
    videoWidth: Int,
    videoHeight: Int,
    scalingMode: VideoScalingMode,
    cropScale: Float,
    cropOffsetX: Float,
    cropOffsetY: Float,
    rotationDegrees: Int,
    isMirrored: Boolean,
    modifier: Modifier = Modifier,
    cropPreset: StaticCropPreset = StaticCropPreset.FILL_CROP,
    flipVertical: Boolean = false,
    brightness: Float = 0f,
    contrast: Float = 1f,
    saturation: Float = 1f,
    blurRadius: Float = 0f,
    blurStyle: VideoBlurStyle = VideoBlurStyle.NORMAL,
    onViewportMeasured: ((Int, Int) -> Unit)? = null
) {
    val density = LocalDensity.current
    val safeVideoW = videoWidth.coerceAtLeast(1)
    val safeVideoH = videoHeight.coerceAtLeast(1)
    val safeRot = VideoSlotConfig.normalizeRotationDegrees(rotationDegrees)
    val minScale = if (cropPreset == StaticCropPreset.FREE) StaticImageEdit.MIN_FREE_SCALE else 1f
    val safeCropScale = cropScale.coerceIn(minScale, StaticImageEdit.MAX_CROP_SCALE)
    val resolvedScaling = effectiveScalingModeForPreset(cropPreset, scalingMode)

    BoxWithConstraints(
        modifier = modifier.clipToBounds(),
        contentAlignment = Alignment.Center
    ) {
        val viewW = constraints.maxWidth.coerceAtLeast(1)
        val viewH = constraints.maxHeight.coerceAtLeast(1)
        LaunchedEffect(viewW, viewH) {
            onViewportMeasured?.invoke(viewW, viewH)
        }

        val k = computeUniformVideoScale(
            viewWidth = viewW,
            viewHeight = viewH,
            videoWidth = safeVideoW,
            videoHeight = safeVideoH,
            scalingMode = resolvedScaling,
            rotationDegrees = safeRot
        )
        val contentWidthDp = with(density) { (safeVideoW * k).toDp() }
        val contentHeightDp = with(density) { (safeVideoH * k).toDp() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = safeCropScale * if (isMirrored) -1f else 1f
                    scaleY = safeCropScale * if (flipVertical) -1f else 1f
                    translationX = cropOffsetX * (viewW / 2f)
                    translationY = cropOffsetY * (viewH / 2f)
                },
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            private var boundSurface: Surface? = null
                            override fun onSurfaceTextureAvailable(
                                st: SurfaceTexture,
                                w: Int,
                                h: Int
                            ) {
                                val s = Surface(st)
                                boundSurface = s
                                player.setVideoSurface(s)
                            }

                            override fun onSurfaceTextureSizeChanged(
                                st: SurfaceTexture,
                                w: Int,
                                h: Int
                            ) = Unit

                            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                player.clearVideoSurface()
                                boundSurface?.release()
                                boundSurface = null
                                return true
                            }

                            override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                        }
                    }
                },
                update = { tv ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        applyTextureViewRenderEffects(
                            textureView = tv,
                            brightness = brightness,
                            contrast = contrast,
                            saturation = saturation,
                            blurRadius = blurRadius
                        )
                    }
                },
                modifier = Modifier
                    .requiredSize(contentWidthDp, contentHeightDp)
                    .graphicsLayer {
                        rotationZ = safeRot.toFloat()
                    }
            )
        }

        // Visual brightness preview fallback for Android 8–11 (full shader runs in DuskWallLiveService GL)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && abs(brightness) > 0.01f) {
            val tint = if (brightness > 0f) Color.White else Color.Black
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tint.copy(alpha = (abs(brightness) * 0.65f).coerceIn(0f, 0.45f)))
            )
        }

        // Lightweight frosted glass sheen preview when Liquid Glass Blur is active
        if (blurStyle == VideoBlurStyle.LIQUID_GLASS && blurRadius > 0.25f) {
            val strength = (blurRadius / StaticImageEdit.MAX_BLUR_RADIUS).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFE0EEFF).copy(alpha = 0.14f + 0.12f * strength),
                                Color.White.copy(alpha = 0.04f + 0.08f * strength),
                                Color(0xFFD5E4FF).copy(alpha = 0.08f + 0.10f * strength)
                            )
                        )
                    )
            )
        }
    }
}

private fun applyTextureViewRenderEffects(
    textureView: TextureView,
    brightness: Float,
    contrast: Float,
    saturation: Float,
    blurRadius: Float
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val hasTone = abs(brightness) > 0.005f || abs(contrast - 1f) > 0.005f || abs(saturation - 1f) > 0.005f
    val hasBlur = blurRadius > 0.25f
    if (!hasTone && !hasBlur) {
        textureView.setRenderEffect(null)
        return
    }
    val toneEffect = if (hasTone) {
        val values = WallpaperEngine.buildToneColorMatrixValues(brightness, contrast, saturation)
        RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(ColorMatrix(values)))
    } else {
        null
    }
    val blurEffect = if (hasBlur) {
        val clamped = blurRadius.coerceIn(0.5f, StaticImageEdit.MAX_BLUR_RADIUS)
        RenderEffect.createBlurEffect(clamped, clamped, Shader.TileMode.CLAMP)
    } else {
        null
    }
    val combined = when {
        toneEffect != null && blurEffect != null ->
            RenderEffect.createChainEffect(blurEffect, toneEffect)
        else -> toneEffect ?: blurEffect
    }
    textureView.setRenderEffect(combined)
}

fun buildClippedMediaItem(
    videoUri: String,
    trimStartMs: Long,
    trimEndMs: Long?
): MediaItem {
    val builder = MediaItem.Builder().setUri(Uri.parse(videoUri))
    val safeStart = trimStartMs.coerceAtLeast(0L)
    val safeEnd = trimEndMs?.takeIf { it > safeStart + VideoSlotConfig.MIN_TRIM_DURATION_MS }
    if (safeStart > 0L || safeEnd != null) {
        val clipBuilder = MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(safeStart)
        if (safeEnd != null) {
            clipBuilder.setEndPositionMs(safeEnd)
        }
        builder.setClippingConfiguration(clipBuilder.build())
    }
    return builder.build()
}

fun computeUniformVideoScale(
    viewWidth: Int,
    viewHeight: Int,
    videoWidth: Int,
    videoHeight: Int,
    scalingMode: VideoScalingMode,
    rotationDegrees: Int
): Float {
    if (viewWidth <= 0 || viewHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) return 1f
    val rot = VideoSlotConfig.normalizeRotationDegrees(rotationDegrees)
    val effectiveW = if (rot == 90 || rot == 270) videoHeight else videoWidth
    val effectiveH = if (rot == 90 || rot == 270) videoWidth else videoHeight
    return when (scalingMode) {
        VideoScalingMode.FILL -> maxOf(
            viewWidth.toFloat() / effectiveW.toFloat(),
            viewHeight.toFloat() / effectiveH.toFloat()
        )
        VideoScalingMode.FIT -> minOf(
            viewWidth.toFloat() / effectiveW.toFloat(),
            viewHeight.toFloat() / effectiveH.toFloat()
        )
    }
}

fun computeMaxNormalizedPan(
    viewWidth: Int,
    viewHeight: Int,
    videoWidth: Int,
    videoHeight: Int,
    scalingMode: VideoScalingMode,
    rotationDegrees: Int,
    cropScale: Float
): Pair<Float, Float> {
    if (viewWidth <= 0 || viewHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) {
        return 0.45f to 0.45f
    }
    val rot = VideoSlotConfig.normalizeRotationDegrees(rotationDegrees)
    val effectiveW = if (rot == 90 || rot == 270) videoHeight else videoWidth
    val effectiveH = if (rot == 90 || rot == 270) videoWidth else videoHeight
    val k = computeUniformVideoScale(
        viewWidth = viewWidth,
        viewHeight = viewHeight,
        videoWidth = videoWidth,
        videoHeight = videoHeight,
        scalingMode = scalingMode,
        rotationDegrees = rot
    )
    val safeScale = cropScale.coerceIn(StaticImageEdit.MIN_FREE_SCALE, StaticImageEdit.MAX_CROP_SCALE)
    val minFitPan = if (scalingMode == VideoScalingMode.FIT) 0.45f else 0f
    val maxPanX = ((effectiveW * k * safeScale) / viewWidth.toFloat() - 1f).coerceAtLeast(minFitPan)
    val maxPanY = ((effectiveH * k * safeScale) / viewHeight.toFloat() - 1f).coerceAtLeast(minFitPan)
    return maxPanX to maxPanY
}

private fun formatMs(ms: Long): String {
    val clamped = ms.coerceAtLeast(0L)
    val totalTenths = clamped / 100L
    val tenths = totalTenths % 10L
    val totalSec = totalTenths / 10L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d.%d", mins, secs, tenths)
}

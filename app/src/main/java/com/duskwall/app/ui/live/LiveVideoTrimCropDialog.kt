package com.duskwall.app.ui.live

import android.graphics.SurfaceTexture
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.VideoScalingMode
import com.duskwall.app.domain.model.VideoSlotConfig
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

@Composable
fun LiveVideoTrimCropDialog(
    mode: ThemeMode,
    slot: VideoSlotConfig,
    scalingMode: VideoScalingMode,
    dimmingPercent: Float,
    bottomInsetPadding: Dp = 0.dp,
    onSave: (
        trimStartMs: Long,
        trimEndMs: Long?,
        cropScale: Float,
        cropOffsetX: Float,
        cropOffsetY: Float,
        rotationDegrees: Int,
        isMirrored: Boolean
    ) -> Unit,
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
        (slot.trimEndMs ?: detectedDurationMs).coerceIn(
            VideoSlotConfig.MIN_TRIM_DURATION_MS,
            detectedDurationMs.coerceAtLeast(VideoSlotConfig.MIN_TRIM_DURATION_MS)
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

    var cropScale by remember(videoUri) {
        mutableFloatStateOf(slot.cropScale.coerceIn(1f, VideoSlotConfig.MAX_CROP_SCALE))
    }
    var cropOffsetX by remember(videoUri) {
        mutableFloatStateOf(slot.cropOffsetX)
    }
    var cropOffsetY by remember(videoUri) {
        mutableFloatStateOf(slot.cropOffsetY)
    }
    var rotationDegrees by remember(videoUri) {
        mutableIntStateOf(slot.normalizedRotation)
    }
    var isMirrored by remember(videoUri) {
        mutableStateOf(slot.isMirrored)
    }

    var viewportW by remember { mutableIntStateOf(0) }
    var viewportH by remember { mutableIntStateOf(0) }
    var videoWidth by remember { mutableIntStateOf(slot.width ?: 1080) }
    var videoHeight by remember { mutableIntStateOf(slot.height ?: 1920) }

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
        val mediaItem = buildClippedMediaItem(
            videoUri = videoUri,
            trimStartMs = committedStartMs,
            trimEndMs = committedEndMs
        )
        player.setMediaItem(mediaItem)
        player.prepare()
        player.playWhenReady = true
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    videoWidth = videoSize.width
                    videoHeight = videoSize.height
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY && slot.durationMs == null && player.duration > 0L) {
                    val d = player.duration.coerceAtLeast(VideoSlotConfig.MIN_TRIM_DURATION_MS)
                    if (committedStartMs == 0L && committedEndMs == null) {
                        detectedDurationMs = d
                        endMs = d.toFloat()
                    }
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0B0E))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 12.dp + bottomInsetPadding
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        contentDescription = "Close editor",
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
                            text = "${if (mode == ThemeMode.DARK) "Dark" else "Light"} Trim & Frame",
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
                            finalStart,
                            finalEnd,
                            cropScale,
                            cropOffsetX,
                            cropOffsetY,
                            rotationDegrees,
                            isMirrored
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
                        .pointerInput(videoWidth, videoHeight, scalingMode, rotationDegrees) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val newScale = (cropScale * zoom).coerceIn(1f, VideoSlotConfig.MAX_CROP_SCALE)
                                val (maxPanX, maxPanY) = computeMaxNormalizedPan(
                                    viewWidth = size.width,
                                    viewHeight = size.height,
                                    videoWidth = videoWidth,
                                    videoHeight = videoHeight,
                                    scalingMode = scalingMode,
                                    rotationDegrees = rotationDegrees,
                                    cropScale = newScale
                                )
                                val deltaNormX = pan.x / (w / 2f)
                                val deltaNormY = pan.y / (h / 2f)
                                cropScale = newScale
                                cropOffsetX = (cropOffsetX + deltaNormX).coerceIn(-maxPanX, maxPanX)
                                cropOffsetY = (cropOffsetY + deltaNormY).coerceIn(-maxPanY, maxPanY)
                            }
                        },
                    shape = frameShape,
                    color = Color.Black,
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.45f))
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        TransformedVideoSurfaceView(
                            player = player,
                            videoWidth = videoWidth,
                            videoHeight = videoHeight,
                            scalingMode = scalingMode,
                            cropScale = cropScale,
                            cropOffsetX = cropOffsetX,
                            cropOffsetY = cropOffsetY,
                            rotationDegrees = rotationDegrees,
                            isMirrored = isMirrored,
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

                        // Zoom + orientation badge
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
                                    add(String.format(Locale.US, "%.2fx", cropScale))
                                    if (rotationDegrees != 0) add("${rotationDegrees}°")
                                    if (isMirrored) add("Mirrored")
                                }
                                Text(
                                    text = "Pinch & drag • ${statusParts.joinToString(" • ")}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Trim, Rotation & Mirror Controls Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF171920),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val safeDuration = detectedDurationMs.coerceAtLeast(VideoSlotConfig.MIN_TRIM_DURATION_MS)
                    val activeSpanSec = ((endMs - startMs).coerceAtLeast(0f) / 1000f)

                    // Compact 4-way Rotate + Mirror controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val nextRot = (rotationDegrees + 90) % 360
                                rotationDegrees = nextRot
                                val (maxPanX, maxPanY) = computeMaxNormalizedPan(
                                    viewWidth = viewportW,
                                    viewHeight = viewportH,
                                    videoWidth = videoWidth,
                                    videoHeight = videoHeight,
                                    scalingMode = scalingMode,
                                    rotationDegrees = nextRot,
                                    cropScale = cropScale
                                )
                                cropOffsetX = cropOffsetX.coerceIn(-maxPanX, maxPanX)
                                cropOffsetY = cropOffsetY.coerceIn(-maxPanY, maxPanY)
                            },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (rotationDegrees != 0) {
                                    Color(0xFF3949AB)
                                } else {
                                    Color.White.copy(alpha = 0.14f)
                                },
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                                contentDescription = "Rotate 90 degrees",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Rotate ${rotationDegrees}°")
                        }

                        FilterChip(
                            selected = isMirrored,
                            onClick = { isMirrored = !isMirrored },
                            label = { Text("Mirror") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Flip,
                                    contentDescription = "Mirror horizontally",
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.White.copy(alpha = 0.10f),
                                labelColor = Color.White,
                                iconColor = Color.White,
                                selectedContainerColor = Color(0xFF3949AB),
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isMirrored,
                                borderColor = Color.White.copy(alpha = 0.22f),
                                selectedBorderColor = Color(0xFF9BB1FF)
                            ),
                            shape = RoundedCornerShape(14.dp)
                        )

                        Spacer(modifier = Modifier.weight(1f))

                        TextButton(
                            onClick = {
                                cropScale = 1f
                                cropOffsetX = 0f
                                cropOffsetY = 0f
                                rotationDegrees = 0
                                isMirrored = false
                            },
                            enabled = abs(cropScale - 1f) > 0.01f ||
                                abs(cropOffsetX) > 0.01f ||
                                abs(cropOffsetY) > 0.01f ||
                                rotationDegrees != 0 ||
                                isMirrored,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = Color.White,
                                disabledContentColor = Color.White.copy(alpha = 0.40f)
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset")
                        }
                    }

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
            }
        }
    }
}

/**
 * Shared TextureView wrapper applying aspect-accurate Fill/Fit sizing, 4-way rotation,
 * screen-space horizontal mirroring, pinch zoom, and pan translation via Compose graphicsLayer
 * so visual framing matches DuskWallLiveService's OpenGL pipeline 1:1.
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
    onViewportMeasured: ((Int, Int) -> Unit)? = null
) {
    val density = LocalDensity.current
    val safeVideoW = videoWidth.coerceAtLeast(1)
    val safeVideoH = videoHeight.coerceAtLeast(1)
    val safeRot = VideoSlotConfig.normalizeRotationDegrees(rotationDegrees)
    val safeCropScale = cropScale.coerceIn(1f, VideoSlotConfig.MAX_CROP_SCALE)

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
            scalingMode = scalingMode,
            rotationDegrees = safeRot
        )
        val contentWidthDp = with(density) { (safeVideoW * k).toDp() }
        val contentHeightDp = with(density) { (safeVideoH * k).toDp() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val mirrorSign = if (isMirrored) -1f else 1f
                    scaleX = safeCropScale * mirrorSign
                    scaleY = safeCropScale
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
                modifier = Modifier
                    .requiredSize(contentWidthDp, contentHeightDp)
                    .graphicsLayer {
                        rotationZ = safeRot.toFloat()
                    }
            )
        }
    }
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
    val safeScale = cropScale.coerceIn(1f, VideoSlotConfig.MAX_CROP_SCALE)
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

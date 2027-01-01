package com.duskwall.app.ui.live

import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.video.videoFrameMicros
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.VideoScalingMode
import com.duskwall.app.domain.model.VideoSlotConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

private const val MAX_CARD_PREVIEW_DURATION_MS = 5_000L

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoSlotCard(
    mode: ThemeMode,
    slot: VideoSlotConfig,
    isActiveTheme: Boolean,
    dimmingOverlayAlpha: Float,
    thumbnailRevision: Int = 0,
    isPlaybackActive: Boolean = true,
    onPickGalleryVideo: () -> Unit,
    onSelectVideoFile: () -> Unit,
    onPickVideoFolder: () -> Unit,
    onShuffleFolder: () -> Unit,
    onClearSlot: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(26.dp)
    val isDarkSlot = mode == ThemeMode.DARK
    val accentColor = if (isDarkSlot) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }

    val borderStroke = if (isActiveTheme) {
        BorderStroke(2.dp, accentColor)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }

    var selectorMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .aspectRatio(0.62f)
            .clip(shape)
            .clickable(onClick = onPickGalleryVideo),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = borderStroke,
        tonalElevation = 2.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val lifecycleOwner = LocalLifecycleOwner.current
            var isStarted by remember(lifecycleOwner) {
                mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
            }
            var isResumed by remember(lifecycleOwner) {
                mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
            }
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { owner, _ ->
                    val current = owner.lifecycle.currentState
                    isStarted = current.isAtLeast(Lifecycle.State.STARTED)
                    isResumed = current.isAtLeast(Lifecycle.State.RESUMED)
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            val thumbUri = slot.thumbnailUri?.takeIf { it.isNotBlank() }
            val videoUri = slot.videoUri?.takeIf { it.isNotBlank() }
            val previewStartMs = slot.trimStartMs.coerceAtLeast(0L)
            val maxPreviewEndMs = previewStartMs + MAX_CARD_PREVIEW_DURATION_MS
            val configuredEndMs = listOfNotNull(slot.trimEndMs, slot.durationMs)
                .filter { it > previewStartMs + VideoSlotConfig.MIN_TRIM_DURATION_MS }
                .minOrNull()
            val previewEndMs = if (configuredEndMs != null) {
                minOf(configuredEndMs, maxPreviewEndMs)
            } else {
                maxPreviewEndMs
            }

            var useVideoFallback by remember(thumbUri, videoUri, thumbnailRevision) {
                mutableStateOf(thumbUri == null)
            }
            var staticPreviewFailed by remember(thumbUri, videoUri, thumbnailRevision) {
                mutableStateOf(false)
            }
            var videoPlaybackFailed by remember(videoUri, previewStartMs, previewEndMs) {
                mutableStateOf(false)
            }
            var hasRenderedVideoFrame by remember(videoUri, previewStartMs, previewEndMs, isPlaybackActive, isStarted) {
                mutableStateOf(false)
            }

            val activeStaticModelUri = if (!useVideoFallback) thumbUri else videoUri
            val canShowStaticPreview = activeStaticModelUri != null && !staticPreviewFailed

            // Defer ExoPlayer + TextureView creation slightly when card mounts/attaches so
            // simultaneous Light & Dark video initialization doesn't block Frame 1.
            var playerAttached by remember(videoUri, isPlaybackActive, isStarted) {
                mutableStateOf(false)
            }
            val staggerMs = if (isDarkSlot) 110L else 0L
            LaunchedEffect(videoUri, isPlaybackActive, isStarted, staggerMs) {
                if (videoUri != null && isPlaybackActive && isStarted) {
                    if (staggerMs > 0L) delay(staggerMs)
                    playerAttached = true
                } else {
                    playerAttached = false
                }
            }

            val activeVideoUri = videoUri?.takeIf {
                playerAttached && isPlaybackActive && isStarted && !videoPlaybackFailed
            }
            val canShowPreview = canShowStaticPreview || (activeVideoUri != null && hasRenderedVideoFrame)

            if (canShowStaticPreview) {
                val thumbLastModified by produceState(
                    initialValue = 0L,
                    key1 = activeStaticModelUri,
                    key2 = useVideoFallback,
                    key3 = thumbnailRevision
                ) {
                    val uriStr = activeStaticModelUri
                    value = if (!useVideoFallback && uriStr != null && uriStr.startsWith("file://")) {
                        withContext(Dispatchers.IO) {
                            Uri.parse(uriStr).path?.let { File(it).lastModified() } ?: 0L
                        }
                    } else {
                        0L
                    }
                }
                val imageRequest = remember(activeStaticModelUri, useVideoFallback, thumbLastModified, thumbnailRevision) {
                    val parsed = Uri.parse(activeStaticModelUri)
                    ImageRequest.Builder(context)
                        .data(parsed)
                        .crossfade(false)
                        .allowHardware(false)
                        .apply {
                            if (!useVideoFallback && parsed.scheme == "file") {
                                val keySuffix = "#$thumbLastModified#$thumbnailRevision"
                                memoryCacheKey("$activeStaticModelUri$keySuffix")
                                diskCacheKey("$activeStaticModelUri$keySuffix")
                            } else if (useVideoFallback) {
                                videoFrameMicros(500_000L)
                            }
                        }
                        .build()
                }
                AsyncImage(
                    model = imageRequest,
                    contentDescription = "${mode.name} video wallpaper preview",
                    contentScale = ContentScale.Crop,
                    onError = {
                        if (!useVideoFallback && videoUri != null) {
                            useVideoFallback = true
                        } else {
                            staticPreviewFailed = true
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (activeVideoUri != null) {
                val videoAlpha by animateFloatAsState(
                    targetValue = if (hasRenderedVideoFrame) 1f else 0f,
                    animationSpec = tween(durationMillis = 180),
                    label = "cardVideoFadeIn"
                )
                SlotLoopingVideoPreview(
                    videoUri = activeVideoUri,
                    slot = slot,
                    previewStartMs = previewStartMs,
                    previewEndMs = previewEndMs,
                    isPlaying = isResumed,
                    onFirstFrameRendered = { hasRenderedVideoFrame = true },
                    onPlaybackError = {
                        hasRenderedVideoFrame = false
                        videoPlaybackFailed = true
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = videoAlpha }
                )
            }

            if (canShowPreview) {
                val animatedDimAlpha by animateFloatAsState(
                    targetValue = if (isDarkSlot) dimmingOverlayAlpha.coerceIn(0f, 0.60f) else 0f,
                    animationSpec = tween(durationMillis = 150),
                    label = "videoCardDimmingAlpha"
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = animatedDimAlpha }
                        .background(Color.Black)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.5f)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                            )
                        )
                )
            }

            // Non-overlapping 3-zone foreground chrome: Top bar / Middle placeholder / Bottom controls
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top row: Mode badge + Active dot + Crop/Clear buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.56f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (isDarkSlot) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                contentDescription = null,
                                tint = if (isDarkSlot) Color(0xFF9BB1FF) else Color(0xFFF5B971),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isDarkSlot) "Dark" else "Light",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (isActiveTheme) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF5CE08B))
                                )
                            }
                        }
                    }

                    if (slot.isConfigured) {
                        IconButton(
                            onClick = onClearSlot,
                            modifier = Modifier.size(32.dp),
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = Color.Black.copy(alpha = 0.56f),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear ${mode.name} video slot",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Middle placeholder strictly bounded between Top bar and Bottom controls
                if (!canShowPreview) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(if (slot.isConfigured) 40.dp else 50.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayCircle,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(if (slot.isConfigured) 22.dp else 28.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(if (slot.isConfigured) 6.dp else 10.dp))
                        Text(
                            text = if (isDarkSlot) "Dark Video" else "Light Video",
                            style = if (slot.isConfigured) {
                                MaterialTheme.typography.titleSmall
                            } else {
                                MaterialTheme.typography.titleMedium
                            },
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (slot.isConfigured) {
                                "Preview unavailable\nTap to change"
                            } else {
                                "Tap for gallery\nor browse below"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                // Bottom area: Video metadata + recommendation badge + split Select Video / Folder dropdown
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val summary = slot.metadataSummary
                    if (!summary.isNullOrBlank()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Black.copy(alpha = 0.60f)
                            ) {
                                Text(
                                    text = summary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                            if (slot.exceedsRecommendedLimits) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xCC5A3D16)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.WarningAmber,
                                            contentDescription = "Exceeds 30s or 1080p",
                                            tint = Color(0xFFF5B971),
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = if (slot.exceedsDurationLimit) ">30s" else ">1080p",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFFFE5C7),
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        val splitShape = RoundedCornerShape(14.dp)
                        Surface(
                            shape = splitShape,
                            color = Color.Black.copy(alpha = 0.58f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(splitShape)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            if (slot.isFolderMode) {
                                                onPickVideoFolder()
                                            } else {
                                                onSelectVideoFile()
                                            }
                                        }
                                        .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (slot.isFolderMode) {
                                            Icons.Rounded.FolderOpen
                                        } else {
                                            Icons.Rounded.VideoFile
                                        },
                                        contentDescription = if (slot.isFolderMode) {
                                            "Select Folder"
                                        } else {
                                            "Select Video"
                                        },
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (slot.isFolderMode) "Select Folder" else "Select Video",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(20.dp)
                                        .background(Color.White.copy(alpha = 0.24f))
                                )

                                Box(
                                    modifier = Modifier
                                        .clickable { selectorMenuExpanded = true }
                                        .padding(horizontal = 7.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Choose video source",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        DropdownMenu(
                            expanded = selectorMenuExpanded,
                            onDismissRequest = { selectorMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Select Video") },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Rounded.VideoFile, contentDescription = null)
                                },
                                trailingIcon = {
                                    if (!slot.isFolderMode) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                },
                                onClick = {
                                    selectorMenuExpanded = false
                                    onSelectVideoFile()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Select Folder") },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Rounded.FolderOpen, contentDescription = null)
                                },
                                trailingIcon = {
                                    if (slot.isFolderMode) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                },
                                onClick = {
                                    selectorMenuExpanded = false
                                    onPickVideoFolder()
                                }
                            )
                        }
                    }

                    if (slot.isFolderMode) {
                        IconButton(
                            onClick = onShuffleFolder,
                            modifier = Modifier.size(34.dp),
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = accentColor,
                                contentColor = Color.Black
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle folder video",
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun SlotLoopingVideoPreview(
    videoUri: String,
    slot: VideoSlotConfig,
    previewStartMs: Long,
    previewEndMs: Long,
    isPlaying: Boolean,
    onFirstFrameRendered: () -> Unit,
    onPlaybackError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var videoWidth by remember(videoUri) { mutableIntStateOf((slot.width ?: 1080).coerceAtLeast(1)) }
    var videoHeight by remember(videoUri) { mutableIntStateOf((slot.height ?: 1920).coerceAtLeast(1)) }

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

    LaunchedEffect(player, videoUri, previewStartMs, previewEndMs) {
        val mediaItem = buildClippedMediaItem(
            videoUri = videoUri,
            trimStartMs = previewStartMs,
            trimEndMs = previewEndMs
        )
        player.setMediaItem(mediaItem)
        player.prepare()
    }

    LaunchedEffect(player, isPlaying) {
        player.playWhenReady = isPlaying
        if (!isPlaying) {
            player.pause()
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

            override fun onRenderedFirstFrame() {
                onFirstFrameRendered()
            }

            override fun onPlayerError(error: PlaybackException) {
                onPlaybackError()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    key(player) {
        TransformedVideoSurfaceView(
            player = player,
            videoWidth = videoWidth,
            videoHeight = videoHeight,
            scalingMode = VideoScalingMode.FILL,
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
            modifier = modifier
        )
    }
}

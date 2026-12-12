package com.duskwall.app.ui.components

import android.net.Uri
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.duskwall.app.domain.model.StaticCropPreset
import com.duskwall.app.domain.model.StaticImageEdit
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.WallpaperSlotConfig
import com.duskwall.app.wallpaper.WallpaperEngine
import java.util.Locale
import kotlin.math.roundToInt

private enum class StaticEditorTab(val label: String) {
    TRANSFORM("Crop & Rotate"),
    ADJUST("Tone & Blur")
}

@Composable
fun StaticImageEditorDialog(
    mode: ThemeMode,
    slot: WallpaperSlotConfig,
    dimmingPercent: Float,
    bottomInsetPadding: Dp = 0.dp,
    onSave: (StaticImageEdit) -> Unit,
    onDismiss: () -> Unit
) {
    val imageUri = slot.imageUri ?: return
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val screenAspect = remember(config) {
        (config.screenWidthDp.toFloat() / config.screenHeightDp.toFloat().coerceAtLeast(1f))
            .coerceIn(0.42f, 0.72f)
    }

    val initial = remember(imageUri, slot.edit) { slot.edit.clamped() }
    var cropPreset by remember(imageUri) { mutableStateOf(initial.cropPreset) }
    var cropScale by remember(imageUri) { mutableFloatStateOf(initial.cropScale) }
    var cropOffsetX by remember(imageUri) { mutableFloatStateOf(initial.cropOffsetX) }
    var cropOffsetY by remember(imageUri) { mutableFloatStateOf(initial.cropOffsetY) }
    var rotationDegrees by remember(imageUri) { mutableIntStateOf(initial.normalizedRotation) }
    var flipHorizontal by remember(imageUri) { mutableStateOf(initial.flipHorizontal) }
    var flipVertical by remember(imageUri) { mutableStateOf(initial.flipVertical) }
    var brightness by remember(imageUri) { mutableFloatStateOf(initial.brightness) }
    var contrast by remember(imageUri) { mutableFloatStateOf(initial.contrast) }
    var saturation by remember(imageUri) { mutableFloatStateOf(initial.saturation) }
    var blurRadius by remember(imageUri) { mutableFloatStateOf(initial.blurRadius) }

    var activeTab by remember { mutableStateOf(StaticEditorTab.TRANSFORM) }
    var sourceW by remember(imageUri) { mutableIntStateOf(1080) }
    var sourceH by remember(imageUri) { mutableIntStateOf(1920) }

    val currentEdit = StaticImageEdit(
        cropPreset = cropPreset,
        cropScale = cropScale,
        cropOffsetX = cropOffsetX,
        cropOffsetY = cropOffsetY,
        rotationDegrees = rotationDegrees,
        flipHorizontal = flipHorizontal,
        flipVertical = flipVertical,
        brightness = brightness,
        contrast = contrast,
        saturation = saturation,
        blurRadius = blurRadius
    ).clamped()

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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close static editor",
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
                            text = if (mode == ThemeMode.DARK) "Dark Editor" else "Light Editor",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Button(
                    onClick = { onSave(currentEdit) },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Save")
                }
            }

            // Interactive Screen-Frame Guide Preview Canvas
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
                        .clip(frameShape),
                    shape = frameShape,
                    color = Color.Black,
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.45f))
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds()
                            .pointerInput(cropPreset, sourceW, sourceH, rotationDegrees) {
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
                                    val nextScale = (cropScale * zoom).coerceIn(
                                        minScale,
                                        StaticImageEdit.MAX_CROP_SCALE
                                    )
                                    val (maxPanX, maxPanY) = computeStaticMaxPan(
                                        frameW = frameW,
                                        frameH = frameH,
                                        sourceW = sourceW,
                                        sourceH = sourceH,
                                        preset = cropPreset,
                                        rotationDegrees = rotationDegrees,
                                        cropScale = nextScale
                                    )
                                    val deltaX = pan.x / (frameW / 2f).coerceAtLeast(1f)
                                    val deltaY = pan.y / (frameH / 2f).coerceAtLeast(1f)
                                    cropScale = nextScale
                                    cropOffsetX = (cropOffsetX + deltaX).coerceIn(-maxPanX, maxPanX)
                                    cropOffsetY = (cropOffsetY + deltaY).coerceIn(-maxPanY, maxPanY)
                                }
                            }
                    ) {
                        val density = LocalDensity.current
                        val viewW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                        val viewH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                        val (frameW, frameH) = WallpaperEngine.computeStaticFrameSize(
                            preset = cropPreset,
                            width = viewW,
                            height = viewH
                        )
                        val rot = StaticImageEdit.normalizeRotationDegrees(rotationDegrees)
                        val effW = if (rot == 90 || rot == 270) sourceH.toFloat() else sourceW.toFloat()
                        val effH = if (rot == 90 || rot == 270) sourceW.toFloat() else sourceH.toFloat()
                        val baseScale = WallpaperEngine.computeBaseScale(
                            preset = cropPreset,
                            frameWidth = frameW,
                            frameHeight = frameH,
                            effectiveWidth = effW,
                            effectiveHeight = effH
                        )
                        val totalScale = baseScale * cropScale
                        val imageWidthDp = with(density) { (sourceW * totalScale).toDp() }
                        val imageHeightDp = with(density) { (sourceH * totalScale).toDp() }
                        val frameWidthDp = with(density) { frameW.toDp() }
                        val frameHeightDp = with(density) { frameH.toDp() }

                        val colorMatrixValues = remember(brightness, contrast, saturation) {
                            WallpaperEngine.buildToneColorMatrixValues(
                                brightness = brightness,
                                contrast = contrast,
                                saturation = saturation
                            )
                        }

                        // Clipped frame viewport
                        Box(
                            modifier = Modifier
                                .requiredSize(frameWidthDp, frameHeightDp)
                                .align(Alignment.Center)
                                .clipToBounds(),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(Uri.parse(imageUri))
                                    .allowHardware(false)
                                    .build(),
                                contentDescription = "Static wallpaper edit preview",
                                contentScale = ContentScale.FillBounds,
                                colorFilter = ColorFilter.colorMatrix(ColorMatrix(colorMatrixValues)),
                                onSuccess = { success ->
                                    val drawable = success.result.image
                                    if (drawable.width > 0 && drawable.height > 0) {
                                        sourceW = drawable.width
                                        sourceH = drawable.height
                                    }
                                },
                                modifier = Modifier
                                    .requiredSize(imageWidthDp, imageHeightDp)
                                    .graphicsLayer {
                                        rotationZ = rot.toFloat()
                                        scaleX = if (flipHorizontal) -1f else 1f
                                        scaleY = if (flipVertical) -1f else 1f
                                        translationX = cropOffsetX * (frameW / 2f)
                                        translationY = cropOffsetY * (frameH / 2f)
                                    }
                                    .then(
                                        if (blurRadius > 0.25f) {
                                            Modifier.blur(blurRadius.dp)
                                        } else {
                                            Modifier
                                        }
                                    )
                            )
                        }

                        if (mode == ThemeMode.DARK && dimmingPercent > 0.005f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = dimmingPercent.coerceIn(0f, 0.60f)))
                            )
                        }

                        // Screen guide grid & optional aspect frame border
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val left = (size.width - frameW) / 2f
                            val top = (size.height - frameH) / 2f
                            val thirdW = frameW / 3f
                            val thirdH = frameH / 3f
                            val lineColor = Color.White.copy(alpha = 0.18f)
                            drawLine(
                                lineColor,
                                Offset(left + thirdW, top),
                                Offset(left + thirdW, top + frameH),
                                1.dp.toPx()
                            )
                            drawLine(
                                lineColor,
                                Offset(left + thirdW * 2f, top),
                                Offset(left + thirdW * 2f, top + frameH),
                                1.dp.toPx()
                            )
                            drawLine(
                                lineColor,
                                Offset(left, top + thirdH),
                                Offset(left + frameW, top + thirdH),
                                1.dp.toPx()
                            )
                            drawLine(
                                lineColor,
                                Offset(left, top + thirdH * 2f),
                                Offset(left + frameW, top + thirdH * 2f),
                                1.dp.toPx()
                            )
                            if (cropPreset == StaticCropPreset.RATIO_9_16 ||
                                cropPreset == StaticCropPreset.RATIO_16_9
                            ) {
                                drawRect(
                                    color = Color.White.copy(alpha = 0.65f),
                                    topLeft = Offset(left, top),
                                    size = Size(frameW, frameH),
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx())
                                )
                            }
                        }

                        // Zoom + transform status pill
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.62f),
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
                                val badges = buildList {
                                    add(cropPreset.label)
                                    add(String.format(Locale.US, "%.2fx", cropScale))
                                    if (rot != 0) add("${rot}°")
                                    if (flipHorizontal) add("Flip H")
                                    if (flipVertical) add("Flip V")
                                    if (blurRadius > 0.25f) add("Blur ${blurRadius.roundToInt()}")
                                }
                                Text(
                                    text = badges.joinToString(" • "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Control Panel
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF171920),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                            StaticEditorTab.entries.forEachIndexed { index, tab ->
                                SegmentedButton(
                                    selected = activeTab == tab,
                                    onClick = { activeTab = tab },
                                    colors = SegmentedButtonDefaults.colors(
                                        activeContainerColor = Color(0xFF3949AB),
                                        activeContentColor = Color.White,
                                        inactiveContainerColor = Color.White.copy(alpha = 0.06f),
                                        inactiveContentColor = Color.White.copy(alpha = 0.8f),
                                        activeBorderColor = Color(0xFF9BB1FF),
                                        inactiveBorderColor = Color.White.copy(alpha = 0.16f)
                                    ),
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = StaticEditorTab.entries.size
                                    ),
                                    icon = {
                                        Icon(
                                            imageVector = if (tab == StaticEditorTab.TRANSFORM) {
                                                Icons.Rounded.Crop
                                            } else {
                                                Icons.Rounded.Tune
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                ) {
                                    Text(tab.label, maxLines = 1)
                                }
                            }
                        }

                        TextButton(
                            onClick = {
                                cropPreset = StaticCropPreset.FILL_CROP
                                cropScale = 1f
                                cropOffsetX = 0f
                                cropOffsetY = 0f
                                rotationDegrees = 0
                                flipHorizontal = false
                                flipVertical = false
                                brightness = 0f
                                contrast = 1f
                                saturation = 1f
                                blurRadius = 0f
                            },
                            enabled = currentEdit.hasCustomEdits,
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

                    if (activeTab == StaticEditorTab.TRANSFORM) {
                        // Aspect-Ratio Presets
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            items(StaticCropPreset.entries) { preset ->
                                FilterChip(
                                    selected = cropPreset == preset,
                                    onClick = {
                                        cropPreset = preset
                                        cropScale = 1f
                                        cropOffsetX = 0f
                                        cropOffsetY = 0f
                                    },
                                    label = { Text(preset.label) },
                                    colors = editorChipColors(),
                                    border = editorChipBorder(selected = cropPreset == preset),
                                    shape = RoundedCornerShape(14.dp)
                                )
                            }
                        }

                        // Rotate & Flip controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    rotationDegrees = (rotationDegrees + 90) % 360
                                    cropOffsetX = 0f
                                    cropOffsetY = 0f
                                },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (rotationDegrees != 0) {
                                        Color(0xFF3949AB)
                                    } else {
                                        Color.White.copy(alpha = 0.14f)
                                    },
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                                    contentDescription = "Rotate 90 degrees",
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("${rotationDegrees}°")
                            }

                            FilterChip(
                                selected = flipHorizontal,
                                onClick = { flipHorizontal = !flipHorizontal },
                                label = { Text("Flip H") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Flip,
                                        contentDescription = "Flip Horizontal",
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = editorChipColors(),
                                border = editorChipBorder(selected = flipHorizontal),
                                shape = RoundedCornerShape(14.dp)
                            )

                            FilterChip(
                                selected = flipVertical,
                                onClick = { flipVertical = !flipVertical },
                                label = { Text("Flip V") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapVert,
                                        contentDescription = "Flip Vertical",
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = editorChipColors(),
                                border = editorChipBorder(selected = flipVertical),
                                shape = RoundedCornerShape(14.dp)
                            )
                        }
                    } else {
                        // Tone & Blur Adjustments
                        EditorSliderRow(
                            icon = Icons.Rounded.Brightness6,
                            label = "Brightness",
                            valueText = "${if (brightness >= 0f) "+" else ""}${(brightness * 100).roundToInt()}%",
                            value = brightness,
                            valueRange = StaticImageEdit.MIN_BRIGHTNESS..StaticImageEdit.MAX_BRIGHTNESS,
                            onValueChange = { brightness = it }
                        )
                        EditorSliderRow(
                            icon = Icons.Rounded.Contrast,
                            label = "Contrast",
                            valueText = "${(contrast * 100).roundToInt()}%",
                            value = contrast,
                            valueRange = StaticImageEdit.MIN_CONTRAST..StaticImageEdit.MAX_CONTRAST,
                            onValueChange = { contrast = it }
                        )
                        EditorSliderRow(
                            icon = Icons.Rounded.Palette,
                            label = "Saturation",
                            valueText = "${(saturation * 100).roundToInt()}%",
                            value = saturation,
                            valueRange = StaticImageEdit.MIN_SATURATION..StaticImageEdit.MAX_SATURATION,
                            onValueChange = { saturation = it }
                        )
                        EditorSliderRow(
                            icon = Icons.Rounded.BlurOn,
                            label = "Background Blur",
                            valueText = "${blurRadius.roundToInt()}px",
                            value = blurRadius,
                            valueRange = 0f..StaticImageEdit.MAX_BLUR_RADIUS,
                            onValueChange = { blurRadius = it }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorSliderRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color(0xFF9BB1FF),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF9BB1FF)
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.height(30.dp),
            colors = SliderDefaults.colors(
                thumbColor = Color(0xFF9BB1FF),
                activeTrackColor = Color(0xFF6B85FF),
                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
            )
        )
    }
}

@Composable
private fun editorChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = Color.White.copy(alpha = 0.10f),
    labelColor = Color.White,
    iconColor = Color.White,
    selectedContainerColor = Color(0xFF3949AB),
    selectedLabelColor = Color.White,
    selectedLeadingIconColor = Color.White
)

@Composable
private fun editorChipBorder(selected: Boolean) = FilterChipDefaults.filterChipBorder(
    enabled = true,
    selected = selected,
    borderColor = Color.White.copy(alpha = 0.22f),
    selectedBorderColor = Color(0xFF9BB1FF)
)

private fun computeStaticMaxPan(
    frameW: Float,
    frameH: Float,
    sourceW: Int,
    sourceH: Int,
    preset: StaticCropPreset,
    rotationDegrees: Int,
    cropScale: Float
): Pair<Float, Float> {
    if (frameW <= 0f || frameH <= 0f || sourceW <= 0 || sourceH <= 0) {
        return 0.6f to 0.6f
    }
    val rot = StaticImageEdit.normalizeRotationDegrees(rotationDegrees)
    val effW = if (rot == 90 || rot == 270) sourceH.toFloat() else sourceW.toFloat()
    val effH = if (rot == 90 || rot == 270) sourceW.toFloat() else sourceH.toFloat()
    val baseScale = WallpaperEngine.computeBaseScale(
        preset = preset,
        frameWidth = frameW,
        frameHeight = frameH,
        effectiveWidth = effW,
        effectiveHeight = effH
    )
    val minFree = if (preset == StaticCropPreset.FREE || preset == StaticCropPreset.SCREEN_FIT) 0.55f else 0f
    val maxPanX = ((effW * baseScale * cropScale) / frameW - 1f).coerceAtLeast(minFree)
    val maxPanY = ((effH * baseScale * cropScale) / frameH - 1f).coerceAtLeast(minFree)
    return maxPanX to maxPanY
}

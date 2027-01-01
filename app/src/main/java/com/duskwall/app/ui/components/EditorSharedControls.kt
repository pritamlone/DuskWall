package com.duskwall.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.duskwall.app.domain.model.StaticCropPreset
import com.duskwall.app.domain.model.StaticImageEdit
import com.duskwall.app.domain.model.VideoBlurStyle
import kotlin.math.roundToInt

/**
 * Full-width 5-preset row ("Fit", "Fill", "Free", "9:16", "16:9") that scales cleanly
 * without overflowing narrow phone viewports.
 */
@Composable
fun CropPresetSelectorRow(
    selectedPreset: StaticCropPreset,
    onSelectPreset: (StaticCropPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StaticCropPreset.entries.forEach { preset ->
            val selected = selectedPreset == preset
            Surface(
                onClick = { onSelectPreset(preset) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) Color(0xFF3949AB) else Color.White.copy(alpha = 0.10f),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) Color(0xFF9BB1FF) else Color.White.copy(alpha = 0.22f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 36.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun OrientationControlRow(
    rotationDegrees: Int,
    flipHorizontal: Boolean,
    flipVertical: Boolean,
    onRotate: () -> Unit,
    onToggleFlipHorizontal: () -> Unit,
    onToggleFlipVertical: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilledTonalButton(
            onClick = onRotate,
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
            onClick = onToggleFlipHorizontal,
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
            onClick = onToggleFlipVertical,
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
}

@Composable
fun ToneAndBlurControlPanel(
    brightness: Float,
    contrast: Float,
    saturation: Float,
    blurRadius: Float,
    onBrightnessChange: (Float) -> Unit,
    onContrastChange: (Float) -> Unit,
    onSaturationChange: (Float) -> Unit,
    onBlurRadiusChange: (Float) -> Unit,
    blurStyle: VideoBlurStyle? = null,
    onBlurStyleChange: ((VideoBlurStyle) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        EditorSliderRow(
            icon = Icons.Rounded.Brightness6,
            label = "Brightness",
            valueText = "${if (brightness >= 0f) "+" else ""}${(brightness * 100).roundToInt()}%",
            value = brightness,
            valueRange = StaticImageEdit.MIN_BRIGHTNESS..StaticImageEdit.MAX_BRIGHTNESS,
            onValueChange = onBrightnessChange
        )
        EditorSliderRow(
            icon = Icons.Rounded.Contrast,
            label = "Contrast",
            valueText = "${(contrast * 100).roundToInt()}%",
            value = contrast,
            valueRange = StaticImageEdit.MIN_CONTRAST..StaticImageEdit.MAX_CONTRAST,
            onValueChange = onContrastChange
        )
        EditorSliderRow(
            icon = Icons.Rounded.Palette,
            label = "Saturation",
            valueText = "${(saturation * 100).roundToInt()}%",
            value = saturation,
            valueRange = StaticImageEdit.MIN_SATURATION..StaticImageEdit.MAX_SATURATION,
            onValueChange = onSaturationChange
        )
        EditorSliderRow(
            icon = Icons.Rounded.BlurOn,
            label = "Background Blur",
            valueText = "${blurRadius.roundToInt()}px",
            value = blurRadius,
            valueRange = 0f..StaticImageEdit.MAX_BLUR_RADIUS,
            onValueChange = onBlurRadiusChange
        )
        if (blurStyle != null && onBlurStyleChange != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VideoBlurStyle.entries.forEach { style ->
                    val selected = blurStyle == style
                    Surface(
                        onClick = { onBlurStyleChange(style) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) Color(0xFF3949AB) else Color.White.copy(alpha = 0.10f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) Color(0xFF9BB1FF) else Color.White.copy(alpha = 0.22f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 36.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .wrapContentHeight()
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorSliderRow(
    icon: ImageVector,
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
            modifier = Modifier.heightIn(min = 36.dp),
            colors = SliderDefaults.colors(
                thumbColor = Color(0xFF9BB1FF),
                activeTrackColor = Color(0xFF6B85FF),
                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
            )
        )
    }
}

@Composable
fun editorChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = Color.White.copy(alpha = 0.10f),
    labelColor = Color.White,
    iconColor = Color.White,
    selectedContainerColor = Color(0xFF3949AB),
    selectedLabelColor = Color.White,
    selectedLeadingIconColor = Color.White
)

@Composable
fun editorChipBorder(selected: Boolean) = FilterChipDefaults.filterChipBorder(
    enabled = true,
    selected = selected,
    borderColor = Color.White.copy(alpha = 0.22f),
    selectedBorderColor = Color(0xFF9BB1FF)
)

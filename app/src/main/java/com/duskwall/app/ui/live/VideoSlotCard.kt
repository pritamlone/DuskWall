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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Crop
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.VideoSlotConfig

@Composable
fun VideoSlotCard(
    mode: ThemeMode,
    slot: VideoSlotConfig,
    isActiveTheme: Boolean,
    dimmingOverlayAlpha: Float,
    onPickGalleryVideo: () -> Unit,
    onSelectVideoFile: () -> Unit,
    onPickVideoFolder: () -> Unit,
    onShuffleFolder: () -> Unit,
    onEditTrimCrop: () -> Unit,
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
            val thumbUri = slot.thumbnailUri
            if (!thumbUri.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(Uri.parse(thumbUri))
                        .crossfade(true)
                        .allowHardware(false)
                        .build(),
                    contentDescription = "${mode.name} video wallpaper preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                val animatedDimAlpha by animateFloatAsState(
                    targetValue = if (isDarkSlot) dimmingOverlayAlpha.coerceIn(0f, 0.60f) else 0f,
                    animationSpec = tween(durationMillis = 160),
                    label = "videoCardDimmingAlpha"
                )
                if (animatedDimAlpha > 0.005f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = animatedDimAlpha))
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(118.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                            )
                        )
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PlayCircle,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (isDarkSlot) "Dark Video" else "Light Video",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tap for gallery\nor browse below",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Top row: Mode badge + Active dot + Clear button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
                    .align(Alignment.TopCenter),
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
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!slot.videoUri.isNullOrBlank()) {
                            IconButton(
                                onClick = onEditTrimCrop,
                                modifier = Modifier.size(32.dp),
                                colors = IconButtonDefaults.iconButtonColors(
                                    containerColor = if (slot.hasCustomTransform) {
                                        accentColor
                                    } else {
                                        Color.Black.copy(alpha = 0.56f)
                                    },
                                    contentColor = if (slot.hasCustomTransform) {
                                        Color.Black
                                    } else {
                                        Color.White
                                    }
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Crop,
                                    contentDescription = "Trim and crop ${mode.name} video",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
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
            }

            // Bottom area: Video metadata + recommendation badge + split Select Video / Folder dropdown
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
                    .align(Alignment.BottomCenter),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val summary = slot.metadataSummary
                if (!summary.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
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
                                        fontSize = 10.sp,
                                        color = Color(0xFFFFE5C7),
                                        fontWeight = FontWeight.Medium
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

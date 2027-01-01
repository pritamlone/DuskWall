package com.duskwall.app.ui.components

import android.content.Intent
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
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Shuffle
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.WallpaperSlotConfig

@Composable
fun WallpaperSlotCard(
    mode: ThemeMode,
    slot: WallpaperSlotConfig,
    isActiveTheme: Boolean,
    dimmingOverlayAlpha: Float,
    onPickImage: () -> Unit,
    onSelectImageFile: () -> Unit,
    onPickFolder: () -> Unit,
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
            .clickable(onClick = onPickImage),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = borderStroke,
        tonalElevation = 2.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val previewUri = slot.imageUri
            if (!previewUri.isNullOrBlank()) {
                val imageRequest = remember(previewUri, mode) {
                    ImageRequest.Builder(context)
                        .data(Uri.parse(previewUri))
                        .memoryCacheKey("slot_${mode.name}_$previewUri")
                        .crossfade(false)
                        .allowHardware(false)
                        .build()
                }
                AsyncImage(
                    model = imageRequest,
                    contentDescription = "${mode.name} wallpaper preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                val animatedDimAlpha by animateFloatAsState(
                    targetValue = if (isDarkSlot) dimmingOverlayAlpha.coerceIn(0f, 0.60f) else 0f,
                    animationSpec = tween(durationMillis = 150),
                    label = "cardDimmingAlpha"
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = animatedDimAlpha }
                        .background(Color.Black)
                )

                // Subtle bottom scrim for legibility
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.5f)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                            )
                        )
                )
            } else {
                // Empty state prompt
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
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (isDarkSlot) "Pick Dark" else "Pick Light",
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

            // Top row: Mode badge + Active indicator + Clear button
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
                            contentDescription = "Clear ${mode.name} slot",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Bottom row: Attribution (if Unsplash) + Split Select Image/Folder dropdown + Shuffle
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
                    .align(Alignment.BottomCenter),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!slot.photographerName.isNullOrBlank()) {
                    val hasImage = !previewUri.isNullOrBlank()
                    val textColor = if (hasImage) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    Text(
                        text = "Photo by ${slot.photographerName} on Unsplash",
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(enabled = !slot.photographerUrl.isNullOrBlank()) {
                            slot.photographerUrl?.let { url ->
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            }
                        }
                    )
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
                                // Primary action: Select Image (default) or Select Folder when active
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            if (slot.isFolderMode) {
                                                onPickFolder()
                                            } else {
                                                onSelectImageFile()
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
                                            Icons.Rounded.Image
                                        },
                                        contentDescription = if (slot.isFolderMode) {
                                            "Select Folder"
                                        } else {
                                            "Select Image"
                                        },
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (slot.isFolderMode) "Select Folder" else "Select Image",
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
                                        contentDescription = "Choose source type",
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
                                text = { Text("Select Image") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Image,
                                        contentDescription = null
                                    )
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
                                    onSelectImageFile()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Select Folder") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.FolderOpen,
                                        contentDescription = null
                                    )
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
                                    onPickFolder()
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
                                contentDescription = "Shuffle folder wallpaper",
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

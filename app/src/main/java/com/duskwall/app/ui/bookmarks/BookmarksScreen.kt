package com.duskwall.app.ui.bookmarks

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.duskwall.app.domain.model.LocalMediaType
import com.duskwall.app.domain.model.LocalWallpaper
import com.duskwall.app.domain.model.SavedUnsplashWallpaper
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.UnsplashPhoto
import com.duskwall.app.ui.components.UnsplashPhotoDetailSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(
    uiState: SavedUiState,
    isUnsplashAvailable: Boolean,
    onSelectSection: (SavedSection) -> Unit,
    onToggleLocalFavoritesFilter: () -> Unit,
    onToggleUnsplashFavoritesFilter: () -> Unit,
    onToggleLocalFavorite: (LocalWallpaper) -> Unit,
    onRemoveLocal: (LocalWallpaper) -> Unit,
    onApplyLocal: (LocalWallpaper, ThemeMode) -> Unit,
    onToggleUnsplashFavorite: (SavedUnsplashWallpaper) -> Unit,
    onRemoveUnsplash: (UnsplashPhoto) -> Unit,
    onApplyUnsplash: (UnsplashPhoto, ThemeMode) -> Unit,
    onSelectUnsplashDetail: (SavedUnsplashWallpaper?) -> Unit,
    onStatusShown: () -> Unit,
    modifier: Modifier = Modifier,
    localGridState: LazyGridState = rememberLazyGridState(),
    unsplashGridState: LazyGridState = rememberLazyGridState()
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val effectiveSection = if (isUnsplashAvailable) uiState.selectedSection else SavedSection.LOCAL

    LaunchedEffect(isUnsplashAvailable, uiState.selectedSection) {
        if (!isUnsplashAvailable && uiState.selectedSection != SavedSection.LOCAL) {
            onSelectUnsplashDetail(null)
            onSelectSection(SavedSection.LOCAL)
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onStatusShown()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
        ),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Saved",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (isUnsplashAvailable) {
                                "${uiState.localWallpapers.size} local • ${uiState.unsplashWallpapers.size} Unsplash"
                            } else {
                                "${uiState.localWallpapers.size} local"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isUnsplashAvailable) {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    SavedSection.entries.forEachIndexed { index, section ->
                        SegmentedButton(
                            selected = effectiveSection == section,
                            onClick = { onSelectSection(section) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = SavedSection.entries.size
                            ),
                            icon = {
                                Icon(
                                    imageVector = if (section == SavedSection.LOCAL) {
                                        Icons.Rounded.Folder
                                    } else {
                                        Icons.Rounded.PhotoLibrary
                                    },
                                    contentDescription = null
                                )
                            }
                        ) {
                            Text(section.label)
                        }
                    }
                }
            }

            if (uiState.isApplying) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            Crossfade(
                targetState = effectiveSection,
                animationSpec = tween(durationMillis = 150),
                label = "savedSectionCrossfade",
                modifier = Modifier.fillMaxSize()
            ) { section ->
                when (section) {
                    SavedSection.LOCAL -> {
                        val favoritesCount = remember(uiState.localWallpapers) {
                            uiState.localWallpapers.count { it.isFavorite }
                        }
                        val displayed = remember(uiState.localWallpapers, uiState.localFavoritesOnly) {
                            if (uiState.localFavoritesOnly) {
                                uiState.localWallpapers.filter { it.isFavorite }
                            } else {
                                uiState.localWallpapers
                            }
                        }
                        SavedSectionContent(
                            favoritesCount = favoritesCount,
                            favoritesExpanded = uiState.localFavoritesOnly,
                            onToggleFavorites = onToggleLocalFavoritesFilter,
                            isEmpty = displayed.isEmpty(),
                            emptyMessage = if (uiState.localFavoritesOnly) {
                                "No favorite local wallpapers yet.\nTap the star on any item to favorite it."
                            } else {
                                "No local wallpapers yet.\nPick images from Gallery or Select Image in Static to build your history."
                            }
                        ) {
                            LazyVerticalGrid(
                                state = localGridState,
                                columns = GridCells.Fixed(2),
                                contentPadding = PaddingValues(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(
                                    items = displayed,
                                    key = { it.uri },
                                    contentType = { it.mediaType.name }
                                ) { item ->
                                    val isVideo = item.mediaType == LocalMediaType.VIDEO
                                    val rawModel = if (isVideo && !item.thumbnailUri.isNullOrBlank()) {
                                        item.thumbnailUri
                                    } else {
                                        item.uri
                                    }
                                    val previewModel = remember(rawModel) { Uri.parse(rawModel) }
                                    val coverCacheKey = remember(item.uri, item.thumbnailUri, item.mediaType) {
                                        "local_cover_${item.mediaType.name}_$rawModel"
                                    }
                                    val videoBadge = if (isVideo) {
                                        val sec = item.durationMs?.let { ((it + 500L) / 1000L).coerceAtLeast(1L) }
                                        if (sec != null) "Video • ${sec}s" else "Video"
                                    } else {
                                        null
                                    }
                                    SavedWallpaperCard(
                                        imageData = previewModel,
                                        memoryCacheKey = coverCacheKey,
                                        label = item.displayName ?: if (isVideo) "Local Video" else "Local Wallpaper",
                                        labelUrl = null,
                                        badgeText = videoBadge,
                                        isFavorite = item.isFavorite,
                                        isApplying = uiState.isApplying,
                                        onCardClick = null,
                                        onToggleFavorite = { onToggleLocalFavorite(item) },
                                        onRemove = { onRemoveLocal(item) },
                                        onSetLight = { onApplyLocal(item, ThemeMode.LIGHT) },
                                        onSetDark = { onApplyLocal(item, ThemeMode.DARK) },
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = tween(140),
                                            fadeOutSpec = tween(120),
                                            placementSpec = tween(150)
                                        )
                                    )
                                }
                            }
                        }
                    }

                    SavedSection.UNSPLASH -> {
                        val favoritesCount = remember(uiState.unsplashWallpapers) {
                            uiState.unsplashWallpapers.count { it.isFavorite }
                        }
                        val displayed = remember(uiState.unsplashWallpapers, uiState.unsplashFavoritesOnly) {
                            if (uiState.unsplashFavoritesOnly) {
                                uiState.unsplashWallpapers.filter { it.isFavorite }
                            } else {
                                uiState.unsplashWallpapers
                            }
                        }
                        SavedSectionContent(
                            favoritesCount = favoritesCount,
                            favoritesExpanded = uiState.unsplashFavoritesOnly,
                            onToggleFavorites = onToggleUnsplashFavoritesFilter,
                            isEmpty = displayed.isEmpty(),
                            emptyMessage = if (uiState.unsplashFavoritesOnly) {
                                "No favorite Unsplash wallpapers yet.\nTap the star on any saved photo to favorite it."
                            } else {
                                "No saved Unsplash wallpapers yet.\nBookmark favorites in Discover for quick Light & Dark pairing."
                            }
                        ) {
                            LazyVerticalGrid(
                                state = unsplashGridState,
                                columns = GridCells.Fixed(2),
                                contentPadding = PaddingValues(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(
                                    items = displayed,
                                    key = { it.photo.id },
                                    contentType = { "saved_unsplash_card" }
                                ) { item ->
                                    SavedWallpaperCard(
                                        imageData = item.photo.thumbUrl,
                                        memoryCacheKey = "cover_${item.photo.id}",
                                        label = item.photo.attributionText,
                                        labelUrl = item.photo.attributionUrlWithUtm,
                                        badgeText = null,
                                        isFavorite = item.isFavorite,
                                        isApplying = uiState.isApplying,
                                        onCardClick = { onSelectUnsplashDetail(item) },
                                        onToggleFavorite = { onToggleUnsplashFavorite(item) },
                                        onRemove = { onRemoveUnsplash(item.photo) },
                                        onSetLight = { onApplyUnsplash(item.photo, ThemeMode.LIGHT) },
                                        onSetDark = { onApplyUnsplash(item.photo, ThemeMode.DARK) },
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = tween(140),
                                            fadeOutSpec = tween(120),
                                            placementSpec = tween(150)
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val selected = uiState.selectedUnsplashDetail
    if (isUnsplashAvailable && selected != null) {
        UnsplashPhotoDetailSheet(
            photo = selected.photo,
            isBookmarked = true,
            isApplying = uiState.isApplying,
            onToggleBookmark = { onRemoveUnsplash(selected.photo) },
            onSetAsLight = { onApplyUnsplash(selected.photo, ThemeMode.LIGHT) },
            onSetAsDark = { onApplyUnsplash(selected.photo, ThemeMode.DARK) },
            onDismiss = { onSelectUnsplashDetail(null) }
        )
    }
}

@Composable
private fun SavedSectionContent(
    favoritesCount: Int,
    favoritesExpanded: Boolean,
    onToggleFavorites: () -> Unit,
    isEmpty: Boolean,
    emptyMessage: String,
    gridContent: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Expandable Favorites pill header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Surface(
                onClick = onToggleFavorites,
                shape = RoundedCornerShape(18.dp),
                color = if (favoritesExpanded) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                border = if (favoritesExpanded) {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                } else {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (favoritesExpanded) {
                                Icons.Rounded.Star
                            } else {
                                Icons.Rounded.StarOutline
                            },
                            contentDescription = null,
                            tint = if (favoritesExpanded) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Favorites ($favoritesCount)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (favoritesExpanded) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }

                    Icon(
                        imageVector = if (favoritesExpanded) {
                            Icons.Rounded.KeyboardArrowUp
                        } else {
                            Icons.Rounded.KeyboardArrowDown
                        },
                        contentDescription = if (favoritesExpanded) "Show all" else "Show favorites only",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(
                visible = favoritesExpanded,
                enter = fadeIn(tween(200)) + expandVertically(tween(220)),
                exit = fadeOut(tween(180)) + shrinkVertically(tween(200))
            ) {
                Text(
                    text = "Showing favorited wallpapers only. Tap again to view all.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(start = 6.dp, top = 6.dp)
                )
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            if (isEmpty) {
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp)
                )
            } else {
                gridContent()
            }
        }
    }
}

@Composable
private fun SavedWallpaperCard(
    imageData: Any,
    memoryCacheKey: String,
    label: String,
    labelUrl: String?,
    badgeText: String?,
    isFavorite: Boolean,
    isApplying: Boolean,
    onCardClick: (() -> Unit)?,
    onToggleFavorite: () -> Unit,
    onRemove: () -> Unit,
    onSetLight: () -> Unit,
    onSetDark: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(22.dp)
    val imageRequest = remember(imageData, memoryCacheKey) {
        ImageRequest.Builder(context)
            .data(imageData)
            .memoryCacheKey(memoryCacheKey)
            .crossfade(false)
            .allowHardware(false)
            .build()
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(0.68f)
            .clip(shape)
            .then(
                if (onCardClick != null) Modifier.clickable(onClick = onCardClick) else Modifier
            ),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = imageRequest,
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Bottom gradient scrim for label & action buttons
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.5f)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.84f))
                        )
                    )
            )

            // Top action buttons: Favorite & Remove
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.52f))
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) Color(0xFFF5B971) else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.52f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove",
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            // Bottom label + Set Light / Set Dark actions
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
                    .align(Alignment.BottomCenter),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.62f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayCircle,
                                contentDescription = null,
                                tint = Color(0xFF9BB1FF),
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (!labelUrl.isNullOrBlank()) {
                        Modifier.clickable {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(labelUrl)))
                            }
                        }
                    } else {
                        Modifier
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = { if (!isApplying) onSetLight() },
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.22f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LightMode,
                                contentDescription = null,
                                tint = Color(0xFFF5B971),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.size(3.dp))
                            Text(
                                text = "Set Light",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        onClick = { if (!isApplying) onSetDark() },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DarkMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.size(3.dp))
                            Text(
                                text = "Set Dark",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimary,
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

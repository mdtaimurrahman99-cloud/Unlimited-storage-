package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.components.MoveToFolderDialog
import com.example.ui.theme.PhotosGreen
import com.example.ui.theme.PhotosYellow
import com.example.ui.utils.FileCategory
import com.example.ui.viewmodel.DisplayFile
import com.example.ui.viewmodel.MemoryHighlight
import com.example.ui.viewmodel.TelefyUiState
import com.example.ui.viewmodel.TelefyViewModel
import java.io.File

private enum class GalleryFilter(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    FAVORITES("Favorites")
}

@Composable
fun GalleryScreen(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    onPickGalleryMedia: () -> Unit,
    onExportFile: (DisplayFile) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val chunksBaseDir = remember(context) { File(context.filesDir, "chunks") }
    var filter by remember { mutableStateOf(GalleryFilter.ALL) }
    var showAddToAlbumDialog by remember { mutableStateOf(false) }

    val filteredTimeline = remember(state.galleryTimeline, filter) {
        state.galleryTimeline.mapValues { (_, list) ->
            when (filter) {
                GalleryFilter.ALL -> list
                GalleryFilter.PHOTOS -> list.filter { it.category == FileCategory.IMAGE }
                GalleryFilter.VIDEOS -> list.filter { it.category == FileCategory.VIDEO }
                GalleryFilter.FAVORITES -> list.filter { it.entity.isStarred }
            }
        }.filterValues { it.isNotEmpty() }
    }

    val allVisibleMedia = remember(filteredTimeline) {
        filteredTimeline.values.flatten()
    }

    val columnsSetting = state.settings.galleryColumns.coerceIn(2, 4)

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Multi-Select Header Bar OR Compact Filter/Density Bar
            if (state.isGalleryMultiSelectActive) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = viewModel::clearGallerySelection) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                        }
                        Text(
                            text = "${state.selectedGalleryIds.size} selected",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (state.selectedGalleryIds.size in 2..4) {
                            IconButton(
                                onClick = {
                                    viewModel.createCollageFromSelected(state.selectedGalleryIds.toList())
                                }
                            ) {
                                Icon(Icons.Rounded.AutoAwesomeMosaic, contentDescription = "Create Collage")
                            }
                        }
                        IconButton(onClick = { showAddToAlbumDialog = true }) {
                            Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Add to Album")
                        }
                        IconButton(onClick = viewModel::favoriteSelectedGallery) {
                            Icon(Icons.Rounded.Favorite, contentDescription = "Favorite")
                        }
                        IconButton(onClick = viewModel::archiveSelectedGallery) {
                            Icon(Icons.Rounded.Archive, contentDescription = "Archive")
                        }
                        IconButton(onClick = viewModel::trashSelectedGallery) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Move to Trash")
                        }
                    }
                }
            }

            if (filteredTimeline.isEmpty() && state.memories.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(88.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(42.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "Ready for your photos",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Tap below to back up photos and videos using Android's private Photo Picker — no broad permissions required.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onPickGalleryMedia,
                            shape = CircleShape,
                            modifier = Modifier.testTag("gallery_backup_button")
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Add photos & videos")
                        }
                    }
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val effectiveColumns = when {
                        maxWidth >= 840.dp -> columnsSetting + 2
                        maxWidth >= 580.dp -> columnsSetting + 1
                        else -> columnsSetting
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(effectiveColumns),
                        contentPadding = PaddingValues(bottom = 112.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                        verticalArrangement = Arrangement.spacedBy(2.5.dp)
                    ) {
                        // Memories / Highlights Carousel (Google Photos iconic top row)
                        if (state.memories.isNotEmpty() && !state.isGalleryMultiSelectActive && filter == GalleryFilter.ALL) {
                            item(span = { GridItemSpan(effectiveColumns) }) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp, bottom = 8.dp)
                                ) {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(state.memories, key = { it.id }) { memory ->
                                            MemoryHighlightCard(
                                                memory = memory,
                                                chunksBaseDir = chunksBaseDir,
                                                onClick = { viewModel.openMemory(memory) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Filter Chips + Grid Density Button
                        item(span = { GridItemSpan(effectiveColumns) }) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    GalleryFilter.entries.forEach { item ->
                                        val selected = filter == item
                                        FilterChip(
                                            selected = selected,
                                            onClick = { filter = item },
                                            shape = CircleShape,
                                            label = {
                                                Text(
                                                    text = item.label,
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        val next = when (columnsSetting) {
                                            2 -> 3
                                            3 -> 4
                                            else -> 2
                                        }
                                        viewModel.setGalleryColumns(next)
                                    },
                                    modifier = Modifier.testTag("gallery_density_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GridView,
                                        contentDescription = "Change grid size ($columnsSetting columns)",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (filteredTimeline.isEmpty()) {
                            item(span = { GridItemSpan(effectiveColumns) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 64.dp, horizontal = 24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No ${filter.label.lowercase()} yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            filteredTimeline.forEach { (dateLabel, itemsInGroup) ->
                                item(span = { GridItemSpan(effectiveColumns) }) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = dateLabel,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${itemsInGroup.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                items(itemsInGroup, key = { "gallery_${it.entity.id}" }) { mediaItem ->
                                    val thumbFile = remember(mediaItem.entity.id) {
                                        if (mediaItem.category == FileCategory.IMAGE && !mediaItem.entity.isSplit) {
                                            File(chunksBaseDir, "${mediaItem.entity.id}/part_000.bin").takeIf { it.exists() }
                                        } else null
                                    }
                                    val isSelected = mediaItem.entity.id in state.selectedGalleryIds
                                    GooglePhotosGridTile(
                                        item = mediaItem,
                                        thumbFile = thumbFile,
                                        isSelectionMode = state.isGalleryMultiSelectActive,
                                        isSelected = isSelected,
                                        onClick = {
                                            if (state.isGalleryMultiSelectActive) {
                                                viewModel.toggleGallerySelection(mediaItem.entity.id)
                                            } else {
                                                viewModel.openPreview(mediaItem, allVisibleMedia)
                                            }
                                        },
                                        onLongClick = {
                                            viewModel.toggleGallerySelection(mediaItem.entity.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Subtle Google Photos Backup FAB
        AnimatedVisibility(
            visible = !state.isGalleryMultiSelectActive,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 16.dp)
        ) {
            Surface(
                onClick = onPickGalleryMedia,
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                shadowElevation = 4.dp,
                modifier = Modifier.testTag("gallery_backup_fab")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = "Back up photos",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Back up",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }

    if (showAddToAlbumDialog) {
        MoveToFolderDialog(
            folders = state.allFolders,
            onDismiss = { showAddToAlbumDialog = false },
            onSelectFolder = { folderId ->
                showAddToAlbumDialog = false
                viewModel.moveSelectedGalleryToFolder(folderId)
            }
        )
    }
}

@Composable
private fun MemoryHighlightCard(
    memory: MemoryHighlight,
    chunksBaseDir: File,
    onClick: () -> Unit
) {
    val coverItem = memory.items.firstOrNull()
    val coverFile = remember(coverItem?.entity?.id) {
        coverItem?.takeIf { it.category == FileCategory.IMAGE && !it.entity.isSplit }?.let {
            File(chunksBaseDir, "${it.entity.id}/part_000.bin").takeIf { f -> f.exists() }
        }
    }

    Box(
        modifier = Modifier
            .width(142.dp)
            .height(188.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .testTag("memory_card_${memory.id}")
    ) {
        if (coverFile != null) {
            AsyncImage(
                model = coverFile,
                contentDescription = memory.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.secondaryContainer
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideoLibrary,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(36.dp)
                )
            }
        }

        // Rich bottom readability scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.48f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.78f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = memory.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = memory.subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GooglePhotosGridTile(
    item: DisplayFile,
    thumbFile: File?,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("gallery_tile_${item.entity.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isSelected) 6.dp else 0.dp)
                .clip(if (isSelected) RoundedCornerShape(10.dp) else RoundedCornerShape(0.dp))
        ) {
            if (thumbFile != null) {
                AsyncImage(
                    model = thumbFile,
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (item.category == FileCategory.VIDEO) Icons.Rounded.VideoLibrary else Icons.Rounded.PhotoLibrary,
                        contentDescription = item.displayName,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            if (item.category == FileCategory.VIDEO) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Video",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Bottom subtle indicators (Favorite heart / Cloud backup tick)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.entity.isStarred) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = "Favorite",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            if (item.entity.telegramFileId != null && !isSelectionMode) {
                Icon(
                    imageVector = Icons.Rounded.CloudDone,
                    contentDescription = "Backed up to Telegram",
                    tint = PhotosGreen,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .size(14.dp)
                )
            }
        }

        // Selection badge
        if (isSelectionMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.3f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.9f), CircleShape)
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (isSelected) "Selected" else "Select",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

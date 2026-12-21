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
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import coil.request.ImageRequest
import com.example.ui.components.MoveToFolderDialog
import com.example.ui.theme.PhotosGreen
import com.example.ui.theme.PhotosYellow
import com.example.ui.utils.FileCategory
import com.example.ui.utils.resolveDisplayThumbnailFile
import com.example.ui.viewmodel.DisplayFile
import com.example.ui.viewmodel.MemoryHighlight
import com.example.ui.viewmodel.TelefyUiState
import com.example.ui.viewmodel.TelefyViewModel
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import com.example.ui.theme.TelefyInk
import com.example.ui.viewmodel.MainTab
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

    Box(modifier = modifier.fillMaxSize().statusBarsPadding()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!state.isGalleryMultiSelectActive) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = { viewModel.selectTab(MainTab.HOME) },
                        shape = CircleShape,
                        color = TelefyInk,
                        modifier = Modifier.size(48.dp).testTag("gallery_back_home_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to Home",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        text = "Photos & videos",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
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

                        // All-Photos Backup, Folder Auto-Upload & Channel Sync Status Banner
                        if (!state.isGalleryMultiSelectActive && (state.isScanningFolders || state.isSyncingFromTelegram || state.isBackingUpAll || state.pendingBackupCount > 0 || state.allMediaFiles.isNotEmpty())) {
                            item(span = { GridItemSpan(effectiveColumns) }) {
                                GalleryBackupStatusBanner(
                                    state = state,
                                    onBackupAll = { viewModel.backupAllPhotos(silent = false) },
                                    onSyncChannel = {
                                        if (state.settings.watchedFolderUris.isNotEmpty()) {
                                            viewModel.scanWatchedFolders(silent = false)
                                        }
                                        if (state.settings.isTelegramConfigured) {
                                            viewModel.syncFromTelegramChannel(silent = false)
                                        }
                                    },
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                )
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
                                item(
                                    key = "header_$dateLabel",
                                    span = { GridItemSpan(effectiveColumns) },
                                    contentType = "date_header"
                                ) {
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

                                items(
                                    items = itemsInGroup,
                                    key = { "gallery_${it.entity.id}" },
                                    contentType = { "media_tile" }
                                ) { mediaItem ->
                                    val thumbFile = remember(mediaItem.entity.id, mediaItem.entity.thumbnailLocalPath, mediaItem.entity.updatedAt) {
                                        if (mediaItem.category == FileCategory.IMAGE) {
                                            resolveDisplayThumbnailFile(chunksBaseDir, mediaItem.entity)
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
                .padding(end = 18.dp, bottom = 98.dp)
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
    val coverFile = remember(coverItem?.entity?.id, coverItem?.entity?.thumbnailLocalPath) {
        coverItem?.takeIf { it.category == FileCategory.IMAGE }?.let {
            resolveDisplayThumbnailFile(chunksBaseDir, it.entity)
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
                val context = LocalContext.current
                val imageReq = remember(thumbFile.absolutePath, thumbFile.length()) {
                    ImageRequest.Builder(context)
                        .data(thumbFile)
                        .crossfade(160)
                        .build()
                }
                AsyncImage(
                    model = imageReq,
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

@Composable
private fun GalleryBackupStatusBanner(
    state: TelefyUiState,
    onBackupAll: () -> Unit,
    onSyncChannel: () -> Unit,
    modifier: Modifier = Modifier
) {
    when {
        state.isScanningFolders -> {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.78f),
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("gallery_folder_scan_progress_card")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudUpload,
                            contentDescription = "Auto-uploading folder photos",
                            tint = PhotosGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = state.folderScanProgressText.ifBlank { "Scanning device folders..." },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${(state.folderScanFraction * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    LinearProgressIndicator(
                        progress = { state.folderScanFraction.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }

        state.isSyncingFromTelegram -> {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f),
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("gallery_sync_progress_card")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudSync,
                            contentDescription = "Syncing from Telegram",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = state.syncFromTelegramProgressText.ifBlank { "Syncing from Telegram..." },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${(state.syncFromTelegramFraction * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    LinearProgressIndicator(
                        progress = { state.syncFromTelegramFraction.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }

        state.isBackingUpAll -> {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("gallery_backup_progress_card")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudUpload,
                            contentDescription = "Backing up",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = state.backupAllProgressText.ifBlank { "Backing up photos..." },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${(state.backupAllFraction * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    LinearProgressIndicator(
                        progress = { state.backupAllFraction.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }

        state.pendingBackupCount > 0 -> {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("gallery_backup_pending_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudQueue,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${state.pendingBackupCount} item${if (state.pendingBackupCount == 1) "" else "s"} waiting for backup",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (state.settings.isTelegramConfigured) {
                                "Ready to sync with Telegram Cloud"
                            } else {
                                "Connect Telegram Bot to start backup"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (state.settings.isTelegramConfigured) {
                        IconButton(
                            onClick = onSyncChannel,
                            modifier = Modifier.testTag("gallery_sync_channel_icon_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudSync,
                                contentDescription = "Sync from Telegram channel",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Button(
                        onClick = onBackupAll,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("gallery_backup_all_button")
                    ) {
                        Text(
                            text = "Back up all",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        state.allMediaFiles.isNotEmpty() -> {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudDone,
                    contentDescription = "All photos backed up",
                    tint = PhotosGreen,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "All ${state.backedUpCount} photo${if (state.backedUpCount == 1) "" else "s"} backed up",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = PhotosGreen,
                    modifier = Modifier.weight(1f)
                )
                if (state.settings.isTelegramConfigured) {
                    IconButton(
                        onClick = onSyncChannel,
                        modifier = Modifier.testTag("gallery_sync_channel_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudSync,
                            contentDescription = "Sync from Telegram channel",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}


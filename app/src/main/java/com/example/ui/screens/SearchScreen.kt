package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.PhotosBlue
import com.example.ui.theme.PhotosGreen
import com.example.ui.theme.PhotosPurple
import com.example.ui.theme.PhotosRed
import com.example.ui.theme.PhotosYellow
import com.example.ui.utils.FileCategory
import com.example.ui.utils.Formatters
import com.example.ui.viewmodel.DisplayFile
import com.example.ui.viewmodel.DriveFilter
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.TelefyUiState
import com.example.ui.viewmodel.TelefyViewModel
import java.io.File

private enum class SearchChip(val label: String) {
    ALL("All"),
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    SYNCED("Telegram Synced"),
    SPLIT("Split Files")
}

@Composable
fun SearchScreen(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val chunksBaseDir = remember(context) { File(context.filesDir, "chunks") }
    var activeChip by remember { mutableStateOf(SearchChip.ALL) }

    val matchingFiles = remember(state.allDriveFiles, state.searchQuery, activeChip) {
        val q = state.searchQuery.trim()
        state.allDriveFiles.filter { item ->
            val matchesText = q.isBlank() ||
                item.displayName.contains(q, ignoreCase = true) ||
                item.entity.caption.contains(q, ignoreCase = true) ||
                Formatters.timelineGroupLabel(item.entity.createdAt).contains(q, ignoreCase = true)
            val matchesChip = when (activeChip) {
                SearchChip.ALL -> true
                SearchChip.TODAY -> Formatters.timelineGroupLabel(item.entity.createdAt) == "Today"
                SearchChip.YESTERDAY -> Formatters.timelineGroupLabel(item.entity.createdAt) == "Yesterday"
                SearchChip.SYNCED -> item.entity.telegramFileId != null
                SearchChip.SPLIT -> item.entity.isSplit
            }
            matchesText && matchesChip
        }.sortedByDescending { it.entity.createdAt }
    }

    val matchingAlbums = remember(state.allFolders, state.searchQuery) {
        val q = state.searchQuery.trim()
        if (q.isBlank()) emptyList()
        else state.allFolders.filter { it.name.contains(q, ignoreCase = true) }
    }

    val isFiltering = state.searchQuery.isNotBlank() || activeChip != SearchChip.ALL

    Column(modifier = modifier.fillMaxSize()) {
        // Iconic Google Photos Pill Search Bar
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = viewModel::setSearchQuery,
            placeholder = { Text("Search photos, captions, albums...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = CircleShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                unfocusedBorderColor = Color.Transparent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("google_photos_search_input")
        )

        // Quick Search Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchChip.entries.forEach { chip ->
                FilterChip(
                    selected = activeChip == chip,
                    onClick = { activeChip = chip },
                    shape = CircleShape,
                    label = { Text(chip.label) }
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!isFiltering) {
                item(span = { GridItemSpan(3) }) {
                    Text(
                        text = "Categories",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                item(span = { GridItemSpan(3) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SearchCategoryCard(
                                icon = Icons.Rounded.Image,
                                tint = PhotosBlue,
                                title = "Photos",
                                count = "${state.photosCount}",
                                onClick = { viewModel.openCollectionFilter(DriveFilter.IMAGES) },
                                modifier = Modifier.weight(1f)
                            )
                            SearchCategoryCard(
                                icon = Icons.Rounded.Videocam,
                                tint = PhotosPurple,
                                title = "Videos",
                                count = "${state.videosCount}",
                                onClick = { viewModel.openCollectionFilter(DriveFilter.VIDEOS) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SearchCategoryCard(
                                icon = Icons.Rounded.Favorite,
                                tint = PhotosYellow,
                                title = "Favorites",
                                count = "${state.favoritesCount}",
                                onClick = { viewModel.openCollectionFilter(DriveFilter.STARRED) },
                                modifier = Modifier.weight(1f)
                            )
                            SearchCategoryCard(
                                icon = Icons.Rounded.Description,
                                tint = PhotosRed,
                                title = "Documents",
                                count = "${state.docsCount}",
                                onClick = { viewModel.openCollectionFilter(DriveFilter.DOCS) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SearchCategoryCard(
                                icon = Icons.Rounded.Splitscreen,
                                tint = PhotosBlue,
                                title = "Split Files",
                                count = "${state.allDriveFiles.count { it.entity.isSplit }}",
                                onClick = { viewModel.openCollectionFilter(DriveFilter.SPLIT) },
                                modifier = Modifier.weight(1f)
                            )
                            SearchCategoryCard(
                                icon = Icons.Rounded.Lock,
                                tint = PhotosGreen,
                                title = "Locked",
                                count = "${state.vaultCount}",
                                onClick = { viewModel.selectTab(MainTab.VAULT) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SearchCategoryCard(
                                icon = Icons.Rounded.Archive,
                                tint = MaterialTheme.colorScheme.secondary,
                                title = "Archive",
                                count = "${state.archivedCount}",
                                onClick = { viewModel.openCollectionFilter(DriveFilter.ARCHIVE) },
                                modifier = Modifier.weight(1f)
                            )
                            SearchCategoryCard(
                                icon = Icons.Rounded.CloudDone,
                                tint = PhotosGreen,
                                title = "Telegram",
                                count = "${state.allDriveFiles.count { it.entity.telegramFileId != null }}",
                                onClick = { activeChip = SearchChip.SYNCED },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                item(span = { GridItemSpan(3) }) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Recent items",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
                    )
                }
            } else {
                if (matchingAlbums.isNotEmpty()) {
                    item(span = { GridItemSpan(3) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Albums", style = MaterialTheme.typography.titleMedium)
                            matchingAlbums.forEach { album ->
                                Surface(
                                    onClick = { viewModel.openFolder(album.id) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = PhotosBlue)
                                        Spacer(Modifier.width(10.dp))
                                        Text(album.name, style = MaterialTheme.typography.titleSmall)
                                    }
                                }
                            }
                        }
                    }
                }
                item(span = { GridItemSpan(3) }) {
                    Text(
                        text = "Results (${matchingFiles.size})",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }

            if (matchingFiles.isEmpty()) {
                item(span = { GridItemSpan(3) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No matching photos or files found",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(matchingFiles, key = { "srch_${it.entity.id}" }) { item ->
                    SearchThumbTile(
                        item = item,
                        chunksBaseDir = chunksBaseDir,
                        onClick = { viewModel.openPreview(item, matchingFiles) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchCategoryCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    count: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = count,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SearchThumbTile(
    item: DisplayFile,
    chunksBaseDir: File,
    onClick: () -> Unit
) {
    val thumbFile = remember(item.entity.id) {
        if (item.category == FileCategory.IMAGE && !item.entity.isSplit && !item.entity.isEncrypted) {
            File(chunksBaseDir, "${item.entity.id}/part_000.bin").takeIf { it.exists() }
        } else null
    }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (thumbFile != null) {
            AsyncImage(
                model = thumbFile,
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(8.dp)
            ) {
                Icon(
                    imageVector = when (item.category) {
                        FileCategory.VIDEO -> Icons.Rounded.Videocam
                        else -> Icons.Rounded.Description
                    },
                    contentDescription = item.displayName,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (item.category == FileCategory.VIDEO) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Video",
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(18.dp)
            )
        }
    }
}

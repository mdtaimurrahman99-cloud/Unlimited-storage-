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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.LocalLiquidGlass
import com.example.ui.theme.TelefyInk
import com.example.ui.utils.FileCategory
import com.example.ui.utils.Formatters
import com.example.ui.utils.resolveDisplayThumbnailFile
import com.example.ui.viewmodel.DisplayFile
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.TelefyUiState
import com.example.ui.viewmodel.TelefyViewModel
import java.io.File

private enum class SearchChip(val label: String) {
    ALL("All"),
    IMAGES("Images"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCS("Docs"),
    SYNCED("Cloud")
}

@Composable
fun SearchScreen(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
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
                SearchChip.IMAGES -> item.category == FileCategory.IMAGE
                SearchChip.VIDEOS -> item.category == FileCategory.VIDEO
                SearchChip.AUDIO -> item.category == FileCategory.AUDIO
                SearchChip.DOCS -> item.category in setOf(FileCategory.PDF, FileCategory.TEXT, FileCategory.ARCHIVE)
                SearchChip.SYNCED -> item.entity.telegramFileId != null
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Top Search Row: Circular Dark Back Button + Crisp White Pill Search Input (Screenshot #1)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = { viewModel.selectTab(MainTab.HOME) },
                shape = CircleShape,
                color = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("search_back_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = if (glass.isDark) TelefyInk else Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (glass.isDark) 0.dp else 1.dp,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (state.searchQuery.isEmpty()) {
                            Text(
                                text = "Search files and folders",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = state.searchQuery,
                            onValueChange = viewModel::setSearchQuery,
                            singleLine = true,
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 16.sp
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("google_photos_search_input")
                        )
                    }
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }

        // Pill Filter Chips (Active = Charcoal Black, Inactive = Pure White)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchChip.entries.forEach { chip ->
                val selected = activeChip == chip
                val bg = when {
                    selected && glass.isDark -> Color(0xFFF3F4F6)
                    selected -> TelefyInk
                    else -> MaterialTheme.colorScheme.surface
                }
                val fg = when {
                    selected && glass.isDark -> TelefyInk
                    selected -> Color.White
                    else -> MaterialTheme.colorScheme.onSurface
                }
                Surface(
                    onClick = { activeChip = chip },
                    shape = CircleShape,
                    color = bg,
                    shadowElevation = if (glass.isDark || selected) 0.dp else 1.dp,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("search_chip_${chip.name.lowercase()}")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = chip.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = fg
                        )
                    }
                }
            }
        }

        if (!isFiltering) {
            // Centered Minimalist Empty State matching Screenshot #1
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = 84.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(horizontal = 32.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = if (glass.isDark) 0.dp else 2.dp,
                        modifier = Modifier.size(92.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Search your files",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Find anything by name, type or folder.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 116.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (matchingAlbums.isNotEmpty()) {
                    item(span = { GridItemSpan(3) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Folders (${matchingAlbums.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            matchingAlbums.forEach { folder ->
                                Surface(
                                    onClick = { viewModel.openFolder(folder.id) },
                                    shape = RoundedCornerShape(22.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Outlined.Folder, null, tint = MaterialTheme.colorScheme.onSurface)
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text(folder.name, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                Formatters.formatShortDate(folder.updatedAt),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }

                item(span = { GridItemSpan(3) }) {
                    Text(
                        text = if (matchingFiles.isEmpty()) "No matching files found" else "${matchingFiles.size} result(s)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                items(matchingFiles, key = { "search_${it.entity.id}" }) { item ->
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
private fun SearchThumbTile(
    item: DisplayFile,
    chunksBaseDir: File,
    onClick: () -> Unit
) {
    val thumbFile = remember(item.entity.id, item.entity.thumbnailLocalPath) {
        if (item.category == FileCategory.IMAGE) {
            resolveDisplayThumbnailFile(chunksBaseDir, item.entity)
        } else null
    }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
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
            val icon = when {
                item.entity.isVault -> Icons.Outlined.Lock
                item.category == FileCategory.VIDEO -> Icons.Outlined.Videocam
                item.category == FileCategory.AUDIO -> Icons.Outlined.MusicNote
                else -> Icons.Outlined.Description
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(8.dp)
            ) {
                Icon(icon, contentDescription = item.displayName, tint = MaterialTheme.colorScheme.onSurface)
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

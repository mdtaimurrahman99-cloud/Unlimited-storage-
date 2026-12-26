package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.local.FolderEntity
import com.example.ui.theme.LocalLiquidGlass
import com.example.ui.theme.TelefyInk
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassPill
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
    APPS("Apps"),
    ARCHIVES("Archives"),
    FOLDERS("Folders")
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

    LaunchedEffect(state.searchPresetChip) {
        val preset = state.searchPresetChip ?: return@LaunchedEffect
        SearchChip.entries.firstOrNull { it.label.equals(preset, ignoreCase = true) }?.let {
            activeChip = it
        }
        viewModel.clearSearchPresetChip()
    }

    val matchingFiles = remember(state.allDriveFiles, state.searchQuery, activeChip) {
        if (activeChip == SearchChip.FOLDERS) {
            emptyList()
        } else {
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
                    SearchChip.DOCS -> item.category in setOf(FileCategory.PDF, FileCategory.TEXT)
                    SearchChip.APPS -> item.category == FileCategory.APP
                    SearchChip.ARCHIVES -> item.category == FileCategory.ARCHIVE
                    SearchChip.FOLDERS -> false
                }
                matchesText && matchesChip
            }.sortedByDescending { it.entity.createdAt }
        }
    }

    val matchingFolders = remember(state.allFolders, state.searchQuery, activeChip) {
        val q = state.searchQuery.trim()
        when {
            activeChip == SearchChip.FOLDERS -> {
                if (q.isBlank()) state.allFolders.sortedBy { it.name.lowercase() }
                else state.allFolders.filter { it.name.contains(q, ignoreCase = true) }
            }
            activeChip == SearchChip.ALL && q.isNotBlank() -> {
                state.allFolders.filter { it.name.contains(q, ignoreCase = true) }
            }
            else -> emptyList()
        }
    }

    val isFiltering = state.searchQuery.isNotBlank() || activeChip != SearchChip.ALL

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Top Search Row: Circular Dark Back Button + Crisp White Pill Search Input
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
                color = Color.Transparent,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .liquidGlass(shape = CircleShape, elevated = true)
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

        // 8 Pill Filter Chips: All, Images, Videos, Audio, Docs, Apps, Archives, Folders
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchChip.entries.forEach { chip ->
                val selected = activeChip == chip
                val fg = when {
                    selected && glass.isDark -> TelefyInk
                    selected -> Color.White
                    else -> MaterialTheme.colorScheme.onSurface
                }
                Surface(
                    onClick = { activeChip = chip },
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier
                        .height(48.dp)
                        .liquidGlassPill(
                            shape = CircleShape,
                            isSelected = selected,
                            accentColor = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk
                        )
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
                        color = Color.Transparent,
                        modifier = Modifier
                            .size(92.dp)
                            .liquidGlass(shape = CircleShape, elevated = true)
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
            val totalCount = matchingFolders.size + matchingFiles.size
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 116.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                item(key = "count_header") {
                    Text(
                        text = if (totalCount == 0) "No matching results" else "$totalCount result(s)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                if (matchingFolders.isNotEmpty()) {
                    items(matchingFolders, key = { "folder_${it.id}" }) { folder ->
                        SearchFolderCardRow(
                            folder = folder,
                            itemCount = state.folderItemCountMap[folder.id] ?: 0,
                            onClick = { viewModel.openFolder(folder.id) }
                        )
                    }
                }

                if (matchingFiles.isNotEmpty()) {
                    items(matchingFiles, key = { "file_${it.entity.id}" }) { item ->
                        SearchFileCardRow(
                            item = item,
                            chunksBaseDir = chunksBaseDir,
                            showFileExtensions = state.settings.showFileExtensions,
                            onClick = { viewModel.openPreview(item, matchingFiles) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchFolderCardRow(
    folder: FolderEntity,
    itemCount: Int,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(22.dp))
            .testTag("search_folder_${folder.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$itemCount item(s) • ${Formatters.formatShortDate(folder.updatedAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Open folder",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SearchFileCardRow(
    item: DisplayFile,
    chunksBaseDir: File,
    showFileExtensions: Boolean,
    onClick: () -> Unit
) {
    val thumbFile = remember(item.entity.id, item.entity.thumbnailLocalPath) {
        if ((item.category == FileCategory.IMAGE || item.category == FileCategory.VIDEO) && !item.entity.isEncrypted) {
            resolveDisplayThumbnailFile(chunksBaseDir, item.entity)
        } else null
    }
    val ext = item.displayName.substringAfterLast('.', "").lowercase()
    val icon = when {
        item.entity.isVault -> Icons.Outlined.Lock
        item.category == FileCategory.VIDEO -> Icons.Outlined.Videocam
        item.category == FileCategory.AUDIO -> Icons.Outlined.MusicNote
        item.category == FileCategory.APP -> Icons.Outlined.PhoneAndroid
        item.category == FileCategory.ARCHIVE -> Icons.Outlined.Inventory2
        ext in setOf("json", "xml", "html", "js", "ts", "kt", "py", "css", "md") -> Icons.Rounded.Code
        else -> Icons.Outlined.Description
    }
    val shownName = Formatters.formatDisplayFileName(item.displayName, showFileExtensions)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(22.dp))
            .testTag("search_file_${item.entity.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (thumbFile != null) {
                    AsyncImage(
                        model = thumbFile,
                        contentDescription = shownName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = shownName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${Formatters.formatBytes(item.entity.sizeBytes)} • ${Formatters.formatShortDate(item.entity.updatedAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

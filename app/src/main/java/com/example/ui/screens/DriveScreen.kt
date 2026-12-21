package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.FileEntity
import com.example.data.local.FolderEntity
import com.example.ui.components.BreadcrumbBar
import com.example.ui.components.CreateNoteDialog
import com.example.ui.components.FileCardItem
import com.example.ui.components.FolderEditorDialog
import com.example.ui.components.MoveToFolderDialog
import com.example.ui.components.RenameDialog
import com.example.ui.theme.FolderColor
import com.example.ui.theme.PhotosBlue
import com.example.ui.theme.PhotosGreen
import com.example.ui.theme.PhotosRed
import com.example.ui.theme.PhotosYellow
import com.example.ui.utils.FileCategory
import com.example.ui.utils.resolveDisplayThumbnailFile
import com.example.ui.viewmodel.DisplayFile
import com.example.ui.viewmodel.DriveFilter
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.TelefyUiState
import com.example.ui.viewmodel.TelefyViewModel
import java.io.File

import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.rounded.Search
import com.example.ui.theme.LocalLiquidGlass
import com.example.ui.theme.TelefyInk

@Composable
fun DriveScreen(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    onPickUploadFiles: () -> Unit,
    onPickUploadPhotos: () -> Unit,
    onExportFile: (DisplayFile) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val context = LocalContext.current
    val chunksBaseDir = remember(context) { File(context.filesDir, "chunks") }

    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var editingFolder by remember { mutableStateOf<FolderEntity?>(null) }
    var renamingFile by remember { mutableStateOf<DisplayFile?>(null) }
    var movingSingleFile by remember { mutableStateOf<DisplayFile?>(null) }
    var showBulkMoveDialog by remember { mutableStateOf(false) }
    var showCreateNoteDialog by remember { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val isGrid = state.settings.viewMode == "GRID"
    val isTrash = state.driveFilter == DriveFilter.TRASH
    val isArchive = state.driveFilter == DriveFilter.ARCHIVE
    val isCollectionsHome = state.currentFolderId == null && state.driveFilter == DriveFilter.ALL && state.searchQuery.isBlank()

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Telefy Files Home Header matching Screenshot #4
        if (isCollectionsHome) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Files",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val circleBg = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk
                val circleFg = if (glass.isDark) TelefyInk else Color.White
                Surface(
                    onClick = { viewModel.selectTab(MainTab.SEARCH) },
                    shape = CircleShape,
                    color = circleBg,
                    modifier = Modifier.size(48.dp).testTag("files_search_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search files", tint = circleFg, modifier = Modifier.size(20.dp))
                    }
                }
                Box {
                    Surface(
                        onClick = { sortMenuExpanded = true },
                        shape = CircleShape,
                        color = circleBg,
                        modifier = Modifier.size(48.dp).testTag("files_sort_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort", tint = circleFg, modifier = Modifier.size(20.dp))
                        }
                    }
                    DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                        listOf("DATE" to "Date", "NAME" to "Name", "SIZE" to "Size", "TYPE" to "Type").forEach { (key, label) ->
                            val active = state.settings.sortBy == key
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (active) "$label (${if (state.settings.sortAsc) "Asc" else "Desc"})" else label,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    sortMenuExpanded = false
                                    val nextAsc = if (active) !state.settings.sortAsc else (key == "NAME")
                                    viewModel.setSort(key, nextAsc)
                                }
                            )
                        }
                    }
                }
                Surface(
                    onClick = { viewModel.setViewMode(if (isGrid) "LIST" else "GRID") },
                    shape = CircleShape,
                    color = circleBg,
                    modifier = Modifier.size(48.dp).testTag("files_layout_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isGrid) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                            contentDescription = "Toggle layout",
                            tint = circleFg,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
        // Sub-view Header Bar (inside Album, Favorites, Archive, Trash, etc.)
        if (!isCollectionsHome) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { viewModel.navigateUpOneFolder() },
                    modifier = Modifier.testTag("collection_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Collections")
                }
                val titleText = when {
                    state.currentFolderId != null -> state.breadcrumbs.lastOrNull()?.name ?: "Album"
                    else -> state.driveFilter.label
                }
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { viewModel.setViewMode(if (isGrid) "LIST" else "GRID") }) {
                    Icon(
                        imageVector = if (isGrid) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                        contentDescription = "Toggle layout"
                    )
                }
                Box {
                    IconButton(onClick = { sortMenuExpanded = true }) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort")
                    }
                    DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                        listOf("DATE" to "Date", "NAME" to "Name", "SIZE" to "Size", "TYPE" to "Type").forEach { (key, label) ->
                            val active = state.settings.sortBy == key
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (active) "$label (${if (state.settings.sortAsc) "Asc" else "Desc"})" else label,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    sortMenuExpanded = false
                                    val nextAsc = if (active) !state.settings.sortAsc else (key == "NAME")
                                    viewModel.setSort(key, nextAsc)
                                }
                            )
                        }
                    }
                }
            }

            if (!isTrash && !isArchive && state.currentFolderId != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BreadcrumbBar(
                        breadcrumbs = state.breadcrumbs,
                        onNavigateFolder = viewModel::openFolder,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onPickUploadFiles) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = "Upload file")
                    }
                    IconButton(onClick = { showCreateFolderDialog = true }) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = "New subfolder")
                    }
                }
            }
        }

        // Multi-Select Action Bar
        AnimatedVisibility(visible = state.isMultiSelectActive) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${state.selectedCount} selected",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = viewModel::selectAllVisible) {
                        Icon(Icons.Rounded.SelectAll, contentDescription = "Select all")
                    }
                    if (!isTrash) {
                        IconButton(onClick = { showBulkMoveDialog = true }) {
                            Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = "Move")
                        }
                        IconButton(onClick = viewModel::starSelected) {
                            Icon(Icons.Rounded.Star, contentDescription = "Favorite")
                        }
                        IconButton(onClick = viewModel::trashSelected) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Trash")
                        }
                    } else {
                        IconButton(onClick = viewModel::restoreSelected) {
                            Icon(Icons.Rounded.RestoreFromTrash, contentDescription = "Restore")
                        }
                        IconButton(onClick = viewModel::deletePermanentlySelected) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = "Delete permanently")
                        }
                    }
                    IconButton(onClick = viewModel::clearSelection) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel")
                    }
                }
            }
        }

        // Trash Empty Banner
        if (isTrash && (state.visibleFolders.isNotEmpty() || state.visibleFiles.isNotEmpty())) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Items stay in Trash until emptied",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = viewModel::emptyTrash) {
                        Text("Empty", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Main Scrollable Collections Grid
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val albumColumns = when {
                maxWidth >= 840.dp -> 4
                maxWidth >= 560.dp -> 3
                else -> 2
            }
            val fileColumns = if (isGrid) albumColumns else 1

            LazyVerticalGrid(
                columns = GridCells.Fixed(fileColumns),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Google Photos Collections Home Header + 2x2 Quick Tiles + Utilities
                if (isCollectionsHome) {
                    item(span = { GridItemSpan(fileColumns) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            // 2x2 Quick Collection Cards
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    QuickCollectionPill(
                                        icon = Icons.Rounded.Favorite,
                                        iconTint = PhotosYellow,
                                        title = "Favorites",
                                        subtitle = "${state.favoritesCount} items",
                                        onClick = { viewModel.openCollectionFilter(DriveFilter.STARRED) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("collection_favorites")
                                    )
                                    QuickCollectionPill(
                                        icon = Icons.Rounded.Lock,
                                        iconTint = PhotosGreen,
                                        title = "Locked Folder",
                                        subtitle = "${state.vaultCount} encrypted",
                                        onClick = { viewModel.selectTab(MainTab.VAULT) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("collection_locked")
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    QuickCollectionPill(
                                        icon = Icons.Rounded.Archive,
                                        iconTint = PhotosBlue,
                                        title = "Archive",
                                        subtitle = "${state.archivedCount} items",
                                        onClick = { viewModel.openCollectionFilter(DriveFilter.ARCHIVE) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("collection_archive")
                                    )
                                    QuickCollectionPill(
                                        icon = Icons.Rounded.Delete,
                                        iconTint = PhotosRed,
                                        title = "Trash",
                                        subtitle = "${state.trashedCount} items",
                                        onClick = { viewModel.openCollectionFilter(DriveFilter.TRASH) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("collection_trash")
                                    )
                                }
                            }

                            // Utilities / Create horizontal pill row
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Create & Tools",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    UtilityPillButton(
                                        icon = Icons.Rounded.AutoAwesomeMosaic,
                                        label = "Collage",
                                        onClick = { viewModel.setShowCollageDialog(true) }
                                    )
                                    UtilityPillButton(
                                        icon = Icons.Rounded.CreateNewFolder,
                                        label = "New album",
                                        onClick = { showCreateFolderDialog = true }
                                    )
                                    UtilityPillButton(
                                        icon = Icons.Rounded.AddPhotoAlternate,
                                        label = "Add photos",
                                        onClick = onPickUploadPhotos
                                    )
                                    UtilityPillButton(
                                        icon = Icons.Rounded.UploadFile,
                                        label = "Upload file",
                                        onClick = onPickUploadFiles
                                    )
                                    UtilityPillButton(
                                        icon = Icons.Rounded.NoteAdd,
                                        label = "New note",
                                        onClick = { showCreateNoteDialog = true }
                                    )
                                    UtilityPillButton(
                                        icon = Icons.Rounded.History,
                                        label = "Activity",
                                        onClick = { viewModel.setShowActivitySheet(true) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Albums / Folders Section
                if (state.visibleFolders.isNotEmpty()) {
                    item(span = { GridItemSpan(fileColumns) }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isCollectionsHome) "Albums & Buckets" else "Subfolders",
                                style = MaterialTheme.typography.titleLarge
                            )
                            TextButton(onClick = { showCreateFolderDialog = true }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("New")
                            }
                        }
                    }
                    items(state.visibleFolders, key = { "folder_${it.id}" }) { folder ->
                        val coverEntity = state.folderCoverMap[folder.id]
                        val coverFile = remember(coverEntity?.id, coverEntity?.thumbnailLocalPath) {
                            coverEntity?.let { resolveDisplayThumbnailFile(chunksBaseDir, it) }
                        }
                        val count = state.folderItemCountMap[folder.id] ?: 0
                        AlbumCoverCard(
                            folder = folder,
                            coverFile = coverFile,
                            itemCount = count,
                            isSelected = folder.id in state.selectedFolderIds,
                            isTrashView = isTrash,
                            onClick = {
                                if (state.isMultiSelectActive) viewModel.toggleFolderSelection(folder.id)
                                else if (!isTrash) viewModel.openFolder(folder.id)
                            },
                            onLongClick = { viewModel.toggleFolderSelection(folder.id) },
                            onRename = { editingFolder = folder },
                            onToggleStar = { viewModel.toggleFolderStar(folder) },
                            onTrashOrRestore = {
                                if (isTrash) viewModel.restoreSingleFolder(folder)
                                else viewModel.trashSingleFolder(folder)
                            },
                            onDeletePermanently = {
                                viewModel.clearSelection()
                                viewModel.toggleFolderSelection(folder.id)
                                viewModel.deletePermanentlySelected()
                            }
                        )
                    }
                }

                // Files Section
                if (state.visibleFiles.isNotEmpty()) {
                    item(span = { GridItemSpan(fileColumns) }) {
                        Text(
                            text = if (isCollectionsHome) "Unfiled Items (${state.visibleFiles.size})" else "Items (${state.visibleFiles.size})",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    items(state.visibleFiles, key = { "file_${it.entity.id}" }) { file ->
                        val selected = file.entity.id in state.selectedFileIds
                        val thumbFile = remember(file.entity.id, file.entity.thumbnailLocalPath, file.entity.chunkCount) {
                            if (file.category == FileCategory.IMAGE) {
                                resolveDisplayThumbnailFile(chunksBaseDir, file.entity)
                            } else null
                        }
                        FileCardItem(
                            file = file,
                            thumbnailFile = thumbFile,
                            isGrid = isGrid,
                            isSelected = selected,
                            isTrashView = isTrash,
                            onClick = {
                                if (state.isMultiSelectActive) viewModel.toggleFileSelection(file.entity.id)
                                else if (!isTrash) viewModel.openPreview(file, state.visibleFiles)
                            },
                            onLongClick = { viewModel.toggleFileSelection(file.entity.id) },
                            onRename = { renamingFile = file },
                            onToggleStar = { viewModel.toggleFileStar(file) },
                            onMove = { movingSingleFile = file },
                            onMoveToVault = { viewModel.moveFileToVault(file) },
                            onExport = { onExportFile(file) },
                            onTrashOrRestore = {
                                if (isTrash) viewModel.restoreSingleFile(file)
                                else viewModel.trashSingleFile(file)
                            },
                            onDeletePermanently = {
                                viewModel.clearSelection()
                                viewModel.toggleFileSelection(file.entity.id)
                                viewModel.deletePermanentlySelected()
                            }
                        )
                    }
                } else if (!isCollectionsHome && state.visibleFolders.isEmpty()) {
                    item(span = { GridItemSpan(fileColumns) }) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_cloud_empty),
                                contentDescription = "Empty collection",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth(0.75f)
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(22.dp))
                            )
                            Text(
                                text = when {
                                    isTrash -> "Trash is empty"
                                    isArchive -> "Archive is empty"
                                    else -> "Nothing here yet"
                                },
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = when {
                                    isTrash -> "Deleted photos and files stay here until permanently erased."
                                    isArchive -> "Archive keeps items hidden from your main Photos timeline."
                                    else -> "Upload photos, videos, notes, or large split files into this album."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!isTrash && !isArchive) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(onClick = onPickUploadPhotos, shape = CircleShape) {
                                        Text("Add photos")
                                    }
                                    OutlinedButton(onClick = onPickUploadFiles, shape = CircleShape) {
                                        Text("Upload file")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateFolderDialog) {
        FolderEditorDialog(
            title = "New Album / Bucket",
            initialName = "",
            initialColorKey = "cyan",
            confirmLabel = "Create",
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name, color ->
                showCreateFolderDialog = false
                viewModel.createFolder(name, color)
            }
        )
    }

    editingFolder?.let { folder ->
        FolderEditorDialog(
            title = "Edit Album",
            initialName = folder.name,
            initialColorKey = folder.colorKey,
            confirmLabel = "Save",
            onDismiss = { editingFolder = null },
            onConfirm = { name, color ->
                editingFolder = null
                viewModel.renameFolder(folder, name, color)
            }
        )
    }

    renamingFile?.let { file ->
        RenameDialog(
            title = "Rename",
            initialValue = file.displayName,
            onDismiss = { renamingFile = null },
            onConfirm = { newName ->
                renamingFile = null
                viewModel.renameFile(file, newName)
            }
        )
    }

    movingSingleFile?.let { file ->
        MoveToFolderDialog(
            folders = state.allFolders,
            onDismiss = { movingSingleFile = null },
            onSelectFolder = { targetId ->
                movingSingleFile = null
                viewModel.moveSingleFileToFolder(file, targetId)
            }
        )
    }

    if (showBulkMoveDialog) {
        MoveToFolderDialog(
            folders = state.allFolders,
            onDismiss = { showBulkMoveDialog = false },
            onSelectFolder = { targetId ->
                showBulkMoveDialog = false
                viewModel.moveSelectedToFolder(targetId)
            }
        )
    }

    if (showCreateNoteDialog) {
        CreateNoteDialog(
            onDismiss = { showCreateNoteDialog = false },
            onCreate = { name, content ->
                showCreateNoteDialog = false
                viewModel.createTextDocument(name, content, toVault = false)
            }
        )
    }
}

@Composable
private fun QuickCollectionPill(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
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
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun UtilityPillButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumCoverCard(
    folder: FolderEntity,
    coverFile: File?,
    itemCount: Int,
    isSelected: Boolean,
    isTrashView: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRename: () -> Unit,
    onToggleStar: () -> Unit,
    onTrashOrRestore: () -> Unit,
    onDeletePermanently: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val accent = FolderColor.fromKey(folder.colorKey).color

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("folder_card_${folder.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (coverFile != null) {
                AsyncImage(
                    model = coverFile,
                    contentDescription = folder.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = folder.name,
                        tint = accent,
                        modifier = Modifier.size(48.dp)
                    )
                }
            }

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                )
            }

            if (folder.isStarred) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = "Favorite album",
                    tint = PhotosYellow,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .size(18.dp)
                )
            }

            Box(modifier = Modifier.align(Alignment.TopEnd)) {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Album options",
                        tint = if (coverFile != null) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    if (!isTrashView) {
                        DropdownMenuItem(
                            text = { Text("Rename & color") },
                            onClick = { menuExpanded = false; onRename() }
                        )
                        DropdownMenuItem(
                            text = { Text(if (folder.isStarred) "Unfavorite" else "Favorite album") },
                            onClick = { menuExpanded = false; onToggleStar() }
                        )
                        DropdownMenuItem(
                            text = { Text("Move to Trash") },
                            onClick = { menuExpanded = false; onTrashOrRestore() }
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("Restore") },
                            onClick = { menuExpanded = false; onTrashOrRestore() }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete permanently", color = MaterialTheme.colorScheme.error) },
                            onClick = { menuExpanded = false; onDeletePermanently() }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = folder.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "$itemCount ${if (itemCount == 1) "item" else "items"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

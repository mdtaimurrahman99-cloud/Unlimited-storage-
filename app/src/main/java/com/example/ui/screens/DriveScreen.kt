package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.FolderEntity
import com.example.ui.components.BreadcrumbBar
import com.example.ui.components.CreateNoteDialog
import com.example.ui.components.FileCardItem
import com.example.ui.components.FolderCardItem
import com.example.ui.components.FolderEditorDialog
import com.example.ui.components.MoveToFolderDialog
import com.example.ui.components.RenameDialog
import com.example.ui.theme.CloudflareOrange
import com.example.ui.utils.FileCategory
import com.example.ui.utils.Formatters
import com.example.ui.viewmodel.DisplayFile
import com.example.ui.viewmodel.DriveFilter
import com.example.ui.viewmodel.TelefyUiState
import com.example.ui.viewmodel.TelefyViewModel
import java.io.File

@Composable
fun DriveScreen(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    onPickUploadFiles: () -> Unit,
    onPickUploadPhotos: () -> Unit,
    onExportFile: (DisplayFile) -> Unit,
    modifier: Modifier = Modifier
) {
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

    Column(modifier = modifier.fillMaxSize()) {
        // Search + View Switcher + Sort Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::setSearchQuery,
                placeholder = { Text("Search files & folders...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
                    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.22f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("drive_search_input")
            )

            IconButton(
                onClick = { viewModel.setViewMode(if (isGrid) "LIST" else "GRID") },
                modifier = Modifier.testTag("view_mode_toggle")
            ) {
                Icon(
                    imageVector = if (isGrid) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                    contentDescription = if (isGrid) "Switch to List view" else "Switch to Grid view"
                )
            }

            Box {
                IconButton(
                    onClick = { sortMenuExpanded = true },
                    modifier = Modifier.testTag("sort_menu_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort options")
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

        // Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DriveFilter.entries.forEach { filter ->
                val selected = state.driveFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.setDriveFilter(filter) },
                    label = { Text(filter.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                )
            }
        }

        // Multi-Select Action Toolbar
        AnimatedVisibility(visible = state.isMultiSelectActive) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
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
                            Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = "Bulk move")
                        }
                        IconButton(onClick = viewModel::starSelected) {
                            Icon(Icons.Rounded.Star, contentDescription = "Bulk star")
                        }
                        IconButton(onClick = viewModel::trashSelected) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Bulk delete")
                        }
                    } else {
                        IconButton(onClick = viewModel::restoreSelected) {
                            Icon(Icons.Rounded.RestoreFromTrash, contentDescription = "Bulk restore")
                        }
                        IconButton(onClick = viewModel::deletePermanentlySelected) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = "Delete permanently")
                        }
                    }
                    IconButton(onClick = viewModel::clearSelection) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel selection")
                    }
                }
            }
        }

        // Breadcrumbs & Quick Actions Row
        if (!isTrash && state.driveFilter == DriveFilter.ALL && state.searchQuery.isBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BreadcrumbBar(
                    breadcrumbs = state.breadcrumbs,
                    onNavigateFolder = viewModel::openFolder,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onPickUploadPhotos,
                    modifier = Modifier.testTag("drive_upload_photos_button")
                ) {
                    Icon(
                        Icons.Rounded.AddPhotoAlternate,
                        contentDescription = "Upload Photos",
                        tint = CloudflareOrange
                    )
                }
                IconButton(
                    onClick = { showCreateFolderDialog = true },
                    modifier = Modifier.testTag("new_folder_button")
                ) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Create bucket")
                }
                IconButton(
                    onClick = { showCreateNoteDialog = true },
                    modifier = Modifier.testTag("new_note_button")
                ) {
                    Icon(Icons.Rounded.NoteAdd, contentDescription = "Create note")
                }
            }
        }

        // Trash Action Banner
        if (isTrash && (state.visibleFolders.isNotEmpty() || state.visibleFiles.isNotEmpty())) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recycle Bin • Tap items or Empty Trash",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = viewModel::emptyTrash) {
                        Text("Empty Trash", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Content Grid/List
        val isEmpty = state.visibleFolders.isEmpty() && state.visibleFiles.isEmpty()
        if (isEmpty) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_cloud_empty),
                        contentDescription = "Empty drive illustration",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth(0.82f)
                            .height(150.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                    Text(
                        text = if (isTrash) "Trash is empty" else "No files here yet",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = if (isTrash) {
                            "Deleted folders and files appear here for recovery."
                        } else {
                            "Upload photos, videos, documents, or large files — automatic chunking handles 2GB+ workflows."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isTrash) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = onPickUploadFiles) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Upload Files")
                            }
                            OutlinedButton(onClick = { showCreateFolderDialog = true }) {
                                Icon(Icons.Rounded.CreateNewFolder, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("New Folder")
                            }
                        }
                    }
                }
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val columns = when {
                    !isGrid -> 1
                    maxWidth >= 840.dp -> 4
                    maxWidth >= 560.dp -> 3
                    else -> 2
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.visibleFolders.isNotEmpty()) {
                        item(span = { GridItemSpan(columns) }) {
                            Text(
                                text = "Folders (${state.visibleFolders.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(state.visibleFolders, key = { "folder_${it.id}" }) { folder ->
                            val selected = folder.id in state.selectedFolderIds
                            FolderCardItem(
                                folder = folder,
                                isGrid = isGrid,
                                isSelected = selected,
                                isTrashView = isTrash,
                                onClick = {
                                    if (state.isMultiSelectActive) {
                                        viewModel.toggleFolderSelection(folder.id)
                                    } else if (!isTrash) {
                                        viewModel.openFolder(folder.id)
                                    }
                                },
                                onLongClick = { viewModel.toggleFolderSelection(folder.id) },
                                onRename = { editingFolder = folder },
                                onToggleStar = { viewModel.toggleFolderStar(folder) },
                                onMove = {
                                    viewModel.clearSelection()
                                    viewModel.toggleFolderSelection(folder.id)
                                    showBulkMoveDialog = true
                                },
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

                    if (state.visibleFiles.isNotEmpty()) {
                        item(span = { GridItemSpan(columns) }) {
                            Text(
                                text = "Files (${state.visibleFiles.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(state.visibleFiles, key = { "file_${it.entity.id}" }) { file ->
                            val selected = file.entity.id in state.selectedFileIds
                            val thumbFile = remember(file.entity.id, file.entity.chunkCount) {
                                if (file.category == FileCategory.IMAGE && !file.entity.isSplit && !file.entity.isEncrypted) {
                                    File(chunksBaseDir, "${file.entity.id}/part_000.bin").takeIf { it.exists() }
                                } else null
                            }
                            FileCardItem(
                                file = file,
                                thumbnailFile = thumbFile,
                                isGrid = isGrid,
                                isSelected = selected,
                                isTrashView = isTrash,
                                onClick = {
                                    if (state.isMultiSelectActive) {
                                        viewModel.toggleFileSelection(file.entity.id)
                                    } else if (!isTrash) {
                                        viewModel.openPreview(file)
                                    }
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
                    }
                }
            }
        }
    }

    if (showCreateFolderDialog) {
        FolderEditorDialog(
            title = "Create Folder",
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
            title = "Edit Folder",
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
            title = "Rename File",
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

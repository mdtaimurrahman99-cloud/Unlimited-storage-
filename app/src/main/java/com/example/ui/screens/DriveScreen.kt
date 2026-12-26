package com.example.ui.screens

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil.compose.AsyncImage
import com.example.data.local.DeviceAudioItem
import com.example.data.local.DeviceFileItem
import com.example.data.local.DeviceMediaStoreLoader
import com.example.data.local.DeviceStorageBrowser
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.FileCardItem
import com.example.ui.components.MoveToFolderDialog
import com.example.ui.components.RenameDialog
import com.example.ui.theme.LocalLiquidGlass
import com.example.ui.theme.TelefyInk
import com.example.ui.theme.liquidGlass
import com.example.ui.utils.FileCategory
import com.example.ui.utils.Formatters
import com.example.ui.utils.resolveDisplayThumbnailFile
import com.example.ui.viewmodel.DisplayFile
import com.example.ui.viewmodel.DriveFilter
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.TelefyUiState
import com.example.ui.viewmodel.TelefyViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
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
    val scope = rememberCoroutineScope()
    val glass = LocalLiquidGlass.current

    val rootDir = remember { DeviceStorageBrowser.rootDirectory() }
    var currentDir by remember { mutableStateOf(rootDir) }
    var hasAccess by remember { mutableStateOf(DeviceStorageBrowser.hasAllFilesAccess(context)) }
    var deviceItems by remember { mutableStateOf<List<DeviceFileItem>>(emptyList()) }
    var isLoadingDir by remember { mutableStateOf(false) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    var showSortSheet by remember { mutableStateOf(false) }
    var renamingDeviceItem by remember { mutableStateOf<DeviceFileItem?>(null) }
    var detailsDeviceItem by remember { mutableStateOf<DeviceFileItem?>(null) }
    var pendingDeleteDeviceItem by remember { mutableStateOf<DeviceFileItem?>(null) }
    var activeMediaPlayer by remember { mutableStateOf<PlayableMediaRequest?>(null) }

    // Filtered library mode is only used when Home/Tools jumps straight to a cloud filter
    val isDeviceBrowserMode = state.driveFilter == DriveFilter.ALL && state.currentFolderId == null
    val isGrid = state.settings.viewMode == "GRID"
    val isAtRoot = remember(currentDir.absolutePath, rootDir.absolutePath) {
        currentDir.absolutePath == rootDir.absolutePath
    }

    val legacyPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasAccess = DeviceStorageBrowser.hasAllFilesAccess(context)
        if (hasAccess) reloadNonce++
    }

    val requestAllFilesAccess: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                context.startActivity(DeviceStorageBrowser.buildAllFilesAccessIntent(context))
            }.onFailure {
                viewModel.showMessage("Could not open All files access settings")
            }
        } else {
            legacyPermissionsLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }
    }

    // Automatically detect permission changes when returning from System Settings
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val granted = DeviceStorageBrowser.hasAllFilesAccess(context)
        if (granted != hasAccess) {
            hasAccess = granted
        }
        if (granted) {
            reloadNonce++
        }
    }

    LaunchedEffect(
        hasAccess,
        currentDir.absolutePath,
        state.settings.showHiddenFiles,
        state.settings.sortBy,
        state.settings.sortAsc,
        state.settings.showFoldersFirst,
        reloadNonce
    ) {
        if (!hasAccess) {
            deviceItems = emptyList()
            return@LaunchedEffect
        }
        isLoadingDir = true
        deviceItems = DeviceStorageBrowser.listDirectory(
            dir = currentDir,
            showHidden = state.settings.showHiddenFiles,
            sortBy = state.settings.sortBy,
            sortAsc = state.settings.sortAsc,
            showFoldersFirst = state.settings.showFoldersFirst
        )
        isLoadingDir = false
    }

    // Walk back up Internal Storage subfolders before switching away from the Files tab
    BackHandler(enabled = isDeviceBrowserMode && !isAtRoot) {
        val parent = currentDir.parentFile
        currentDir = if (parent != null && parent.absolutePath.startsWith(rootDir.absolutePath)) {
            parent
        } else {
            rootDir
        }
    }

    val circleBg = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk
    val circleFg = if (glass.isDark) TelefyInk else Color.White

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        if (isDeviceBrowserMode) {
            // Exact Telefy Files Header matching Screenshots #4 & #6
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isAtRoot) {
                    Surface(
                        onClick = {
                            val parent = currentDir.parentFile
                            currentDir = if (parent != null && parent.absolutePath.startsWith(rootDir.absolutePath)) {
                                parent
                            } else {
                                rootDir
                            }
                        },
                        shape = CircleShape,
                        color = circleBg,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("files_back_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Up one folder",
                                tint = circleFg,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
                Text(
                    text = if (isAtRoot) "Internal Storage" else currentDir.name,
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    onClick = { viewModel.selectTab(MainTab.SEARCH) },
                    shape = CircleShape,
                    color = circleBg,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("files_search_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search files",
                            tint = circleFg,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Surface(
                    onClick = { showSortSheet = true },
                    shape = CircleShape,
                    color = circleBg,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("files_sort_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = "Sort",
                            tint = circleFg,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Surface(
                    onClick = { viewModel.setViewMode(if (isGrid) "LIST" else "GRID") },
                    shape = CircleShape,
                    color = circleBg,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("files_layout_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isGrid) Icons.AutoMirrored.Rounded.ViewList else Icons.Outlined.GridView,
                            contentDescription = "Toggle layout",
                            tint = circleFg,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            if (!hasAccess) {
                AllFilesPermissionPrompt(
                    onGrantAccess = requestAllFilesAccess,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 112.dp)
                )
            } else {
                // Minimal breadcrumb strip only when inside subfolders
                if (!isAtRoot) {
                    val trail = remember(currentDir.absolutePath, rootDir.absolutePath) {
                        DeviceStorageBrowser.breadcrumbsFor(currentDir, rootDir)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        trail.forEachIndexed { idx, dir ->
                            val isLast = idx == trail.lastIndex
                            Text(
                                text = if (idx == 0) "Internal Storage" else dir.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isLast) {
                                    MaterialTheme.colorScheme.onBackground
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = !isLast) { currentDir = dir }
                                    .padding(horizontal = 6.dp, vertical = 6.dp)
                            )
                            if (!isLast) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }

                val performDelete: (DeviceFileItem) -> Unit = { item ->
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            DeviceStorageBrowser.deleteDeviceItem(item)
                        }
                        res.onSuccess {
                            viewModel.showMessage("Deleted '${item.name}'")
                            reloadNonce++
                        }.onFailure { err ->
                            viewModel.showMessage(err.message ?: "Could not delete item")
                        }
                    }
                }

                val onItemClick: (DeviceFileItem) -> Unit = { item ->
                    when {
                        item.isDirectory -> currentDir = item.file
                        item.category == FileCategory.VIDEO || item.category == FileCategory.AUDIO -> {
                            val isVideo = item.category == FileCategory.VIDEO
                            val siblings = deviceItems.filter { !it.isDirectory && it.category == item.category }
                            val playlist = siblings.map { sib ->
                                PlayableMediaRequest(
                                    uri = Uri.fromFile(sib.file),
                                    title = sib.name,
                                    subtitle = currentDir.name,
                                    mimeType = sib.mimeType,
                                    isVideo = isVideo
                                )
                            }
                            val idx = siblings.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
                            activeMediaPlayer = PlayableMediaRequest(
                                uri = Uri.fromFile(item.file),
                                title = item.name,
                                subtitle = currentDir.name,
                                mimeType = item.mimeType,
                                isVideo = isVideo,
                                playlist = playlist,
                                initialIndex = idx
                            )
                        }
                        else -> {
                            DeviceStorageBrowser.openFileWithSystem(context, item).onFailure {
                                viewModel.showMessage("No app found to open '${item.name}'")
                            }
                        }
                    }
                }

                val onBackupToTelegram: (DeviceFileItem) -> Unit = { item ->
                    if (!state.settings.isTelegramConfigured) {
                        viewModel.showMessage("Connect Telegram in Cloud tab first")
                    } else {
                        viewModel.uploadFiles(listOf(Uri.fromFile(item.file)), toVault = false)
                    }
                }

                val onShareItem: (DeviceFileItem) -> Unit = { item ->
                    DeviceStorageBrowser.shareFileWithSystem(context, item).onFailure {
                        viewModel.showMessage("Could not share '${item.name}'")
                    }
                }

                val onRequestDelete: (DeviceFileItem) -> Unit = { item ->
                    if (state.settings.confirmBeforeDelete) {
                        pendingDeleteDeviceItem = item
                    } else {
                        performDelete(item)
                    }
                }

                if (isLoadingDir && deviceItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 112.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.onBackground)
                    }
                } else if (deviceItems.isEmpty()) {
                    EmptyDeviceFolderState(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 112.dp)
                    )
                } else if (isGrid) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val cols = when {
                            maxWidth >= 840.dp -> 5
                            maxWidth >= 560.dp -> 4
                            else -> 3
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(cols),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 6.dp,
                                bottom = 116.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(deviceItems, key = { it.path }) { item ->
                                DeviceFileGridTile(
                                    item = item,
                                    showExtensions = state.settings.showFileExtensions,
                                    isDark = glass.isDark,
                                    onClick = { onItemClick(item) },
                                    onBackupToTelegram = { onBackupToTelegram(item) },
                                    onShare = { onShareItem(item) },
                                    onRename = { renamingDeviceItem = item },
                                    onDetails = { detailsDeviceItem = item },
                                    onDelete = { onRequestDelete(item) }
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = 116.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("device_files_list")
                    ) {
                        items(deviceItems, key = { it.path }) { item ->
                            DeviceFileListCard(
                                item = item,
                                showExtensions = state.settings.showFileExtensions,
                                isDark = glass.isDark,
                                onClick = { onItemClick(item) },
                                onBackupToTelegram = { onBackupToTelegram(item) },
                                onShare = { onShareItem(item) },
                                onRename = { renamingDeviceItem = item },
                                onDetails = { detailsDeviceItem = item },
                                onDelete = { onRequestDelete(item) }
                            )
                        }
                    }
                }
            }
        } else {
            // Filtered Library View (when opened via Home -> Music/Starred or Tools -> Large files)
            FilteredCloudCollectionView(
                state = state,
                viewModel = viewModel,
                onExportFile = onExportFile,
                onOpenSort = { showSortSheet = true }
            )
        }
    }

    // Sort By Bottom Sheet — exact match to Screenshot #4
    if (showSortSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSortSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Sort by",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                listOf(
                    "NAME" to "Name",
                    "DATE" to "Date modified",
                    "SIZE" to "Size",
                    "TYPE" to "Type"
                ).forEach { (key, label) ->
                    val active = state.settings.sortBy == key
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val nextAsc = if (active) !state.settings.sortAsc else (key == "NAME")
                                viewModel.setSort(key, nextAsc)
                                showSortSheet = false
                            }
                            .padding(vertical = 15.dp)
                            .testTag("sort_option_${key.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (active) {
                            Icon(
                                imageVector = if (state.settings.sortAsc) {
                                    Icons.Rounded.ArrowUpward
                                } else {
                                    Icons.Rounded.ArrowDownward
                                },
                                contentDescription = if (state.settings.sortAsc) "Ascending" else "Descending",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Show folders first",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = state.settings.showFoldersFirst,
                        onCheckedChange = viewModel::setShowFoldersFirst,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = if (glass.isDark) TelefyInk else Color.White,
                            checkedTrackColor = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.testTag("sort_show_folders_first_switch")
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    renamingDeviceItem?.let { item ->
        RenameDialog(
            title = if (item.isDirectory) "Rename folder" else "Rename file",
            initialValue = item.name,
            onDismiss = { renamingDeviceItem = null },
            onConfirm = { newName ->
                renamingDeviceItem = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        DeviceStorageBrowser.renameDeviceItem(item, newName)
                    }
                    res.onSuccess {
                        viewModel.showMessage("Renamed to '$newName'")
                        reloadNonce++
                    }.onFailure { err ->
                        viewModel.showMessage(err.message ?: "Rename failed")
                    }
                }
            }
        )
    }

    detailsDeviceItem?.let { item ->
        AlertDialog(
            onDismissRequest = { detailsDeviceItem = null },
            title = { Text(item.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Type: ${if (item.isDirectory) "Folder" else item.mimeType}")
                    if (!item.isDirectory) {
                        Text("Size: ${Formatters.formatBytes(item.sizeBytes)}")
                    }
                    Text("Modified: ${Formatters.formatDateTime(item.lastModifiedMs)}")
                    Text(
                        text = "Path: ${item.path}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { detailsDeviceItem = null }) {
                    Text("Close")
                }
            }
        )
    }

    pendingDeleteDeviceItem?.let { item ->
        ConfirmDeleteDialog(
            title = "Delete '${item.name}'?",
            message = if (item.isDirectory) {
                "This folder and all files inside it will be permanently deleted from device storage."
            } else {
                "This file will be permanently deleted from device storage."
            },
            confirmLabel = "Delete",
            onConfirm = {
                pendingDeleteDeviceItem = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        DeviceStorageBrowser.deleteDeviceItem(item)
                    }
                    res.onSuccess {
                        viewModel.showMessage("Deleted '${item.name}'")
                        reloadNonce++
                    }.onFailure { err ->
                        viewModel.showMessage(err.message ?: "Could not delete item")
                    }
                }
            },
            onDismiss = { pendingDeleteDeviceItem = null }
        )
    }

    activeMediaPlayer?.let { req ->
        DeviceMediaPlayerDialog(
            request = req,
            onClose = { activeMediaPlayer = null }
        )
    }
}

@Composable
private fun AllFilesPermissionPrompt(
    onGrantAccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(shape = RoundedCornerShape(28.dp), elevated = true)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.FolderOpen,
                            contentDescription = "All files access",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Text(
                    text = "Allow all files access",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Grant access so Telefy can display and manage every folder and file in your internal storage.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onGrantAccess,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk,
                        contentColor = if (glass.isDark) TelefyInk else Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("grant_all_files_access_button")
                ) {
                    Text(
                        text = "Allow all files access",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyDeviceFolderState(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Transparent,
                modifier = Modifier
                    .size(72.dp)
                    .liquidGlass(shape = CircleShape, elevated = true)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.FolderOpen,
                        contentDescription = "Empty folder",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Text(
                text = "This folder is empty",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

@Composable
private fun DeviceFileListCard(
    item: DeviceFileItem,
    showExtensions: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    onBackupToTelegram: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDetails: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val displayTitle = if (item.isDirectory) {
        item.name
    } else {
        Formatters.formatDisplayFileName(item.name, showExtensions)
    }
    val subtitle = if (item.isDirectory) {
        Formatters.formatShortDate(item.lastModifiedMs)
    } else {
        "${Formatters.formatBytes(item.sizeBytes)} • ${Formatters.formatShortDate(item.lastModifiedMs)}"
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(22.dp))
            .testTag("device_item_${item.name}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Soft gray rounded square icon well matching Screenshot #6
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (!item.isDirectory && item.category == FileCategory.IMAGE) {
                    AsyncImage(
                        model = item.file,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = deviceItemIcon(item),
                        contentDescription = item.name,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DeviceItemDropdownMenu(
                    expanded = menuExpanded,
                    isDirectory = item.isDirectory,
                    onDismiss = { menuExpanded = false },
                    onOpen = {
                        menuExpanded = false
                        onClick()
                    },
                    onBackupToTelegram = {
                        menuExpanded = false
                        onBackupToTelegram()
                    },
                    onShare = {
                        menuExpanded = false
                        onShare()
                    },
                    onRename = {
                        menuExpanded = false
                        onRename()
                    },
                    onDetails = {
                        menuExpanded = false
                        onDetails()
                    },
                    onDelete = {
                        menuExpanded = false
                        onDelete()
                    }
                )
            }
        }
    }
}

@Composable
private fun DeviceFileGridTile(
    item: DeviceFileItem,
    showExtensions: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    onBackupToTelegram: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDetails: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val displayTitle = if (item.isDirectory) {
        item.name
    } else {
        Formatters.formatDisplayFileName(item.name, showExtensions)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("device_grid_item_${item.name}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .liquidGlass(shape = RoundedCornerShape(22.dp))
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (!item.isDirectory && item.category == FileCategory.IMAGE) {
                    AsyncImage(
                        model = item.file,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = deviceItemIcon(item),
                            contentDescription = item.name,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Box(modifier = Modifier.align(Alignment.TopEnd)) {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More options",
                            tint = if (!item.isDirectory && item.category == FileCategory.IMAGE) {
                                Color.White
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DeviceItemDropdownMenu(
                        expanded = menuExpanded,
                        isDirectory = item.isDirectory,
                        onDismiss = { menuExpanded = false },
                        onOpen = {
                            menuExpanded = false
                            onClick()
                        },
                        onBackupToTelegram = {
                            menuExpanded = false
                            onBackupToTelegram()
                        },
                        onShare = {
                            menuExpanded = false
                            onShare()
                        },
                        onRename = {
                            menuExpanded = false
                            onRename()
                        },
                        onDetails = {
                            menuExpanded = false
                            onDetails()
                        },
                        onDelete = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = displayTitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

@Composable
private fun DeviceItemDropdownMenu(
    expanded: Boolean,
    isDirectory: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onBackupToTelegram: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDetails: () -> Unit,
    onDelete: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("Open") },
            leadingIcon = { Icon(Icons.Outlined.FolderOpen, contentDescription = null) },
            onClick = onOpen
        )
        if (!isDirectory) {
            DropdownMenuItem(
                text = { Text("Backup to Telegram") },
                leadingIcon = { Icon(Icons.Outlined.CloudUpload, contentDescription = null) },
                onClick = onBackupToTelegram
            )
            DropdownMenuItem(
                text = { Text("Share") },
                leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                onClick = onShare
            )
        }
        DropdownMenuItem(
            text = { Text("Rename") },
            leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null) },
            onClick = onRename
        )
        DropdownMenuItem(
            text = { Text("Details") },
            leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
            onClick = onDetails
        )
        DropdownMenuItem(
            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
            leadingIcon = {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            onClick = onDelete
        )
    }
}

private fun deviceItemIcon(item: DeviceFileItem): ImageVector {
    if (item.isDirectory) return Icons.Outlined.Folder
    return when (item.category) {
        FileCategory.VIDEO -> Icons.Outlined.VideoFile
        FileCategory.AUDIO -> Icons.Outlined.AudioFile
        FileCategory.PDF -> Icons.Outlined.PictureAsPdf
        FileCategory.TEXT -> Icons.Outlined.Description
        FileCategory.APP -> Icons.Outlined.Android
        FileCategory.ARCHIVE -> Icons.Outlined.FolderZip
        else -> Icons.Outlined.InsertDriveFile
    }
}

@Composable
private fun FilteredCloudCollectionView(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    onExportFile: (DisplayFile) -> Unit,
    onOpenSort: () -> Unit
) {
    val context = LocalContext.current
    val chunksBaseDir = remember(context) { File(context.filesDir, "chunks") }
    val glass = LocalLiquidGlass.current
    val circleBg = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk
    val circleFg = if (glass.isDark) TelefyInk else Color.White

    var renamingFile by remember { mutableStateOf<DisplayFile?>(null) }
    var movingSingleFile by remember { mutableStateOf<DisplayFile?>(null) }
    val isAudioView = state.driveFilter == DriveFilter.AUDIO
    var hasAudioAccess by remember { mutableStateOf(DeviceMediaStoreLoader.hasAudioPermission(context)) }
    var deviceAudio by remember { mutableStateOf<List<DeviceAudioItem>>(emptyList()) }
    var loadingAudio by remember { mutableStateOf(false) }
    var activeAudioPlayer by remember { mutableStateOf<PlayableMediaRequest?>(null) }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioAccess = granted || DeviceMediaStoreLoader.hasAudioPermission(context)
    }

    LaunchedEffect(isAudioView, hasAudioAccess, state.settings.sortAsc) {
        if (isAudioView && hasAudioAccess) {
            loadingAudio = true
            deviceAudio = DeviceMediaStoreLoader.loadDeviceAudio(context, sortAsc = state.settings.sortAsc)
            loadingAudio = false
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = { viewModel.setDriveFilter(DriveFilter.ALL) },
                shape = CircleShape,
                color = circleBg,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("collection_back_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Internal Storage",
                        tint = circleFg,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            Text(
                text = if (isAudioView) "Music" else state.driveFilter.label,
                fontSize = 26.sp,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                onClick = onOpenSort,
                shape = CircleShape,
                color = circleBg,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = "Sort",
                        tint = circleFg,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }

        if (isAudioView && !hasAudioAccess && state.visibleFiles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 112.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(shape = RoundedCornerShape(28.dp), elevated = true)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AudioFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Allow music & audio access",
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Grant audio permission to browse and play songs stored on your device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = {
                                audioPermLauncher.launch(DeviceMediaStoreLoader.requiredAudioPermission())
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = circleBg,
                                contentColor = circleFg
                            ),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Allow music access")
                        }
                    }
                }
            }
        } else if (state.visibleFiles.isEmpty() && (!isAudioView || (deviceAudio.isEmpty() && !loadingAudio))) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 112.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isAudioView) "No music files found yet" else "No matching items yet",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 116.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isAudioView && loadingAudio && deviceAudio.isEmpty()) {
                    item(key = "audio_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                if (isAudioView && deviceAudio.isNotEmpty()) {
                    item(key = "device_music_header") {
                        Text(
                            text = "On this device (${deviceAudio.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    items(deviceAudio, key = { "dev_audio_${it.id}" }) { track ->
                        Surface(
                            onClick = {
                                val playlist = deviceAudio.map { item ->
                                    PlayableMediaRequest(
                                        uri = item.uri,
                                        title = item.title,
                                        subtitle = item.artist,
                                        mimeType = item.mimeType,
                                        isVideo = false
                                    )
                                }
                                val idx = deviceAudio.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                activeAudioPlayer = PlayableMediaRequest(
                                    uri = track.uri,
                                    title = track.title,
                                    subtitle = track.artist,
                                    mimeType = track.mimeType,
                                    isVideo = false,
                                    playlist = playlist,
                                    initialIndex = idx
                                )
                            },
                            shape = RoundedCornerShape(22.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(shape = RoundedCornerShape(22.dp))
                                .testTag("device_audio_${track.id}")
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
                                        imageVector = Icons.Outlined.AudioFile,
                                        contentDescription = track.title,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val durText = if (track.durationMs > 0L) {
                                        " · ${DeviceMediaStoreLoader.formatDuration(track.durationMs)}"
                                    } else ""
                                    Text(
                                        text = "${track.artist}$durText",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (!state.settings.isTelegramConfigured) {
                                            viewModel.showMessage("Connect Telegram in Cloud tab first")
                                        } else {
                                            viewModel.uploadFiles(listOf(track.uri), toVault = false)
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CloudUpload,
                                        contentDescription = "Back up ${track.title} to Telegram",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    if (state.visibleFiles.isNotEmpty()) {
                        item(key = "cloud_music_header") {
                            Text(
                                text = "In cloud library (${state.visibleFiles.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp)
                            )
                        }
                    }
                }
                items(state.visibleFiles, key = { "cloud_${it.entity.id}" }) { file ->
                    val thumbFile = remember(file.entity.id, file.entity.thumbnailLocalPath, file.entity.chunkCount) {
                        if (file.category == FileCategory.IMAGE) {
                            resolveDisplayThumbnailFile(chunksBaseDir, file.entity)
                        } else null
                    }
                    FileCardItem(
                        file = file,
                        thumbnailFile = thumbFile,
                        isGrid = false,
                        isSelected = file.entity.id in state.selectedFileIds,
                        isTrashView = state.driveFilter == DriveFilter.TRASH,
                        showFileExtensions = state.settings.showFileExtensions,
                        onClick = { viewModel.openPreview(file, state.visibleFiles) },
                        onLongClick = { viewModel.toggleFileSelection(file.entity.id) },
                        onRename = { renamingFile = file },
                        onToggleStar = { viewModel.toggleFileStar(file) },
                        onMove = { movingSingleFile = file },
                        onMoveToVault = { viewModel.moveFileToVault(file) },
                        onExport = { onExportFile(file) },
                        onTrashOrRestore = { viewModel.deleteOrTrashFile(file) },
                        onDeletePermanently = { viewModel.deleteSingleFilePermanently(file) }
                    )
                }
            }
        }
    }

    activeAudioPlayer?.let { req ->
        DeviceMediaPlayerDialog(
            request = req,
            onClose = { activeAudioPlayer = null }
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
}

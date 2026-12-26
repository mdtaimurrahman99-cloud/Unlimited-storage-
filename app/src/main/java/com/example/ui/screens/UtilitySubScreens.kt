package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.LocalLiquidGlass
import com.example.ui.theme.TelefyInk
import com.example.ui.theme.liquidGlass
import com.example.ui.utils.FileCategory
import com.example.ui.utils.Formatters
import com.example.ui.utils.resolveDisplayThumbnailFile
import com.example.ui.viewmodel.DisplayFile
import com.example.ui.viewmodel.DuplicateGroup
import com.example.ui.viewmodel.TelefyUiState
import com.example.ui.viewmodel.TelefyViewModel
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DuplicatesScreen(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val glass = LocalLiquidGlass.current
    val context = LocalContext.current
    val chunksBaseDir = remember(context) { File(context.filesDir, "chunks") }
    var pendingConfirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    val groups = state.duplicateGroups
    val totalReclaimable = state.duplicateReclaimableBytes

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        SubScreenTopBar(
            title = "Duplicates",
            subtitle = "${groups.size} sets · ${Formatters.formatBytes(totalReclaimable)} reclaimable",
            onBack = onBack,
            trailingAction = {
                Surface(
                    onClick = {
                        viewModel.rebuildFileIndex()
                    },
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlass(shape = CircleShape, elevated = true)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Rescan duplicates",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        )

        if (groups.isEmpty()) {
            EmptyUtilityState(
                icon = Icons.Outlined.ContentCopy,
                title = "No duplicates found",
                subtitle = "Exact SHA-256 duplicate copies in your library will appear here so you can safely keep one."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                item(key = "remove_all_cta") {
                    Surface(
                        onClick = {
                            if (state.settings.confirmBeforeDelete) {
                                pendingConfirm = "Remove all extra copies?" to { viewModel.removeAllExtraDuplicates() }
                            } else {
                                viewModel.removeAllExtraDuplicates()
                            }
                        },
                        shape = CircleShape,
                        color = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("duplicates_remove_all_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 22.dp, end = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Remove all extra copies · ${Formatters.formatBytes(totalReclaimable)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                color = if (glass.isDark) TelefyInk else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(if (glass.isDark) TelefyInk else Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = null,
                                    tint = if (glass.isDark) Color.White else TelefyInk,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }

                items(groups, key = { it.sha256 }) { group ->
                    DuplicateGroupCard(
                        group = group,
                        chunksBaseDir = chunksBaseDir,
                        showFileExtensions = state.settings.showFileExtensions,
                        onKeepOne = {
                            if (state.settings.confirmBeforeDelete) {
                                pendingConfirm = "Keep one copy?" to { viewModel.keepOneInDuplicateGroup(group) }
                            } else {
                                viewModel.keepOneInDuplicateGroup(group)
                            }
                        },
                        onDeleteSingle = { file ->
                            if (state.settings.confirmBeforeDelete) {
                                pendingConfirm = "Remove '${file.displayName}'?" to { viewModel.deleteOrTrashFile(file) }
                            } else {
                                viewModel.deleteOrTrashFile(file)
                            }
                        },
                        onOpenFile = { file -> viewModel.openPreview(file, group.files) }
                    )
                }
            }
        }
    }

    pendingConfirm?.let { (title, action) ->
        ConfirmDeleteDialog(
            title = title,
            message = if (state.settings.useRecycleBin) {
                "Removed copies will move to Recycle bin for 30 days."
            } else {
                "Removed copies will be deleted permanently."
            },
            confirmLabel = if (state.settings.useRecycleBin) "Move to bin" else "Delete",
            onConfirm = action,
            onDismiss = { pendingConfirm = null }
        )
    }
}

@Composable
private fun DuplicateGroupCard(
    group: DuplicateGroup,
    chunksBaseDir: File,
    showFileExtensions: Boolean,
    onKeepOne: () -> Unit,
    onDeleteSingle: (DisplayFile) -> Unit,
    onOpenFile: (DisplayFile) -> Unit
) {
    val sampleSize = group.files.firstOrNull()?.entity?.sizeBytes ?: 0L
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(24.dp))
    ) {
        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${group.files.size} copies · ${Formatters.formatBytes(sampleSize)} each",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "SHA-256 ${group.sha256.take(10)}…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    onClick = onKeepOne,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.height(48.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Keep one",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
            group.files.forEachIndexed { idx, file ->
                val thumbFile = remember(file.entity.id, file.entity.thumbnailLocalPath) {
                    if (file.category == FileCategory.IMAGE && !file.entity.isEncrypted) {
                        resolveDisplayThumbnailFile(chunksBaseDir, file.entity)
                    } else null
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { onOpenFile(file) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(46.dp)
                    ) {
                        if (thumbFile != null) {
                            AsyncImage(
                                model = thumbFile,
                                contentDescription = file.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = Formatters.formatDisplayFileName(file.displayName, showFileExtensions),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (idx == 0) "Original • ${Formatters.formatShortDate(file.entity.createdAt)}"
                            else "Duplicate • ${Formatters.formatShortDate(file.entity.createdAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDeleteSingle(file) }) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete copy",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RecycleBinScreen(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val glass = LocalLiquidGlass.current
    var pendingConfirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    val files = state.trashedFiles
    val folders = state.trashedFolders
    val totalCount = files.size + folders.size
    val totalBytes = files.sumOf { it.entity.sizeBytes }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        SubScreenTopBar(
            title = "Recycle bin",
            subtitle = "$totalCount items · ${Formatters.formatBytes(totalBytes)}",
            onBack = onBack,
            trailingAction = {
                if (totalCount > 0) {
                    Surface(
                        onClick = {
                            if (state.settings.confirmBeforeDelete) {
                                pendingConfirm = "Empty recycle bin?" to { viewModel.emptyTrash() }
                            } else {
                                viewModel.emptyTrash()
                            }
                        },
                        shape = CircleShape,
                        color = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("recycle_bin_empty_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteSweep,
                                contentDescription = "Empty recycle bin",
                                tint = if (glass.isDark) TelefyInk else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        )

        if (totalCount == 0) {
            EmptyUtilityState(
                icon = Icons.Outlined.AutoDelete,
                title = "Recycle bin is empty",
                subtitle = "Deleted items stay here for 30 days before you remove them permanently."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                item(key = "restore_everything") {
                    Surface(
                        onClick = viewModel::restoreAllTrash,
                        shape = RoundedCornerShape(22.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(shape = RoundedCornerShape(22.dp))
                            .testTag("recycle_bin_restore_all")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.RestoreFromTrash,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Restore everything",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Return all $totalCount item(s) to your library",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                items(folders, key = { "trash_folder_${it.id}" }) { folder ->
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(shape = RoundedCornerShape(22.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Folder, contentDescription = null)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Folder · ${Formatters.trashDaysRemaining(folder.updatedAt)} days left",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { viewModel.restoreSingleFolder(folder) }) {
                                Icon(Icons.Outlined.RestoreFromTrash, contentDescription = "Restore folder")
                            }
                            IconButton(
                                onClick = {
                                    if (state.settings.confirmBeforeDelete) {
                                        pendingConfirm = "Delete '${folder.name}' forever?" to {
                                            viewModel.deleteSingleFolderPermanently(folder)
                                        }
                                    } else {
                                        viewModel.deleteSingleFolderPermanently(folder)
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete permanently",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                items(files, key = { "trash_file_${it.entity.id}" }) { file ->
                    val daysLeft = Formatters.trashDaysRemaining(file.entity.trashedAt ?: file.entity.updatedAt)
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(shape = RoundedCornerShape(22.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Description, contentDescription = null)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = Formatters.formatDisplayFileName(file.displayName, state.settings.showFileExtensions),
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${Formatters.formatBytes(file.entity.sizeBytes)} · $daysLeft days left",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { viewModel.restoreSingleFile(file) }) {
                                Icon(Icons.Outlined.RestoreFromTrash, contentDescription = "Restore file")
                            }
                            IconButton(
                                onClick = {
                                    if (state.settings.confirmBeforeDelete) {
                                        pendingConfirm = "Delete '${file.displayName}' forever?" to {
                                            viewModel.deleteSingleFilePermanently(file)
                                        }
                                    } else {
                                        viewModel.deleteSingleFilePermanently(file)
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete permanently",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingConfirm?.let { (title, action) ->
        ConfirmDeleteDialog(
            title = title,
            message = "This permanently removes the selected item(s) from this device index.",
            confirmLabel = "Delete forever",
            onConfirm = action,
            onDismiss = { pendingConfirm = null }
        )
    }
}

@Composable
fun HiddenFilesScreen(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    var pendingConfirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    val hiddenFiles = state.hiddenFiles
    val hiddenFolders = state.hiddenFolders
    val totalCount = hiddenFiles.size + hiddenFolders.size
    val totalBytes = hiddenFiles.sumOf { it.entity.sizeBytes }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        SubScreenTopBar(
            title = "Hidden files",
            subtitle = "$totalCount items · ${Formatters.formatBytes(totalBytes)}",
            onBack = onBack,
            trailingAction = {
                Surface(
                    onClick = { viewModel.rebuildFileIndex() },
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlass(shape = CircleShape, elevated = true)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh hidden files",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            item(key = "hidden_toggle") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(shape = RoundedCornerShape(22.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Show hidden files in browser",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Applies to dot-prefixed files and folders inside Telefy's library.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = state.settings.showHiddenFiles,
                            onCheckedChange = viewModel::setShowHiddenFiles,
                            modifier = Modifier.testTag("hidden_files_browser_switch")
                        )
                    }
                }
            }

            if (totalCount == 0) {
                item(key = "hidden_empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 56.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Transparent,
                            modifier = Modifier
                                .size(84.dp)
                                .liquidGlass(shape = CircleShape, elevated = true)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.VisibilityOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        Text(
                            text = "No hidden dot-files",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Files or folders whose names start with a dot (.) inside Telefy will show here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(hiddenFolders, key = { "hidden_folder_${it.id}" }) { folder ->
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(shape = RoundedCornerShape(22.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Folder, contentDescription = null)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(folder.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Hidden folder", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(
                                onClick = {
                                    if (state.settings.confirmBeforeDelete) {
                                        pendingConfirm = "Delete '${folder.name}'?" to { viewModel.deleteOrTrashFolder(folder) }
                                    } else {
                                        viewModel.deleteOrTrashFolder(folder)
                                    }
                                }
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete hidden folder", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                items(hiddenFiles, key = { "hidden_file_${it.entity.id}" }) { file ->
                    Surface(
                        onClick = { viewModel.openPreview(file, hiddenFiles) },
                        shape = RoundedCornerShape(22.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(shape = RoundedCornerShape(22.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Description, contentDescription = null)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(file.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${Formatters.formatBytes(file.entity.sizeBytes)} · ${Formatters.formatShortDate(file.entity.updatedAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (state.settings.confirmBeforeDelete) {
                                        pendingConfirm = "Delete '${file.displayName}'?" to { viewModel.deleteOrTrashFile(file) }
                                    } else {
                                        viewModel.deleteOrTrashFile(file)
                                    }
                                }
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete hidden file", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    pendingConfirm?.let { (title, action) ->
        ConfirmDeleteDialog(
            title = title,
            message = if (state.settings.useRecycleBin) "Item will move to Recycle bin." else "This cannot be undone.",
            onConfirm = action,
            onDismiss = { pendingConfirm = null }
        )
    }
}

private data class InstalledAppEntry(
    val packageName: String,
    val label: String,
    val versionName: String,
    val apkSizeBytes: Long,
    val sourceDir: String,
    val isSystem: Boolean,
    val iconBitmap: ImageBitmap?
)

@Composable
fun InstalledAppsScreen(
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    isCloudConnected: Boolean = false,
    onUploadApk: (Uri) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<InstalledAppEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var uploadingPkg by remember { mutableStateOf<String?>(null) }

    val apkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onUploadApk(uri)
            onShowMessage(
                if (isCloudConnected) "Uploading APK to Telegram Cloud…"
                else "Added APK to local library (connect Telegram to sync)"
            )
        }
    }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            loadLaunchableApps(context)
        }
        loading = false
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        SubScreenTopBar(
            title = "Apps",
            subtitle = if (loading) "Loading apps…" else "${apps.size} launchable apps",
            onBack = onBack
        )

        Surface(
            onClick = { apkPickerLauncher.launch(arrayOf("application/vnd.android.package-archive", "*/*")) },
            shape = RoundedCornerShape(22.dp),
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .liquidGlass(shape = RoundedCornerShape(22.dp), elevated = true)
                .testTag("pick_apk_file_button")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudUpload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Upload APK file from storage",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (isCloudConnected) "Send straight to your Telegram Bot channel" else "Save locally or connect a Telegram Bot to sync",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        when {
            loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            apps.isEmpty() -> {
                EmptyUtilityState(
                    icon = Icons.Outlined.PhoneAndroid,
                    title = "No apps found",
                    subtitle = "Only launchable apps visible via Android's scoped package filter are listed."
                )
            }
            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(apps, key = { it.packageName }) { app ->
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(shape = RoundedCornerShape(22.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (app.iconBitmap != null) {
                                        Image(
                                            bitmap = app.iconBitmap,
                                            contentDescription = app.label,
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                    } else {
                                        Icon(Icons.Outlined.PhoneAndroid, contentDescription = null)
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (app.isSystem) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant
                                            ) {
                                                Text(
                                                    text = "System",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "v${app.versionName} · ${Formatters.formatBytes(app.apkSizeBytes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                IconButton(
                                    enabled = uploadingPkg != app.packageName,
                                    onClick = {
                                        uploadingPkg = app.packageName
                                        scope.launch {
                                            val res = prepareApkUploadFile(context, app)
                                            uploadingPkg = null
                                            res.onSuccess { dest ->
                                                onUploadApk(Uri.fromFile(dest))
                                                onShowMessage(
                                                    if (isCloudConnected) "Uploading ${app.label} APK to Telegram…"
                                                    else "Saved ${app.label} APK to library (connect Telegram to sync)"
                                                )
                                            }.onFailure { err ->
                                                onShowMessage(err.localizedMessage ?: "Could not read APK file")
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("upload_app_apk_${app.packageName}")
                                ) {
                                    if (uploadingPkg == app.packageName) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.CloudUpload,
                                            contentDescription = "Upload ${app.label} APK to Cloud"
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        runCatching {
                                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                data = Uri.fromParts("package", app.packageName, null)
                                            }
                                            context.startActivity(intent)
                                        }.onFailure {
                                            onShowMessage("Could not open app settings")
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = "App info for ${app.label}"
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            val res = shareAppApk(context, app)
                                            res.onFailure {
                                                onShowMessage(it.localizedMessage ?: "Could not share APK")
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = "Share ${app.label} APK"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun loadLaunchableApps(context: Context): List<InstalledAppEntry> {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
    val seen = mutableSetOf<String>()
    return resolved.mapNotNull { info ->
        val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
        if (!seen.add(pkg)) return@mapNotNull null
        val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: return@mapNotNull null
        val pkgInfo = runCatching { pm.getPackageInfo(pkg, 0) }.getOrNull()
        val src = appInfo.sourceDir.orEmpty()
        val apkBytes = src.takeIf { it.isNotBlank() }?.let { File(it).takeIf(File::exists)?.length() } ?: 0L
        val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg)
        val iconBmp = runCatching { drawableToBitmap(pm.getApplicationIcon(appInfo)).asImageBitmap() }.getOrNull()
        InstalledAppEntry(
            packageName = pkg,
            label = label,
            versionName = pkgInfo?.versionName ?: "—",
            apkSizeBytes = apkBytes,
            sourceDir = src,
            isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
            iconBitmap = iconBmp
        )
    }.sortedBy { it.label.lowercase() }
}

private fun drawableToBitmap(drawable: Drawable): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        return Bitmap.createScaledBitmap(drawable.bitmap, 96, 96, true)
    }
    val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bmp
}

private suspend fun prepareApkUploadFile(context: Context, app: InstalledAppEntry): Result<File> =
    withContext(Dispatchers.IO) {
        runCatching {
            val src = File(app.sourceDir)
            require(src.exists() && src.canRead()) { "APK file cannot be read on this device." }
            val outDir = File(context.cacheDir, "apk_uploads").apply { mkdirs() }
            val safeName = app.label.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { app.packageName }
            val dest = File(outDir, "${safeName}_v${app.versionName}.apk")
            src.inputStream().use { input ->
                dest.outputStream().use { output -> input.copyTo(output, bufferSize = 64 * 1024) }
            }
            dest
        }
    }

private suspend fun shareAppApk(context: Context, app: InstalledAppEntry): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
        val src = File(app.sourceDir)
        require(src.exists() && src.canRead()) { "APK file cannot be read on this device." }
        val outDir = File(context.cacheDir, "shared_apks").apply { mkdirs() }
        val safeName = app.label.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { app.packageName }
        val dest = File(outDir, "${safeName}_v${app.versionName}.apk")
        src.inputStream().use { input ->
            dest.outputStream().use { output -> input.copyTo(output, bufferSize = 64 * 1024) }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", dest)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.android.package-archive"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share ${app.label} APK").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        withContext(Dispatchers.Main) {
            context.startActivity(chooser)
        }
    }
}

@Composable
private fun EmptyUtilityState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Transparent,
                modifier = Modifier
                    .size(88.dp)
                    .liquidGlass(shape = CircleShape, elevated = true)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Text(text = title, style = MaterialTheme.typography.headlineSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

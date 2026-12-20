package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.backup.FolderWatcher
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.TelegramAuthCard
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.PhotosBlue
import com.example.ui.theme.PhotosGreen
import com.example.ui.theme.PhotosPurple
import com.example.ui.theme.PhotosYellow
import com.example.ui.utils.Formatters
import com.example.ui.viewmodel.TelefyUiState
import com.example.ui.viewmodel.TelefyViewModel

@Composable
fun SettingsScreen(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    onAddWatchedFolder: () -> Unit,
    onPickGalleryMedia: () -> Unit,
    onExportIndexJson: () -> Unit,
    onImportIndexJson: () -> Unit,
    modifier: Modifier = Modifier
) {
    var botToken by remember { mutableStateOf(state.settings.telegramBotToken) }
    var chatId by remember { mutableStateOf(state.settings.telegramChatId) }
    var showToken by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }

    LaunchedEffect(state.settings.telegramBotToken, state.settings.telegramChatId) {
        if (botToken.isEmpty() && state.settings.telegramBotToken.isNotEmpty()) {
            botToken = state.settings.telegramBotToken
        }
        if (chatId.isEmpty() && state.settings.telegramChatId.isNotEmpty()) {
            chatId = state.settings.telegramChatId
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Backup & Storage", style = MaterialTheme.typography.headlineSmall)
        }

        // Google Photos–style Storage Usage Breakdown Meter
        item {
            val isTelegramApi = state.settings.isTelegramConfigured
            val isPhoneConnected = state.settings.telegramSessionConnected
            val totalUsed = state.totalDriveBytes.coerceAtLeast(1L)
            val photosFrac = (state.photosBytes.toFloat() / totalUsed).coerceIn(0f, 1f)
            val videosFrac = (state.videosBytes.toFloat() / totalUsed).coerceIn(0f, 1f)
            val docsFrac = (state.docsBytes.toFloat() / totalUsed).coerceIn(0f, 1f)
            val vaultFrac = (state.vaultBytes.toFloat() / totalUsed).coerceIn(0f, 1f)

            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isTelegramApi) PhotosGreen.copy(alpha = 0.16f)
                                    else PhotosBlue.copy(alpha = 0.16f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isTelegramApi) Icons.Rounded.CloudDone else Icons.Rounded.Storage,
                                contentDescription = null,
                                tint = if (isTelegramApi) PhotosGreen else PhotosBlue
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    isTelegramApi -> "Telegram Bot Cloud Active"
                                    isPhoneConnected -> "Telegram Session + Local Cache"
                                    else -> "On-Device Storage"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${Formatters.formatBytes(state.totalDriveBytes)} used • ${state.totalChunksCount} chunk(s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Segmented Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (photosFrac > 0.01f) Box(Modifier.weight(photosFrac).fillMaxHeight().background(PhotosBlue))
                        if (videosFrac > 0.01f) Box(Modifier.weight(videosFrac).fillMaxHeight().background(PhotosPurple))
                        if (docsFrac > 0.01f) Box(Modifier.weight(docsFrac).fillMaxHeight().background(PhotosYellow))
                        if (vaultFrac > 0.01f) Box(Modifier.weight(vaultFrac).fillMaxHeight().background(PhotosGreen))
                    }

                    // Legend
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        StorageLegendDot(PhotosBlue, "Photos", Formatters.formatBytes(state.photosBytes))
                        StorageLegendDot(PhotosPurple, "Videos", Formatters.formatBytes(state.videosBytes))
                        StorageLegendDot(PhotosYellow, "Files", Formatters.formatBytes(state.docsBytes))
                        StorageLegendDot(PhotosGreen, "Locked", Formatters.formatBytes(state.vaultBytes))
                    }
                }
            }
        }

        // Device Folder Auto-Upload (Zero-Permission SAF Folder Access)
        item {
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(PhotosGreen.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = PhotosGreen
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Device Folder Auto-Upload",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (state.settings.watchedFolderUris.isEmpty()) {
                                    "Grant Camera / Pictures folder access once"
                                } else {
                                    val lastTxt = if (state.settings.lastWatchedFolderScanAt > 0L) {
                                        " • Last scan ${Formatters.formatDateTime(state.settings.lastWatchedFolderScanAt)}"
                                    } else ""
                                    "${state.settings.watchedFolderUris.size} folder(s) watched$lastTxt"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-upload new photos",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "New camera or saved photos auto-upload to Telegram when you open or return to the app",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.settings.autoUploadWatchedFolders,
                            onCheckedChange = viewModel::setAutoUploadWatchedFolders,
                            modifier = Modifier.testTag("auto_upload_watched_switch")
                        )
                    }

                    if (state.settings.watchedFolderUris.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.settings.watchedFolderUris.forEach { uriStr ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.FolderOpen,
                                            contentDescription = null,
                                            tint = PhotosBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = FolderWatcher.extractFolderDisplayName(uriStr),
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = { viewModel.removeWatchedFolder(uriStr) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove folder",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.isScanningFolders) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = state.folderScanProgressText.ifBlank { "Scanning folders..." },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            LinearProgressIndicator(
                                progress = { state.folderScanFraction.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onAddWatchedFolder,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_watched_folder_button")
                        ) {
                            Icon(Icons.Rounded.CreateNewFolder, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Folder", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { viewModel.scanWatchedFolders(silent = false) },
                            enabled = !state.isScanningFolders && state.settings.watchedFolderUris.isNotEmpty(),
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("scan_watched_folders_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Scan Now", maxLines = 1)
                        }
                    }
                }
            }
        }

        // All Photos Backup Card
        item {
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        state.isBackingUpAll -> MaterialTheme.colorScheme.primaryContainer
                                        state.pendingBackupCount > 0 -> PhotosYellow.copy(alpha = 0.2f)
                                        else -> PhotosGreen.copy(alpha = 0.16f)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when {
                                    state.isBackingUpAll -> Icons.Rounded.CloudUpload
                                    state.pendingBackupCount > 0 -> Icons.Rounded.CloudQueue
                                    else -> Icons.Rounded.CloudDone
                                },
                                contentDescription = null,
                                tint = when {
                                    state.isBackingUpAll -> MaterialTheme.colorScheme.primary
                                    state.pendingBackupCount > 0 -> PhotosYellow
                                    else -> PhotosGreen
                                }
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "All Photos Backup",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${state.backedUpCount} backed up • ${state.pendingBackupCount} waiting",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-backup photos",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (state.settings.autoBackupEnabled) {
                                    "Automatically backs up new media to Telegram"
                                } else {
                                    "Manual one-tap backup enabled"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.settings.autoBackupEnabled,
                            onCheckedChange = viewModel::setAutoBackupEnabled,
                            modifier = Modifier.testTag("auto_backup_switch")
                        )
                    }

                    if (state.isBackingUpAll) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = state.backupAllProgressText.ifBlank { "Uploading photos..." },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            LinearProgressIndicator(
                                progress = { state.backupAllFraction.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.backupAllPhotos(silent = false) },
                            enabled = !state.isBackingUpAll,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_backup_all_button")
                        ) {
                            Icon(Icons.Rounded.CloudUpload, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (state.isBackingUpAll) "Backing up..." else "Back up all photos",
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onPickGalleryMedia,
                            shape = CircleShape,
                            modifier = Modifier.testTag("settings_pick_photos_button")
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pick photos", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Telegram Channel Auto-Sync (Import Existing Photos)
        item {
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(PhotosBlue.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (state.isSyncingFromTelegram) Icons.Rounded.CloudSync else Icons.Rounded.CloudDownload,
                                contentDescription = null,
                                tint = PhotosBlue
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sync Existing Channel Photos",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (state.settings.lastTelegramSyncAt > 0L) {
                                    "Last synced: ${Formatters.formatDateTime(state.settings.lastTelegramSyncAt)}"
                                } else {
                                    "Pull photos already stored in your Telegram channel"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-sync on app open",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Automatically fetches new channel photos when opened",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.settings.autoSyncTelegramOnOpen,
                            onCheckedChange = viewModel::setAutoSyncTelegramOnOpen,
                            modifier = Modifier.testTag("auto_sync_tg_switch")
                        )
                    }

                    if (state.isSyncingFromTelegram) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = state.syncFromTelegramProgressText.ifBlank { "Checking Telegram channel..." },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            LinearProgressIndicator(
                                progress = { state.syncFromTelegramFraction.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Note: Telegram Bot API automatically delivers recent posts (last 24h). " +
                                "To bring older photos into the app without creating duplicates in your channel, " +
                                "forward them once to your bot DM and tap Sync below — they will appear under their original date.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }

                    Button(
                        onClick = { viewModel.syncFromTelegramChannel(silent = false) },
                        enabled = !state.isSyncingFromTelegram,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_sync_channel_button")
                    ) {
                        Icon(Icons.Rounded.CloudSync, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (state.isSyncingFromTelegram) "Syncing..." else "Sync from Telegram Channel",
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Telegram Phone + OTP Login Card (NO Google Login!)
        item {
            TelegramAuthCard(
                settings = state.settings,
                otpState = state.telegramOtpState,
                onSendOtp = viewModel::sendTelegramOtp,
                onVerifyOtp = viewModel::verifyTelegramOtp,
                onResendOtp = viewModel::resendTelegramOtp,
                onEditPhone = viewModel::editTelegramPhone,
                onSwitchStorageTarget = viewModel::switchTelegramStorageTarget,
                onLogoutTelegram = viewModel::logoutTelegramAccount
            )
        }

        // Backup Quality (Storage Saver vs Original)
        item {
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.PhotoSizeSelectLarge, contentDescription = null, tint = PhotosBlue)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Storage Saver Compression", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (state.settings.compressPhotosOnUpload) {
                                "Saves space with crisp 2048px JPEG (85%)"
                            } else {
                                "Backing up full Original quality bytes"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.settings.compressPhotosOnUpload,
                        onCheckedChange = viewModel::setCompressPhotosOnUpload,
                        modifier = Modifier.testTag("photo_compression_switch")
                    )
                }
            }
        }

        // Appearance Toggle
        item {
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dark Theme", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (state.settings.isDarkTheme) "Obsidian charcoal dark mode" else "Clean white daylight mode",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.settings.isDarkTheme,
                        onCheckedChange = viewModel::toggleDarkTheme,
                        modifier = Modifier.testTag("theme_toggle_switch")
                    )
                }
            }
        }

        // Large File Chunking Engine
        item {
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Splitscreen, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Large File Chunking", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Splits files above threshold for 2GB+ & Telegram Bot limits.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            1 to "1 MB",
                            5 to "5 MB",
                            10 to "10 MB",
                            20 to "20 MB (TG)",
                            50 to "50 MB",
                            500 to "500 MB"
                        ).forEach { (mb, label) ->
                            FilterChip(
                                selected = state.settings.chunkSizeMb == mb,
                                onClick = { viewModel.setChunkSizeMb(mb) },
                                shape = CircleShape,
                                label = { Text(label) },
                                modifier = Modifier.testTag("chunk_chip_$mb")
                            )
                        }
                    }
                }
            }
        }

        // Locked Folder Auto-Lock Timer
        item {
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LockClock, null, tint = PhotosGreen)
                        Spacer(Modifier.width(10.dp))
                        Text("Locked Folder Auto-Lock", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(30 to "30s", 60 to "1 min", 300 to "5 min", 0 to "Never").forEach { (sec, label) ->
                            FilterChip(
                                selected = state.settings.vaultAutoLockSeconds == sec,
                                onClick = { viewModel.setVaultAutoLockSeconds(sec) },
                                shape = CircleShape,
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        // Telegram Bot Credentials
        item {
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Telegram Bot API", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { showGuide = !showGuide }) {
                            Icon(Icons.Rounded.HelpOutline, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Guide")
                            Icon(if (showGuide) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
                        }
                    }

                    AnimatedVisibility(visible = showGuide) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "1. Message @BotFather and run /newbot to copy your Bot Token.\n" +
                                    "2. Create a private Channel and add your bot as Admin.\n" +
                                    "3. Paste the Channel username (@my_backup) or ID (-100xxxxxxxxxx).",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = botToken,
                        onValueChange = { botToken = it },
                        label = { Text("Bot Token") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showToken = !showToken }) {
                                Icon(if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Toggle token")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("telegram_token_input")
                    )

                    OutlinedTextField(
                        value = chatId,
                        onValueChange = { chatId = it },
                        label = { Text("Channel / Chat ID") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("telegram_chat_input")
                    )

                    state.telegramTestResult?.let { res ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (res.ok) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = if (res.ok) EmeraldTertiary else CoralError,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(res.message, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.saveTelegramCredentials(botToken, chatId) },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_telegram_button")
                        ) {
                            Icon(Icons.Rounded.Save, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save")
                        }
                        OutlinedButton(
                            onClick = { viewModel.testTelegramConnection(botToken, chatId) },
                            enabled = !state.isTestingTelegram,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_telegram_button")
                        ) {
                            if (state.isTestingTelegram) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(6.dp))
                            }
                            Text("Test")
                        }
                    }

                    if (state.settings.isTelegramConfigured) {
                        TextButton(
                            onClick = {
                                botToken = ""
                                chatId = ""
                                viewModel.saveTelegramCredentials("", "")
                            }
                        ) {
                            Text("Clear Credentials (Local Storage)")
                        }
                    }
                }
            }
        }

        // Index JSON Backup & Restore
        item {
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Index Backup & Restore (.json)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Export your albums, captions, file metadata, and Telegram chunk mappings as JSON.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onExportIndexJson,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_index_button")
                        ) {
                            Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export")
                        }
                        OutlinedButton(
                            onClick = onImportIndexJson,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_index_button")
                        ) {
                            Icon(Icons.Rounded.UploadFile, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import")
                        }
                    }
                    OutlinedButton(
                        onClick = viewModel::sendBackupIndexToTelegram,
                        enabled = state.settings.isTelegramConfigured,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Send Index to Telegram")
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageLegendDot(color: Color, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = "$label $value",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

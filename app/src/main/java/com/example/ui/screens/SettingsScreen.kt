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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.Restore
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.TelegramAuthCard
import com.example.ui.theme.CloudflareOrange
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.liquidGlass
import com.example.ui.utils.Formatters
import com.example.ui.viewmodel.TelefyUiState
import com.example.ui.viewmodel.TelefyViewModel

@Composable
fun SettingsScreen(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    onExportIndexJson: () -> Unit,
    onImportIndexJson: () -> Unit,
    onSignOut: () -> Unit,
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Connection & Cloud Storage", style = MaterialTheme.typography.headlineSmall)
        }

        // Telegram Phone + OTP Login Flow & Profile Badge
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

        // Active Storage Mode Card
        item {
            val isTelegramApi = state.settings.isTelegramConfigured
            val isPhoneConnected = state.settings.telegramSessionConnected
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isTelegramApi) Icons.Rounded.CloudDone else Icons.Rounded.Storage,
                        contentDescription = null,
                        tint = if (isTelegramApi) EmeraldTertiary else CloudflareOrange,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isTelegramApi -> "Telegram Bot API Endpoint Active"
                                isPhoneConnected -> "Telegram Session + Local Room Storage"
                                else -> "Local Room Storage (Demo Mode)"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${Formatters.formatBytes(state.totalDriveBytes)} stored across ${state.totalChunksCount} chunk(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Instant Image Compression Toggle
        item {
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.PhotoSizeSelectLarge, contentDescription = null, tint = CloudflareOrange)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Instant Photo Compression", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (state.settings.compressPhotosOnUpload) {
                                "Optimizes uploads to 2048px JPEG (85%) with live savings"
                            } else {
                                "Uploading full-resolution original image bytes"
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

        // Google Account & Firestore Cloud Sync Card
        item {
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!state.userPhotoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = state.userPhotoUrl,
                                    contentDescription = "Google profile photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = "Google account",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.userDisplayName.ifBlank { "Google Account" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (state.userEmail.isNotBlank()) {
                                Text(
                                    text = state.userEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Sign Out")
                        }
                    }

                    Button(
                        onClick = { viewModel.syncWorkspaceToGoogleCloud() },
                        enabled = !state.isSyncingCloud,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sync_cloud_button")
                    ) {
                        if (state.isSyncingCloud) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Syncing Workspace...")
                        } else {
                            Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sync Snapshot to Google Cloud")
                        }
                    }

                    if (state.cloudBackups.isNotEmpty()) {
                        Text(
                            text = "Recent Cloud Snapshots (${state.cloudBackups.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.cloudBackups.take(5).forEach { snapshot ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .liquidGlass(shape = RoundedCornerShape(14.dp))
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Backup,
                                        contentDescription = null,
                                        tint = EmeraldTertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = snapshot.label.ifBlank { "Telefy Snapshot" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val timeLabel = snapshot.updatedAt?.toDate()?.time?.let {
                                            Formatters.formatShortDate(it)
                                        } ?: "Synced"
                                        Text(
                                            text = "${snapshot.folderCount} folders • ${snapshot.fileCount} files • $timeLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(
                                        onClick = { viewModel.restoreCloudBackup(snapshot) },
                                        modifier = Modifier.testTag("restore_cloud_${snapshot.id}")
                                    ) {
                                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Restore")
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteCloudBackup(snapshot.id) },
                                        modifier = Modifier.testTag("delete_cloud_${snapshot.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete snapshot",
                                            tint = CoralError
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Active Storage Mode Card
        item {
            val isTelegram = state.settings.isTelegramConfigured
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isTelegram) Icons.Rounded.CloudDone else Icons.Rounded.Storage,
                        contentDescription = null,
                        tint = if (isTelegram) EmeraldTertiary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isTelegram) "Telegram Bot Cloud Active" else "Local Fallback Demo Mode",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${Formatters.formatBytes(state.totalDriveBytes)} stored across ${state.totalChunksCount} chunk(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Theme Toggle
        item {
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dark Obsidian Theme", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (state.settings.isDarkTheme) "Sleek dark mode enabled" else "Crisp light mode enabled",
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

        // Large File Chunking Selector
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
                            Text("Large File Chunking Engine", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Files above threshold split into sequential parts for 2GB+ & Telegram Bot 20 MB limit.",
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
                                label = { Text(label) },
                                modifier = Modifier.testTag("chunk_chip_$mb")
                            )
                        }
                    }
                }
            }
        }

        // Vault Auto-Lock Timer
        item {
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LockClock, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text("Private Vault Auto-Lock", style = MaterialTheme.typography.titleMedium)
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
                        Text("Telegram Bot Storage", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { showGuide = !showGuide }) {
                            Icon(Icons.Rounded.HelpOutline, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Setup Guide")
                            Icon(if (showGuide) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
                        }
                    }

                    AnimatedVisibility(visible = showGuide) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "1. Message @BotFather on Telegram and run /newbot to copy your Bot Token.\n" +
                                    "2. Create a private Channel (or Group) and add your bot as an Administrator.\n" +
                                    "3. Enter the Channel username (@my_backup_channel) or numeric ID (-100xxxxxxxxxx).\n" +
                                    "4. Leave blank anytime to use Local Fallback Mode.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = botToken,
                        onValueChange = { botToken = it },
                        label = { Text("Telegram Bot Token") },
                        placeholder = { Text("123456789:ABCdefGHIjklMNO...") },
                        singleLine = true,
                        visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showToken = !showToken }) {
                                Icon(if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Toggle token visibility")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("telegram_token_input")
                    )

                    OutlinedTextField(
                        value = chatId,
                        onValueChange = { chatId = it },
                        label = { Text("Target Channel / Chat ID") },
                        placeholder = { Text("-1001234567890 or @channel") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("telegram_chat_input")
                    )

                    state.telegramTestResult?.let { res ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (res.ok) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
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
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_telegram_button")
                        ) {
                            if (state.isTestingTelegram) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(6.dp))
                            }
                            Text("Test Connection")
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
                            Text("Clear Credentials (Use Local Fallback Mode)")
                        }
                    }
                }
            }
        }

        // Metadata Index Backup & Restore (.json)
        item {
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Metadata Index Backup & Sync (.json)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Export your entire folder hierarchy, file metadata, and Telegram file_id chunk mappings as a portable JSON file.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onExportIndexJson,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_index_button")
                        ) {
                            Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export .json")
                        }
                        OutlinedButton(
                            onClick = onImportIndexJson,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_index_button")
                        ) {
                            Icon(Icons.Rounded.UploadFile, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import .json")
                        }
                    }
                    OutlinedButton(
                        onClick = viewModel::sendBackupIndexToTelegram,
                        enabled = state.settings.isTelegramConfigured,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Send Index JSON to Telegram Channel")
                    }
                }
            }
        }
    }
}

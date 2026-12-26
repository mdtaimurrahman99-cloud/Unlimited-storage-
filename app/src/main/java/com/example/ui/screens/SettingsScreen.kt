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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Wifi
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.backup.FolderWatcher
import com.example.data.telegram.TelegramBotClient
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.PhotosBlue
import com.example.ui.theme.PhotosGreen
import com.example.ui.theme.PhotosPurple
import com.example.ui.theme.PhotosYellow
import com.example.ui.theme.TelefyCharcoalCard
import com.example.ui.theme.TelefyInk
import com.example.ui.theme.liquidGlass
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
    onExportLogs: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var botToken by remember { mutableStateOf(state.settings.telegramBotToken) }
    var chatId by remember { mutableStateOf(state.settings.telegramChatId) }
    var customApiUrl by remember { mutableStateOf(state.settings.customBotApiUrl) }
    var showToken by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(!state.settings.isTelegramConfigured) }
    var showAdvanced by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(
        state.settings.telegramBotToken,
        state.settings.telegramChatId,
        state.settings.customBotApiUrl
    ) {
        if (botToken.isEmpty() && state.settings.telegramBotToken.isNotEmpty()) {
            botToken = state.settings.telegramBotToken
        }
        if (chatId.isEmpty() && state.settings.telegramChatId.isNotEmpty()) {
            chatId = state.settings.telegramChatId
        }
        if (customApiUrl.isEmpty() && state.settings.customBotApiUrl.isNotEmpty()) {
            customApiUrl = state.settings.customBotApiUrl
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "cloud_hero_banner") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(TelefyCharcoalCard),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (state.settings.isTelegramConfigured) {
                            "Your Telegram\ncloud is active."
                        } else {
                            "Your Telegram,\nas a cloud drive."
                        },
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Connect once with your Bot Token and Channel ID. Files stay in your own Telegram account — Telefy keeps the folders.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CloudFeaturePillRow(
                        icon = Icons.Rounded.Lock,
                        title = "Private",
                        subtitle = "Keystore-encrypted credentials & AES-256 Vault"
                    )
                    CloudFeaturePillRow(
                        icon = Icons.Rounded.Devices,
                        title = "Everywhere",
                        subtitle = "Sync across devices using your pinned encrypted index"
                    )
                    CloudFeaturePillRow(
                        icon = Icons.Rounded.CloudQueue,
                        title = "Free & original quality",
                        subtitle = "Uses the unlimited storage Telegram gives you"
                    )
                }

                Surface(
                    onClick = {
                        showGuide = true
                        scope.launch { listState.animateScrollToItem(3) }
                    },
                    shape = CircleShape,
                    color = TelefyInk,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("cloud_hero_connect_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 24.dp, end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Spacer(Modifier.size(40.dp))
                        Text(
                            text = if (state.settings.isTelegramConfigured) "Manage Telegram" else "Connect Telegram",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = null,
                                tint = TelefyInk,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        item(key = "header") {
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleLarge)
        }

        // 1. Storage Usage Breakdown Meter
        item(key = "storage_meter") {
            val isTelegramApi = state.settings.isTelegramConfigured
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
                                text = if (isTelegramApi) "Telegram Cloud Active" else "On-Device Storage",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${Formatters.formatBytes(state.totalDriveBytes)} used • Original size upload",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (photosFrac > 0.01f) Box(Modifier.weight(photosFrac).fillMaxHeight().background(PhotosBlue))
                        if (videosFrac > 0.01f) Box(Modifier.weight(videosFrac).fillMaxHeight().background(PhotosPurple))
                        if (docsFrac > 0.01f) Box(Modifier.weight(docsFrac).fillMaxHeight().background(PhotosYellow))
                        if (vaultFrac > 0.01f) Box(Modifier.weight(vaultFrac).fillMaxHeight().background(PhotosGreen))
                    }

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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.setShowStorageSheet(true) },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("view_storage_details_button")
                        ) {
                            Icon(Icons.Rounded.Storage, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.view_storage_details), maxLines = 1)
                        }
                        Button(
                            onClick = { viewModel.setShowStorageSheet(true) },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_free_up_space_button")
                        ) {
                            Icon(Icons.Rounded.CleaningServices, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.free_up_space), maxLines = 1)
                        }
                    }
                }
            }
        }

        // 2. Telegram Bot API Credentials (front & center!)
        item(key = "telegram_bot_api") {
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
                        Column {
                            Text("Telegram Bot Connection", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (state.settings.isTelegramConfigured) "Connected • Ready for original-size backup" else "Required for cloud upload & sync",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (state.settings.isTelegramConfigured) PhotosGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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
                                text = "1. Open @BotFather in Telegram and run /newbot to copy your Bot Token.\n" +
                                    "2. Create a private Channel and add your bot as Admin.\n" +
                                    "3. Paste the Channel username (@my_backup) or numeric ID (-100xxxxxxxxxx).",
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

                    OutlinedTextField(
                        value = customApiUrl,
                        onValueChange = { customApiUrl = it },
                        label = { Text(stringResource(R.string.tg_custom_endpoint)) },
                        placeholder = { Text(TelegramBotClient.STANDARD_BASE_URL) },
                        supportingText = { Text(stringResource(R.string.tg_custom_endpoint_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("telegram_custom_url_input")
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
                            onClick = { viewModel.saveTelegramCredentials(botToken, chatId, customApiUrl) },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_telegram_button")
                        ) {
                            Icon(Icons.Rounded.Save, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.save))
                        }
                        OutlinedButton(
                            onClick = { viewModel.testTelegramConnection(botToken, chatId, customApiUrl) },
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
                            Text(stringResource(R.string.test))
                        }
                    }

                    if (state.settings.isTelegramConfigured) {
                        TextButton(
                            onClick = {
                                botToken = ""
                                chatId = ""
                                customApiUrl = ""
                                viewModel.saveTelegramCredentials("", "", "")
                            }
                        ) {
                            Text("Disconnect Telegram")
                        }
                    }
                }
            }
        }

        // 3. Device Folder Auto-Upload (Zero-Permission SAF)
        item(key = "folder_auto_upload") {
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
                            Icon(Icons.Rounded.FolderOpen, null, tint = PhotosGreen)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Device Folder Auto-Upload", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (state.settings.watchedFolderUris.isEmpty()) {
                                    "Pick Camera / Pictures folder once"
                                } else {
                                    val lastTxt = if (state.settings.lastWatchedFolderScanAt > 0L) {
                                        " • ${Formatters.formatDateTime(state.settings.lastWatchedFolderScanAt)}"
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
                            Text("Auto-upload new photos", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = "New camera photos upload in original size when returning to app",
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
                                            .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.FolderOpen, null, tint = PhotosBlue, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = FolderWatcher.extractFolderDisplayName(uriStr),
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = { viewModel.removeWatchedFolder(uriStr) }) {
                                            Icon(Icons.Rounded.Close, "Remove folder", modifier = Modifier.size(18.dp))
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
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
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
                            modifier = Modifier.weight(1f).testTag("add_watched_folder_button")
                        ) {
                            Icon(Icons.Rounded.CreateNewFolder, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Folder", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { viewModel.scanWatchedFolders(silent = false) },
                            enabled = !state.isScanningFolders && state.settings.watchedFolderUris.isNotEmpty(),
                            shape = CircleShape,
                            modifier = Modifier.weight(1f).testTag("scan_watched_folders_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Scan Now", maxLines = 1)
                        }
                    }
                }
            }
        }

        // 4. All Photos Backup
        item(key = "all_photos_backup") {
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
                            Text("All Photos Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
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
                            Text("Auto-backup photos", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = "Always uploads full original size without compression",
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
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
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
                            modifier = Modifier.weight(1f).testTag("settings_backup_all_button")
                        ) {
                            Icon(Icons.Rounded.CloudUpload, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (state.isBackingUpAll) "Backing up..." else "Back up all", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onPickGalleryMedia,
                            shape = CircleShape,
                            modifier = Modifier.testTag("settings_pick_photos_button")
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pick", maxLines = 1)
                        }
                    }
                }
            }
        }

        // 5. Sync Existing Telegram Channel Photos
        item(key = "channel_sync") {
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
                            Text("Sync Existing Channel Photos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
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
                            Text("Auto-sync on app open", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = "Recent posts (24h) auto-load; forward older ones to bot DM",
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
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                            )
                        }
                    }

                    Button(
                        onClick = { viewModel.syncFromTelegramChannel(silent = false) },
                        enabled = !state.isSyncingFromTelegram,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().testTag("settings_sync_channel_button")
                    ) {
                        Icon(Icons.Rounded.CloudSync, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.isSyncingFromTelegram) "Syncing..." else "Sync from Telegram Channel", maxLines = 1)
                    }
                }
            }
        }

        // 6. Sync Constraints & Security (WorkManager + Encrypt All)
        item(key = "sync_constraints") {
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.sync_constraints_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Wifi, null, tint = PhotosBlue, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.wifi_only), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                stringResource(R.string.wifi_only_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.settings.wifiOnlyUpload,
                            onCheckedChange = viewModel::setWifiOnlyUpload,
                            modifier = Modifier.testTag("wifi_only_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.BatteryChargingFull, null, tint = PhotosGreen, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.charging_only), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                stringResource(R.string.charging_only_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.settings.chargingOnlyUpload,
                            onCheckedChange = viewModel::setChargingOnlyUpload,
                            modifier = Modifier.testTag("charging_only_switch")
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${stringResource(R.string.mobile_data_limit)} • Today: ${Formatters.formatBytes(state.settings.dailyMobileBytesUsed)}",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                0 to stringResource(R.string.unlimited),
                                50 to "50 MB",
                                150 to "150 MB",
                                500 to "500 MB"
                            ).forEach { (limitMb, label) ->
                                FilterChip(
                                    selected = state.settings.mobileDataLimitMb == limitMb,
                                    onClick = { viewModel.setMobileDataLimitMb(limitMb) },
                                    shape = CircleShape,
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("mobile_limit_chip_$limitMb")
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.EnhancedEncryption, null, tint = PhotosPurple, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.encrypt_all_files), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                stringResource(R.string.encrypt_all_files_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.settings.encryptAllFiles,
                            onCheckedChange = viewModel::setEncryptAllFiles,
                            modifier = Modifier.testTag("encrypt_all_switch")
                        )
                    }

                    OutlinedButton(
                        onClick = viewModel::scheduleBackgroundSyncNow,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("run_bg_sync_button")
                    ) {
                        Icon(Icons.Rounded.Sync, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.run_bg_sync))
                    }
                }
            }
        }

        // 7. Language Switcher (System / English / বাংলা)
        item(key = "language") {
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.language_title), style = MaterialTheme.typography.titleMedium)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "system" to stringResource(R.string.lang_system),
                            "en" to stringResource(R.string.lang_english),
                            "bn" to stringResource(R.string.lang_bengali)
                        ).forEach { (code, label) ->
                            FilterChip(
                                selected = state.settings.appLanguage == code,
                                onClick = { viewModel.setAppLanguage(code) },
                                shape = CircleShape,
                                label = { Text(label) },
                                modifier = Modifier.testTag("lang_chip_$code")
                            )
                        }
                    }
                }
            }
        }

        // 8. Dark Theme Toggle
        item(key = "theme") {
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
                            text = if (state.settings.isDarkTheme) "Dark mode active" else "Light mode active",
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

        // 7. Collapsible Advanced Options (Chunk Size, Auto-Lock, Index Backup)
        item(key = "advanced_toggle") {
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Advanced Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = { showAdvanced = !showAdvanced }) {
                            Text(if (showAdvanced) "Hide" else "Show")
                            Icon(if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
                        }
                    }

                    AnimatedVisibility(visible = showAdvanced) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            // Safe Telegram Chunk Size (19 MB max on standard Bot API)
                            val customEndpointActive = TelegramBotClient.isCustomEndpoint(customApiUrl)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Splitscreen, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (customEndpointActive) {
                                            "Large File Chunk Size (Custom Endpoint)"
                                        } else {
                                            "Large File Chunk Size (max 19 MB on standard API)"
                                        },
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val chunkChoices = if (customEndpointActive) {
                                        listOf(5 to "5 MB", 10 to "10 MB", 19 to "19 MB", 45 to "45 MB", 100 to "100 MB")
                                    } else {
                                        listOf(5 to "5 MB", 10 to "10 MB", 19 to "19 MB (Best)")
                                    }
                                    chunkChoices.forEach { (mb, label) ->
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

                            // Locked Folder Auto-Lock Behavior
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.LockClock, null, tint = PhotosGreen, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Private Vault Auto-Lock", style = MaterialTheme.typography.labelLarge)
                                }
                                Text(
                                    text = "Locks automatically the moment you close Private Vault or leave the app — no timer needed.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Encrypted Index Backup, Restore & Logs Export
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(stringResource(R.string.index_backup_title), style = MaterialTheme.typography.labelLarge)
                                if (state.settings.lastIndexBackupAt > 0L) {
                                    Text(
                                        text = "Last pinned backup: ${Formatters.formatDateTime(state.settings.lastIndexBackupAt)}" +
                                            if (state.settings.lastPinnedIndexMsgId > 0L) " (msg #${state.settings.lastPinnedIndexMsgId})" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = onExportIndexJson,
                                        shape = CircleShape,
                                        modifier = Modifier.weight(1f).testTag("export_index_button")
                                    ) {
                                        Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Export")
                                    }
                                    OutlinedButton(
                                        onClick = onImportIndexJson,
                                        shape = CircleShape,
                                        modifier = Modifier.weight(1f).testTag("import_index_button")
                                    ) {
                                        Icon(Icons.Rounded.UploadFile, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Import")
                                    }
                                }
                                Button(
                                    onClick = viewModel::sendBackupIndexToTelegram,
                                    enabled = state.settings.isTelegramConfigured && !state.isBackingUpIndex,
                                    shape = CircleShape,
                                    modifier = Modifier.fillMaxWidth().testTag("backup_pin_index_button")
                                ) {
                                    if (state.isBackingUpIndex) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Backing up & pinning…")
                                    } else {
                                        Icon(Icons.AutoMirrored.Rounded.Send, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.backup_pin_index))
                                    }
                                }
                                OutlinedButton(
                                    onClick = viewModel::restoreFromPinnedIndex,
                                    enabled = state.settings.isTelegramConfigured && !state.isRestoringIndex,
                                    shape = CircleShape,
                                    modifier = Modifier.fillMaxWidth().testTag("restore_pinned_index_button")
                                ) {
                                    if (state.isRestoringIndex) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(6.dp))
                                    } else {
                                        Icon(Icons.Rounded.Restore, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(stringResource(R.string.restore_pinned_index))
                                }
                                OutlinedButton(
                                    onClick = onExportLogs,
                                    shape = CircleShape,
                                    modifier = Modifier.fillMaxWidth().testTag("settings_export_logs_button")
                                ) {
                                    Icon(Icons.Rounded.Description, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.export_logs))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudFeaturePillRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = Color.Transparent,
            modifier = Modifier
                .size(48.dp)
                .liquidGlass(shape = CircleShape, elevated = true)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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

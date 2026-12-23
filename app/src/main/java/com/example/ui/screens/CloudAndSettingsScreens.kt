package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DataSaverOn
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Send
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.backup.FolderWatcher
import com.example.data.preferences.UserSettings
import com.example.data.telegram.TelegramAccountAuthState
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.LocalLiquidGlass
import com.example.ui.theme.PaperBottom
import com.example.ui.theme.PaperSurface
import com.example.ui.theme.PaperTop
import com.example.ui.theme.PhotosBlue
import com.example.ui.theme.PhotosGreen
import com.example.ui.theme.LightFrostBottom
import com.example.ui.theme.LightFrostTop
import com.example.ui.theme.TelefyCharcoalCard
import com.example.ui.theme.TelefyInk
import com.example.ui.theme.WarmDisclaimerBg
import com.example.ui.theme.WarmDisclaimerIcon
import com.example.ui.utils.Formatters
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.SubScreen
import com.example.ui.viewmodel.TelefyUiState
import com.example.ui.viewmodel.TelefyViewModel

@Composable
fun CloudHubScreen(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    onPickGalleryMedia: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val isConnected = state.settings.isTelegramConfigured

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Top Row with Send Badge + Settings Gear
        item(key = "cloud_top_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(if (glass.isDark) Color(0xFF2B313B) else TelefyCharcoalCard),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Surface(
                    onClick = { viewModel.openSubScreen(SubScreen.SETTINGS) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = if (glass.isDark) 0.dp else 1.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("cloud_settings_gear_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Open Settings",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        if (!isConnected) {
            item(key = "cloud_disconnected_hero") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = "Your Telegram,\nas a cloud drive.",
                        fontSize = 36.sp,
                        lineHeight = 40.sp,
                        fontWeight = FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Log in with your Telegram account (Saved Messages), connect a Bot + private channel, or use both together.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 23.sp
                    )
                }
            }

            item(key = "cloud_options_cards") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CloudFeatureItem(
                        icon = Icons.Outlined.BookmarkBorder,
                        title = "Saved Messages (Account)",
                        subtitle = "Phone + OTP login · Upload up to 2 GB directly to Saved Messages"
                    )
                    CloudFeatureItem(
                        icon = Icons.Outlined.Cloud,
                        title = "Bot API + Private Channel",
                        subtitle = "Use your @BotFather token & channel ID · Pinned encrypted index"
                    )
                    CloudFeatureItem(
                        icon = Icons.Outlined.Lock,
                        title = "Private & On-Device",
                        subtitle = "Credentials stay encrypted in Android Keystore on this phone"
                    )
                }
            }

            item(key = "cloud_connect_cta") {
                Spacer(Modifier.height(12.dp))
                Surface(
                    onClick = { viewModel.openSubScreen(SubScreen.CONNECT_TELEGRAM) },
                    shape = CircleShape,
                    color = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .testTag("cloud_connect_telegram_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 24.dp, end = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(Modifier.width(40.dp))
                        Text(
                            text = "Connect Telegram",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = if (glass.isDark) TelefyInk else Color.White
                        )
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (glass.isDark) TelefyInk else Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = null,
                                tint = if (glass.isDark) Color.White else TelefyInk,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        } else {
            item(key = "cloud_connected_hero") {
                val s = state.settings
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = TelefyCharcoalCard,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(PhotosGreen)
                            )
                            Text(
                                text = "Connected · ${s.activeCloudSummary}",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${state.backedUpCount} synced · ${state.pendingBackupCount} pending upload",
                            color = Color(0xFFB4BCC8),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CloudStatusMiniPill(
                                label = "Saved Msg",
                                active = s.isAccountConfigured,
                                modifier = Modifier.weight(1f)
                            )
                            CloudStatusMiniPill(
                                label = "Bot API",
                                active = s.isBotApiConfigured,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (state.isBackingUpAll) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = state.backupAllProgressText.ifBlank { "Uploading…" },
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                LinearProgressIndicator(
                                    progress = { state.backupAllFraction },
                                    modifier = Modifier.fillMaxWidth().clip(CircleShape),
                                    color = PhotosBlue,
                                    trackColor = Color.White.copy(alpha = 0.2f)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                onClick = {
                                    if (state.pendingBackupCount > 0) viewModel.backupAllPhotos(false)
                                    else onPickGalleryMedia()
                                },
                                shape = CircleShape,
                                color = Color.White,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (state.pendingBackupCount > 0) "Back up now" else "Add photos",
                                        color = TelefyInk,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Surface(
                                onClick = { viewModel.openSubScreen(SubScreen.CONNECT_TELEGRAM) },
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Manage cloud",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "cloud_destination_selector") {
                CloudDestinationSelectorCard(
                    selectedMode = state.settings.cloudBackendMode,
                    isBotReady = state.settings.isBotApiConfigured,
                    isAccountReady = state.settings.isAccountConfigured,
                    onSelectMode = viewModel::setCloudBackendMode
                )
            }

            item(key = "cloud_actions_card") {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        SettingsActionRow(
                            icon = Icons.Outlined.BookmarkBorder,
                            title = "Sync from Saved Messages",
                            subtitle = when {
                                state.isSyncingFromTelegram -> state.syncFromTelegramProgressText
                                state.settings.isAccountConfigured -> "View & import photos, videos & files from Saved Messages"
                                else -> "Tap to log into your Telegram account"
                            },
                            onClick = {
                                if (state.settings.isAccountConfigured) viewModel.syncFromSavedMessages(false)
                                else viewModel.openSubScreen(SubScreen.CONNECT_TELEGRAM)
                            }
                        )
                        SettingsDivider()
                        SettingsActionRow(
                            icon = Icons.Outlined.CloudDownload,
                            title = "Sync from channel",
                            subtitle = when {
                                state.isSyncingFromTelegram -> state.syncFromTelegramProgressText
                                state.settings.isBotApiConfigured -> "Import new files posted to your Bot channel"
                                else -> "Tap to connect Bot Token & Channel ID"
                            },
                            onClick = {
                                if (state.settings.isBotApiConfigured) viewModel.syncFromTelegramChannel(false)
                                else viewModel.openSubScreen(SubScreen.CONNECT_TELEGRAM)
                            }
                        )
                        SettingsDivider()
                        SettingsActionRow(
                            icon = Icons.Outlined.Sync,
                            title = "Run background sync",
                            subtitle = "Upload pending chunks & scan watched folders",
                            onClick = { viewModel.scheduleBackgroundSyncNow() }
                        )
                        if (state.settings.isBotApiConfigured) {
                            SettingsDivider()
                            SettingsActionRow(
                                icon = Icons.Outlined.Save,
                                title = "Backup & pin index",
                                subtitle = "Save encrypted JSON index to Bot channel",
                                onClick = { viewModel.sendBackupIndexToTelegram() }
                            )
                            SettingsDivider()
                            SettingsActionRow(
                                icon = Icons.Outlined.Restore,
                                title = "Restore from pinned index",
                                subtitle = if (state.isRestoringIndex) "Restoring…" else "Recover albums, files & thumbnails",
                                onClick = { viewModel.restoreFromPinnedIndex() }
                            )
                        }
                        SettingsDivider()
                        SettingsActionRow(
                            icon = Icons.Outlined.Settings,
                            title = "Open Settings",
                            subtitle = "Themes, security, transfers and storage",
                            onClick = { viewModel.openSubScreen(SubScreen.SETTINGS) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudStatusMiniPill(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = if (active) 0.14f else 0.06f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (active) PhotosGreen else Color(0xFF6B7280))
            )
            Text(
                text = "$label · ${if (active) "On" else "Off"}",
                color = if (active) Color.White else Color(0xFF9CA3AF),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CloudDestinationSelectorCard(
    selectedMode: String,
    isBotReady: Boolean,
    isAccountReady: Boolean,
    onSelectMode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val options = listOf(
        Triple(UserSettings.MODE_ACCOUNT_SAVED, "Saved Msg", isAccountReady),
        Triple(UserSettings.MODE_BOT_API, "Bot API", isBotReady),
        Triple(UserSettings.MODE_BOTH, "Both", isAccountReady && isBotReady)
    )
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Upload destination",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Choose where photos, videos & files upload from this app",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { (mode, label, _) ->
                    val selected = selectedMode == mode
                    Surface(
                        onClick = { onSelectMode(mode) },
                        shape = CircleShape,
                        color = if (selected) {
                            if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("cloud_mode_${mode.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) {
                                    if (glass.isDark) TelefyInk else Color.White
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudFeatureItem(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ConnectTelegramScreen(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val glass = LocalLiquidGlass.current
    val s = state.settings
    var selectedMethodTab by remember {
        mutableStateOf(
            if (s.isBotApiConfigured && !s.isAccountConfigured && s.cloudBackendMode == UserSettings.MODE_BOT_API) 1 else 0
        )
    }

    // Account login inputs
    var apiId by remember { mutableStateOf(s.telegramApiId) }
    var apiHash by remember { mutableStateOf(s.telegramApiHash) }
    var showApiHash by remember { mutableStateOf(false) }
    var phone by remember { mutableStateOf(s.telegramAccountPhone) }
    var otpCode by remember { mutableStateOf("") }
    var twoFaPassword by remember { mutableStateOf("") }
    var showTwoFa by remember { mutableStateOf(false) }
    var editingApiCreds by remember { mutableStateOf(s.telegramApiId.isBlank() || s.telegramApiHash.isBlank()) }

    // Bot API inputs
    var botToken by remember { mutableStateOf(s.telegramBotToken) }
    var chatId by remember { mutableStateOf(s.telegramChatId) }
    var customApiUrl by remember { mutableStateOf(s.customBotApiUrl) }
    var showToken by remember { mutableStateOf(false) }
    var showCustomEndpoint by remember { mutableStateOf(s.customBotApiUrl.isNotBlank()) }

    LaunchedEffect(s.telegramBotToken, s.telegramChatId, s.customBotApiUrl, s.telegramApiId, s.telegramApiHash, s.telegramAccountPhone) {
        if (botToken.isEmpty() && s.telegramBotToken.isNotEmpty()) botToken = s.telegramBotToken
        if (chatId.isEmpty() && s.telegramChatId.isNotEmpty()) chatId = s.telegramChatId
        if (customApiUrl.isEmpty() && s.customBotApiUrl.isNotEmpty()) customApiUrl = s.customBotApiUrl
        if (apiId.isEmpty() && s.telegramApiId.isNotEmpty()) apiId = s.telegramApiId
        if (apiHash.isEmpty() && s.telegramApiHash.isNotEmpty()) apiHash = s.telegramApiHash
        if (phone.isEmpty() && s.telegramAccountPhone.isNotEmpty()) phone = s.telegramAccountPhone
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        SubScreenTopBar(
            title = "Connect Telegram",
            onBack = onBack
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.weight(1f)
        ) {
            item(key = "connect_tabs") {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("Saved Messages", "Bot API").forEachIndexed { idx, title ->
                            val selected = selectedMethodTab == idx
                            Surface(
                                onClick = { selectedMethodTab = idx },
                                shape = CircleShape,
                                color = if (selected) {
                                    if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk
                                } else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag(if (idx == 0) "connect_tab_account" else "connect_tab_bot")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    val dotActive = if (idx == 0) s.isAccountConfigured else s.isBotApiConfigured
                                    if (dotActive) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(PhotosGreen)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) {
                                            if (glass.isDark) TelefyInk else Color.White
                                        } else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (selectedMethodTab == 0) {
                item(key = "account_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (glass.isDark) Color(0xFF2B313B) else TelefyInk),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bookmark,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            text = "Personal Account\n(Saved Messages)",
                            fontSize = 28.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Upload photos, videos & files (up to 2 GB each) directly to your Telegram Saved Messages and view them back inside Telefy.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 20.sp
                        )
                    }
                }

                item(key = "account_auth_body") {
                    when (val auth = state.accountAuthState) {
                        is TelegramAccountAuthState.Connecting -> {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                                    Text(
                                        text = auth.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        is TelegramAccountAuthState.Ready -> {
                            ConnectedAccountCard(
                                displayName = auth.displayName,
                                username = auth.username,
                                phone = auth.phone,
                                isSyncing = state.isSyncingFromTelegram,
                                onSyncNow = { viewModel.syncFromSavedMessages(false) },
                                onLogout = { viewModel.logoutTelegramAccount() }
                            )
                        }

                        is TelegramAccountAuthState.WaitPhoneNumber -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedTextField(
                                    value = phone,
                                    onValueChange = { phone = it },
                                    label = { Text("Phone number") },
                                    placeholder = { Text("+8801XXXXXXXXX") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("account_phone_input")
                                )
                                Surface(
                                    onClick = { viewModel.submitTelegramPhone(phone) },
                                    shape = CircleShape,
                                    color = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("account_send_code_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "Send verification code",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (glass.isDark) TelefyInk else Color.White
                                        )
                                    }
                                }
                            }
                        }

                        is TelegramAccountAuthState.WaitCode -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "Enter the ${auth.codeLength}-digit code sent to Telegram (${auth.phoneNumber}).",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = otpCode,
                                    onValueChange = { otpCode = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Verification code") },
                                    placeholder = { Text("12345") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("account_code_input")
                                )
                                Surface(
                                    onClick = { viewModel.submitTelegramCode(otpCode) },
                                    shape = CircleShape,
                                    color = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("account_verify_code_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "Verify & sign in",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (glass.isDark) TelefyInk else Color.White
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = viewModel::resendTelegramCode,
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) {
                                    Text("Resend code")
                                }
                            }
                        }

                        is TelegramAccountAuthState.WaitPassword -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = if (auth.hint.isNotBlank()) "Two-step verification password (Hint: ${auth.hint})"
                                    else "Enter your Telegram two-step verification (2FA) password.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = twoFaPassword,
                                    onValueChange = { twoFaPassword = it },
                                    label = { Text("2FA Cloud Password") },
                                    singleLine = true,
                                    visualTransformation = if (showTwoFa) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { showTwoFa = !showTwoFa }) {
                                            Icon(
                                                imageVector = if (showTwoFa) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                                contentDescription = if (showTwoFa) "Hide password" else "Show password"
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("account_2fa_input")
                                )
                                Surface(
                                    onClick = { viewModel.submitTelegramPassword(twoFaPassword) },
                                    shape = CircleShape,
                                    color = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("account_2fa_submit_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "Unlock account",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (glass.isDark) TelefyInk else Color.White
                                        )
                                    }
                                }
                            }
                        }

                        is TelegramAccountAuthState.Idle,
                        is TelegramAccountAuthState.Error -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (auth is TelegramAccountAuthState.Error) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = auth.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(14.dp)
                                        )
                                    }
                                }

                                if (s.isAccountConfigured) {
                                    ConnectedAccountCard(
                                        displayName = s.telegramAccountDisplayName.ifBlank { "Telegram User" },
                                        username = s.telegramAccountUsername,
                                        phone = s.telegramAccountPhone,
                                        isSyncing = state.isSyncingFromTelegram,
                                        onSyncNow = {
                                            if (apiId.isNotBlank() && apiHash.isNotBlank()) {
                                                viewModel.startTelegramAccountLogin(apiId, apiHash)
                                            }
                                            viewModel.syncFromSavedMessages(false)
                                        },
                                        onLogout = { viewModel.logoutTelegramAccount() }
                                    )
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (glass.isDark) Color(0xFF232832) else Color(0xFFF3F4F6),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Get your free API ID and API Hash at my.telegram.org (API development tools). Stored encrypted only on this device.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 18.sp,
                                            modifier = Modifier.padding(14.dp)
                                        )
                                    }
                                    if (editingApiCreds || apiId.isBlank() || apiHash.isBlank()) {
                                        OutlinedTextField(
                                            value = apiId,
                                            onValueChange = { apiId = it.filter { ch -> ch.isDigit() } },
                                            label = { Text("Telegram API ID") },
                                            placeholder = { Text("12345678") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            shape = RoundedCornerShape(18.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("account_api_id_input")
                                        )
                                        OutlinedTextField(
                                            value = apiHash,
                                            onValueChange = { apiHash = it },
                                            label = { Text("Telegram API Hash") },
                                            placeholder = { Text("0123456789abcdef...") },
                                            singleLine = true,
                                            visualTransformation = if (showApiHash) VisualTransformation.None else PasswordVisualTransformation(),
                                            trailingIcon = {
                                                IconButton(onClick = { showApiHash = !showApiHash }) {
                                                    Icon(
                                                        imageVector = if (showApiHash) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                                        contentDescription = if (showApiHash) "Hide API Hash" else "Show API Hash"
                                                    )
                                                }
                                            },
                                            shape = RoundedCornerShape(18.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("account_api_hash_input")
                                        )
                                    }
                                    Surface(
                                        onClick = {
                                            editingApiCreds = false
                                            viewModel.startTelegramAccountLogin(apiId, apiHash)
                                        },
                                        shape = CircleShape,
                                        color = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(56.dp)
                                            .testTag("account_start_login_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "Continue with Telegram",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = if (glass.isDark) TelefyInk else Color.White
                                            )
                                        }
                                    }
                                    if (!editingApiCreds && apiId.isNotBlank()) {
                                        TextButton(
                                            onClick = { editingApiCreds = true },
                                            modifier = Modifier.align(Alignment.CenterHorizontally)
                                        ) {
                                            Text("Edit API ID / Hash")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                item(key = "connect_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF229ED9)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cloud,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                            Icon(
                                imageVector = Icons.Rounded.Send,
                                contentDescription = null,
                                tint = Color(0xFF229ED9),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Text(
                            text = "Bot API + Channel",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Use your own Bot Token from @BotFather and private Channel ID. Credentials are encrypted with Android Keystore and stored only on this device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 20.sp
                        )
                    }
                }

                item(key = "connect_fields") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = botToken,
                            onValueChange = { botToken = it },
                            label = { Text("Bot Token") },
                            placeholder = { Text("123456789:AAH...") },
                            singleLine = true,
                            visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showToken = !showToken }) {
                                    Icon(
                                        imageVector = if (showToken) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = if (showToken) "Hide token" else "Show token"
                                    )
                                }
                            },
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("connect_bot_token_input")
                        )

                        OutlinedTextField(
                            value = chatId,
                            onValueChange = { chatId = it },
                            label = { Text("Channel / Chat ID") },
                            placeholder = { Text("-1001234567890 or @channel") },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("connect_chat_id_input")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showCustomEndpoint = !showCustomEndpoint }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Custom Bot API endpoint (optional)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = if (showCustomEndpoint) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        AnimatedVisibility(visible = showCustomEndpoint) {
                            OutlinedTextField(
                                value = customApiUrl,
                                onValueChange = { customApiUrl = it },
                                label = { Text("Self-hosted Bot API URL") },
                                placeholder = { Text("https://api.telegram.org") },
                                singleLine = true,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                state.telegramTestResult?.let { result ->
                    item(key = "test_result") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (result.ok) PhotosGreen.copy(alpha = 0.14f) else MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (result.ok) Icons.Rounded.CheckCircle else Icons.Rounded.Close,
                                    contentDescription = null,
                                    tint = if (result.ok) PhotosGreen else MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = result.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                item(key = "connect_buttons") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                viewModel.testTelegramConnection(botToken.trim(), chatId.trim(), customApiUrl.trim())
                            },
                            enabled = !state.isTestingTelegram && botToken.isNotBlank() && chatId.isNotBlank(),
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("connect_test_button")
                        ) {
                            if (state.isTestingTelegram) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text("Test connection")
                        }

                        Surface(
                            onClick = {
                                viewModel.saveTelegramCredentials(botToken.trim(), chatId.trim(), customApiUrl.trim())
                                onBack()
                            },
                            shape = CircleShape,
                            color = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("connect_save_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (botToken.isNotBlank() && chatId.isNotBlank()) "Save Bot API" else "Clear Bot API",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = if (glass.isDark) TelefyInk else Color.White
                                )
                            }
                        }
                    }
                }
            }

            item(key = "connect_destination_card") {
                CloudDestinationSelectorCard(
                    selectedMode = s.cloudBackendMode,
                    isBotReady = s.isBotApiConfigured,
                    isAccountReady = s.isAccountConfigured,
                    onSelectMode = viewModel::setCloudBackendMode
                )
            }
        }
    }
}

@Composable
private fun ConnectedAccountCard(
    displayName: String,
    username: String,
    phone: String,
    isSyncing: Boolean,
    onSyncNow: () -> Unit,
    onLogout: () -> Unit
) {
    val glass = LocalLiquidGlass.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.PersonOutline,
                            contentDescription = null,
                            tint = if (glass.isDark) TelefyInk else Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = listOfNotNull(
                            username.takeIf { it.isNotBlank() }?.let { "@$it" },
                            phone.takeIf { it.isNotBlank() }
                        ).joinToString(" · ").ifBlank { "Saved Messages connected" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Connected",
                    tint = PhotosGreen
                )
            }
            Text(
                text = "Files, photos & videos uploaded in Saved Messages mode go straight to your personal Telegram Saved Messages (up to 2 GB each).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onSyncNow,
                    shape = CircleShape,
                    color = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("account_sync_saved_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isSyncing) "Syncing…" else "Sync Saved Msg",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            color = if (glass.isDark) TelefyInk else Color.White
                        )
                    }
                }
                OutlinedButton(
                    onClick = onLogout,
                    shape = CircleShape,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("account_logout_button")
                ) {
                    Text("Log out")
                }
            }
        }
    }
}

@Composable
fun FullSettingsScreen(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    onBack: () -> Unit,
    onAddWatchedFolder: () -> Unit,
    onExportIndexJson: () -> Unit,
    onImportIndexJson: () -> Unit,
    onExportLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val s = state.settings
    var disclaimerExpanded by remember { mutableStateOf(false) }
    var showThemeModeDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showDataLimitDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        SubScreenTopBar(
            title = "Settings",
            onBack = onBack
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.weight(1f)
        ) {
            // Warm Disclaimer Card (collapsible)
            item(key = "disclaimer_card") {
                Surface(
                    onClick = { disclaimerExpanded = !disclaimerExpanded },
                    shape = RoundedCornerShape(24.dp),
                    color = if (LocalLiquidGlass.current.isDark) Color(0xFF2D241C) else WarmDisclaimerBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(WarmDisclaimerIcon.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = null,
                                    tint = WarmDisclaimerIcon,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Your Telegram account, your responsibility",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Read before connecting a channel",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (disclaimerExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AnimatedVisibility(visible = disclaimerExpanded) {
                            Column(
                                modifier = Modifier.padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "• Files upload directly to your own Telegram channel using your Bot Token.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "• Telefy never receives your bot token or files on any external server.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "• Standard Bot API limits single uploads to 19 MB unless you set a custom endpoint.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "• Keep your encrypted index backup pinned in your channel for new-device recovery.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // APPEARANCE
            item(key = "section_appearance") {
                SettingsSectionBlock(title = "APPEARANCE") {
                    SettingsActionRow(
                        icon = Icons.Outlined.DarkMode,
                        title = "Theme",
                        subtitle = when (s.themeMode) {
                            "DARK" -> "Dark"
                            "SYSTEM" -> "Follow system"
                            else -> "Light"
                        },
                        onClick = { showThemeModeDialog = true }
                    )
                    SettingsDivider()

                    // Free Paper vs Silver Glass preview cards (NO Pro paywall!)
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Style",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ThemePreviewCard(
                                title = "Paper",
                                subtitle = "Warm minimal",
                                gradientTop = PaperTop,
                                gradientBottom = PaperBottom,
                                cardColor = PaperSurface,
                                selected = s.themeStyle == "PAPER",
                                onClick = { viewModel.setThemeStyle("PAPER") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("theme_card_paper")
                            )
                            ThemePreviewCard(
                                title = "Silver Glass",
                                subtitle = "Cool translucent",
                                gradientTop = LightFrostTop,
                                gradientBottom = LightFrostBottom,
                                cardColor = Color.White,
                                selected = s.themeStyle != "PAPER",
                                onClick = { viewModel.setThemeStyle("SILVER_GLASS") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("theme_card_silver_glass")
                            )
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        SettingsDivider()
                        SettingsSwitchRow(
                            icon = Icons.Outlined.ColorLens,
                            title = "Dynamic colours",
                            subtitle = "Match wallpaper palette (Android 12+)",
                            checked = s.dynamicColors,
                            onCheckedChange = viewModel::setDynamicColors,
                            tag = "settings_dynamic_colors"
                        )
                    }

                    SettingsDivider()
                    SettingsSwitchRow(
                        icon = Icons.Outlined.Animation,
                        title = "Animations",
                        subtitle = "Smooth transitions and motion effects",
                        checked = s.animationsEnabled,
                        onCheckedChange = viewModel::setAnimationsEnabled,
                        tag = "settings_animations"
                    )
                }
            }

            // FILE MANAGEMENT
            item(key = "section_file_management") {
                SettingsSectionBlock(title = "FILE MANAGEMENT") {
                    SettingsSwitchRow(
                        icon = Icons.Outlined.VisibilityOff,
                        title = "Show hidden files",
                        subtitle = "Display dot-prefixed files and folders",
                        checked = s.showHiddenFiles,
                        onCheckedChange = viewModel::setShowHiddenFiles,
                        tag = "settings_show_hidden"
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        icon = Icons.Outlined.Extension,
                        title = "Show file extensions",
                        subtitle = "Show .jpg, .pdf, .apk after file names",
                        checked = s.showFileExtensions,
                        onCheckedChange = viewModel::setShowFileExtensions,
                        tag = "settings_show_extensions"
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        icon = Icons.Outlined.AutoDelete,
                        title = "Use recycle bin",
                        subtitle = "Keep deleted items for 30 days",
                        checked = s.useRecycleBin,
                        onCheckedChange = viewModel::setUseRecycleBin,
                        tag = "settings_use_recycle_bin"
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        icon = Icons.Outlined.Shield,
                        title = "Confirm before deleting",
                        subtitle = "Ask confirmation before removing files",
                        checked = s.confirmBeforeDelete,
                        onCheckedChange = viewModel::setConfirmBeforeDelete,
                        tag = "settings_confirm_delete"
                    )
                }
            }

            // SECURITY
            item(key = "section_security") {
                SettingsSectionBlock(title = "SECURITY") {
                    SettingsSwitchRow(
                        icon = Icons.Outlined.Fingerprint,
                        title = "App lock",
                        subtitle = "Require biometric or device PIN on open",
                        checked = s.appLockEnabled,
                        onCheckedChange = viewModel::setAppLockEnabled,
                        tag = "settings_app_lock"
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        icon = Icons.Outlined.Lock,
                        title = "Private Vault",
                        subtitle = "AES-256-GCM encrypted folder · FLAG_SECURE",
                        onClick = {
                            onBack()
                            viewModel.selectTab(MainTab.VAULT)
                        }
                    )
                }
            }

            // TRANSFERS
            item(key = "section_transfers") {
                SettingsSectionBlock(title = "TRANSFERS") {
                    SettingsSwitchRow(
                        icon = Icons.Outlined.Wifi,
                        title = "Upload on Wi-Fi only",
                        subtitle = "Pause uploads on mobile data",
                        checked = s.wifiOnlyUpload,
                        onCheckedChange = viewModel::setWifiOnlyUpload,
                        tag = "settings_wifi_only"
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        icon = Icons.Outlined.BatteryChargingFull,
                        title = "Charging only",
                        subtitle = "Run background sync only while charging",
                        checked = s.chargingOnlyUpload,
                        onCheckedChange = viewModel::setChargingOnlyUpload,
                        tag = "settings_charging_only"
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        icon = Icons.Outlined.DataSaverOn,
                        title = "Daily mobile data limit",
                        subtitle = if (s.mobileDataLimitMb <= 0) "Unlimited" else "${s.mobileDataLimitMb} MB / day",
                        onClick = { showDataLimitDialog = true }
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        icon = Icons.Outlined.EnhancedEncryption,
                        title = "Encrypt all files",
                        subtitle = "AES-GCM encrypt uploads outside Vault too",
                        checked = s.encryptAllFiles,
                        onCheckedChange = viewModel::setEncryptAllFiles,
                        tag = "settings_encrypt_all"
                    )
                }
            }

            // FOLDER SYNC
            item(key = "section_folder_sync") {
                SettingsSectionBlock(title = "FOLDER SYNC") {
                    SettingsSwitchRow(
                        icon = Icons.Outlined.Sync,
                        title = "Auto-upload watched folders",
                        subtitle = "${s.watchedFolderUris.size} folder(s) connected",
                        checked = s.autoUploadWatchedFolders,
                        onCheckedChange = viewModel::setAutoUploadWatchedFolders,
                        tag = "settings_auto_watched"
                    )
                    s.watchedFolderUris.forEach { uri ->
                        SettingsDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = FolderWatcher.extractFolderDisplayName(uri),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.removeWatchedFolder(uri) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove folder")
                            }
                        }
                    }
                    SettingsDivider()
                    SettingsActionRow(
                        icon = Icons.Outlined.CreateNewFolder,
                        title = "Add folder",
                        subtitle = "Choose a device folder to watch via SAF",
                        onClick = onAddWatchedFolder
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        icon = Icons.Outlined.CloudUpload,
                        title = "Scan watched folders now",
                        subtitle = if (state.isScanningFolders) state.folderScanProgressText else "Check for new photos & videos",
                        onClick = { viewModel.scanWatchedFolders(false) }
                    )
                }
            }

            // STORAGE
            item(key = "section_storage") {
                SettingsSectionBlock(title = "STORAGE") {
                    SettingsActionRow(
                        icon = Icons.Outlined.CleaningServices,
                        title = "Clear download cache",
                        subtitle = "${Formatters.formatBytes(state.previewCacheBytes)} cached locally",
                        onClick = viewModel::clearDownloadCache
                    )
                }
            }

            // LANGUAGE
            item(key = "section_language") {
                SettingsSectionBlock(title = "LANGUAGE") {
                    SettingsActionRow(
                        icon = Icons.Outlined.Language,
                        title = "App language",
                        subtitle = if (s.appLanguage == "bn") "বাংলা (Bangla)" else "English",
                        onClick = { showLanguageDialog = true }
                    )
                }
            }

            // ADVANCED
            item(key = "section_advanced") {
                SettingsSectionBlock(title = "ADVANCED") {
                    SettingsActionRow(
                        icon = Icons.Outlined.Refresh,
                        title = "Rebuild file index",
                        subtitle = "Re-check folders, files and cache sizes",
                        onClick = viewModel::rebuildFileIndex
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        icon = Icons.Outlined.Description,
                        title = "Export activity log",
                        subtitle = "Save diagnostic log as .txt",
                        onClick = onExportLogs
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        icon = Icons.Outlined.Save,
                        title = "Backup & pin index",
                        subtitle = "Encrypt and pin Room index in Telegram",
                        onClick = viewModel::sendBackupIndexToTelegram
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        icon = Icons.Outlined.Restore,
                        title = "Restore from pinned index",
                        subtitle = "Recover index from your Telegram channel",
                        onClick = viewModel::restoreFromPinnedIndex
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        icon = Icons.Outlined.UploadFile,
                        title = "Export index JSON",
                        subtitle = "Save encrypted index backup locally",
                        onClick = onExportIndexJson
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        icon = Icons.Outlined.CloudDownload,
                        title = "Import index JSON",
                        subtitle = "Load an encrypted backup file",
                        onClick = onImportIndexJson
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        icon = Icons.Outlined.Policy,
                        title = "Privacy policy",
                        subtitle = "Local-first storage & Keystore encryption",
                        onClick = { showPrivacyDialog = true }
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        icon = Icons.Outlined.Info,
                        title = "About Telefy Cloud",
                        subtitle = "Version 1.0 • Telegram Bot API Storage",
                        onClick = { viewModel.openSubScreen(SubScreen.CONNECT_TELEGRAM) }
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showThemeModeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeModeDialog = false },
            title = { Text("Theme") },
            text = {
                Column {
                    listOf("LIGHT" to "Light", "DARK" to "Dark", "SYSTEM" to "Follow system").forEach { (key, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setThemeMode(key)
                                    showThemeModeDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = s.themeMode == key, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showThemeModeDialog = false }) { Text("Close") } }
        )
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text("Language") },
            text = {
                Column {
                    listOf("en" to "English", "bn" to "বাংলা (Bangla)").forEach { (code, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setAppLanguage(code)
                                    showLanguageDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = s.appLanguage == code, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLanguageDialog = false }) { Text("Close") } }
        )
    }

    if (showDataLimitDialog) {
        AlertDialog(
            onDismissRequest = { showDataLimitDialog = false },
            title = { Text("Daily mobile data limit") },
            text = {
                Column {
                    listOf(0 to "Unlimited", 100 to "100 MB / day", 250 to "250 MB / day", 500 to "500 MB / day", 1024 to "1 GB / day").forEach { (mb, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setMobileDataLimitMb(mb)
                                    showDataLimitDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = s.mobileDataLimitMb == mb, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDataLimitDialog = false }) { Text("Close") } }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy policy") },
            text = {
                Text(
                    "Telefy Cloud stores your file index locally in Room and encrypts your Telegram Bot Token, Channel ID, and Vault keys with Android Keystore AES-256-GCM.\n\nNo personal data, analytics, or files are sent to third-party servers. Uploads go strictly to the Telegram channel you configure.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(onClick = { showPrivacyDialog = false }) { Text("Got it") }
            }
        )
    }
}

@Composable
private fun ThemePreviewCard(
    title: String,
    subtitle: String,
    gradientTop: Color,
    gradientBottom: Color,
    cardColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        modifier = modifier
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(20.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .background(Brush.verticalGradient(listOf(gradientTop, gradientBottom)))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 10.dp)
                        .clip(CircleShape)
                        .background(cardColor.copy(alpha = 0.9f))
                )
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(TelefyInk),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(cardColor.copy(alpha = 0.95f))
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TelefyInk
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TelefyInk.copy(alpha = 0.65f)
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionBlock(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column { content() }
        }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.padding(horizontal = 18.dp)
    )
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}

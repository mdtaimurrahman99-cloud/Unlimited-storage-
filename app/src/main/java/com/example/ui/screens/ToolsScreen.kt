package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Splitscreen
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalLiquidGlass
import com.example.ui.theme.TelefyCharcoalCard
import com.example.ui.theme.TelefyCharcoalTrack
import com.example.ui.theme.liquidGlass
import com.example.ui.utils.Formatters
import com.example.ui.viewmodel.DriveFilter
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.SubScreen
import com.example.ui.viewmodel.TelefyUiState
import com.example.ui.viewmodel.TelefyViewModel

@Composable
fun ToolsScreen(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    onExportLogs: () -> Unit,
    onOpenActivity: () -> Unit,
    onCompressZip: () -> Unit,
    onExtractZip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val deviceStorage = remember { readDeviceStorageStats() }
    val largeFilesCount = remember(state.allDriveFiles) {
        state.allDriveFiles.count { it.entity.isSplit || it.entity.sizeBytes >= 10L * 1024L * 1024L }
    }
    val duplicateCount = remember(state.allDriveFiles) {
        state.allDriveFiles
            .map { it.entity.sha256 }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .values
            .sumOf { (it - 1).coerceAtLeast(0) }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 1. Header
        item(key = "tools_header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Tools",
                    fontSize = 34.sp,
                    lineHeight = 38.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Free up space and manage your files",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 2. Dark Charcoal Storage Analyzer Hero Card
        item(key = "storage_analyzer_hero") {
            Surface(
                onClick = { viewModel.setShowStorageSheet(true) },
                shape = RoundedCornerShape(28.dp),
                color = TelefyCharcoalCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_storage_analyzer_card")
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.1f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PieChart,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Storage analyzer",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "See what's using space",
                                color = Color(0xFFAAB2BE),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Open storage analyzer",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = Formatters.formatBytes(deviceStorage.usedBytes),
                                color = Color.White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "of ${Formatters.formatBytes(deviceStorage.totalBytes)} used",
                                color = Color(0xFFAAB2BE),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                        Text(
                            text = "${deviceStorage.percent}%",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(TelefyCharcoalTrack)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(deviceStorage.fraction.coerceAtLeast(0.03f))
                                .height(7.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    }
                }
            }
        }

        // 3. Clean up grouped white card
        item(key = "cleanup_group") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Clean up",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(shape = RoundedCornerShape(28.dp))
                ) {
                    Column {
                        ToolRowItem(
                            icon = Icons.Outlined.Splitscreen,
                            title = "Large files",
                            subtitle = "$largeFilesCount file(s) over 10 MB or split",
                            onClick = { viewModel.openCollectionFilter(DriveFilter.SPLIT) },
                            tag = "tools_large_files"
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        ToolRowItem(
                            icon = Icons.Outlined.FileCopy,
                            title = "Duplicates",
                            subtitle = if (state.duplicateGroups.isNotEmpty()) {
                                "${state.duplicateGroups.size} sets · ${Formatters.formatBytes(state.duplicateReclaimableBytes)} reclaimable"
                            } else {
                                "Checked automatically via SHA-256"
                            },
                            onClick = { viewModel.openSubScreen(SubScreen.DUPLICATES) },
                            tag = "tools_duplicates"
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        ToolRowItem(
                            icon = Icons.Outlined.CleaningServices,
                            title = "Free up space",
                            subtitle = if (state.freeSpaceSummary.fileCount > 0) {
                                "${state.freeSpaceSummary.fileCount} verified · ${Formatters.formatBytes(state.freeSpaceSummary.reclaimableBytes)}"
                            } else {
                                "Clear device copies of verified backups"
                            },
                            onClick = { viewModel.setShowStorageSheet(true) },
                            tag = "tools_free_up_space"
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        ToolRowItem(
                            icon = Icons.Outlined.DeleteOutline,
                            title = "Recycle bin",
                            subtitle = if (state.trashedCount > 0) "${state.trashedCount} item(s) · Restore or delete" else "Restore or permanently delete",
                            onClick = { viewModel.openSubScreen(SubScreen.RECYCLE_BIN) },
                            tag = "tools_recycle_bin"
                        )
                    }
                }
            }
        }

        // 4. Files & Backup Tools grouped white card
        item(key = "files_tools_group") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Files & cloud",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(shape = RoundedCornerShape(28.dp))
                ) {
                    Column {
                        ToolRowItem(
                            icon = Icons.Outlined.Download,
                            title = "Downloads",
                            subtitle = "Browse synced & imported files",
                            onClick = { viewModel.openCollectionFilter(DriveFilter.ALL) },
                            tag = "tools_downloads"
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        ToolRowItem(
                            icon = Icons.Outlined.VisibilityOff,
                            title = "Hidden files",
                            subtitle = "Dot-files and hidden folders",
                            onClick = { viewModel.openSubScreen(SubScreen.HIDDEN_FILES) },
                            tag = "tools_hidden_files"
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        ToolRowItem(
                            icon = Icons.Outlined.PhoneAndroid,
                            title = "Apps",
                            subtitle = "Installed apps, info and APK sharing",
                            onClick = { viewModel.openSubScreen(SubScreen.APPS) },
                            tag = "tools_apps"
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        ToolRowItem(
                            icon = Icons.Outlined.FolderZip,
                            title = "Compress",
                            subtitle = "Zip files into a single archive",
                            onClick = onCompressZip,
                            tag = "tools_compress"
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        ToolRowItem(
                            icon = Icons.Outlined.Unarchive,
                            title = "Extract",
                            subtitle = "Unpack .zip safely into library",
                            onClick = onExtractZip,
                            tag = "tools_extract"
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        ToolRowItem(
                            icon = Icons.Outlined.Lock,
                            title = "Private Vault",
                            subtitle = "End-to-end encrypted · Biometric & PIN",
                            onClick = { viewModel.selectTab(MainTab.VAULT) },
                            tag = "tools_vault"
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        ToolRowItem(
                            icon = Icons.Outlined.CloudSync,
                            title = "Background sync",
                            subtitle = "Upload pending chunks & scan watched folders",
                            onClick = { viewModel.scheduleBackgroundSyncNow() },
                            tag = "tools_bg_sync"
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        ToolRowItem(
                            icon = Icons.Outlined.Save,
                            title = "Backup & pin index",
                            subtitle = "Upload daily encrypted index to Telegram",
                            onClick = { viewModel.sendBackupIndexToTelegram() },
                            tag = "tools_backup_index"
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        ToolRowItem(
                            icon = Icons.Outlined.Restore,
                            title = "Restore from pinned index",
                            subtitle = "Recover albums, files & thumbnails",
                            onClick = { viewModel.restoreFromPinnedIndex() },
                            tag = "tools_restore_index"
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        ToolRowItem(
                            icon = Icons.Outlined.History,
                            title = "Transfers & activity",
                            subtitle = "${state.activeTransferCount} active · ${state.activityLogs.size} logs",
                            onClick = onOpenActivity,
                            tag = "tools_activity"
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        ToolRowItem(
                            icon = Icons.Outlined.Description,
                            title = "Export activity log",
                            subtitle = "Save diagnostic log as .txt file",
                            onClick = onExportLogs,
                            tag = "tools_export_logs"
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        ToolRowItem(
                            icon = Icons.Outlined.Settings,
                            title = "Settings",
                            subtitle = "Themes, transfers, security and storage",
                            onClick = { viewModel.openSubScreen(SubScreen.SETTINGS) },
                            tag = "tools_settings"
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DarkMode,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Dark theme",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (state.settings.isDarkTheme) "On" else "Off",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.settings.isDarkTheme,
                                onCheckedChange = viewModel::toggleDarkTheme,
                                modifier = Modifier.testTag("tools_dark_mode_switch")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Normal,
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

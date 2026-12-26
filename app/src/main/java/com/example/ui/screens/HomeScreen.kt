package com.example.ui.screens

import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.FaceRetouchingNatural
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.example.ui.theme.PhotosBlue
import com.example.ui.theme.PhotosGreen
import com.example.ui.theme.PhotosPurple
import com.example.ui.theme.TelefyBrown
import com.example.ui.theme.TelefyCharcoalCard
import com.example.ui.theme.TelefyCharcoalTrack
import com.example.ui.theme.TelefyInk
import com.example.ui.theme.liquidGlass
import com.example.ui.utils.FileCategory
import com.example.ui.utils.Formatters
import com.example.ui.viewmodel.DriveFilter
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.SubScreen
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.data.local.DeviceCategoryCounts
import com.example.data.local.DeviceMediaStoreLoader
import com.example.ui.viewmodel.TelefyUiState
import com.example.ui.viewmodel.TelefyViewModel
import java.util.Calendar

data class DeviceStorageStats(
    val usedBytes: Long,
    val totalBytes: Long
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val percent: Int
        get() = (fraction * 100f).toInt().coerceIn(0, 100)
}

fun readDeviceStorageStats(): DeviceStorageStats {
    return runCatching {
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes
        val avail = stat.availableBytes
        val used = (total - avail).coerceAtLeast(0L)
        DeviceStorageStats(usedBytes = used, totalBytes = total)
    }.getOrDefault(DeviceStorageStats(0L, 0L))
}

@Composable
fun HomeScreen(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    onOpenActivity: () -> Unit,
    onOpenPeople: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val glass = LocalLiquidGlass.current
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    var deviceStorage by remember { mutableStateOf(DeviceStorageStats(0L, 0L)) }
    var deviceCounts by remember { mutableStateOf(DeviceCategoryCounts()) }
    var countRefreshTick by remember { mutableStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        countRefreshTick++
    }
    LaunchedEffect(countRefreshTick) {
        deviceStorage = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            readDeviceStorageStats()
        }
        deviceCounts = DeviceMediaStoreLoader.loadCategoryCounts(context)
    }
    val libraryAudioCount = remember(state.allDriveFiles) {
        state.allDriveFiles.count { it.category == FileCategory.AUDIO }
    }
    val imagesCount = if (deviceCounts.images > 0) deviceCounts.images else state.photosCount
    val videosCount = if (deviceCounts.videos > 0) deviceCounts.videos else state.videosCount
    val audioCount = if (deviceCounts.audio > 0) deviceCounts.audio else libraryAudioCount
    val docsCount = if (deviceCounts.docs > 0) deviceCounts.docs else state.docsCount
    val appsCount = if (deviceCounts.apps > 0) deviceCounts.apps else state.appsCount
    val archivesCount = if (deviceCounts.archives > 0) deviceCounts.archives else state.archivesCount
    val isConnected = state.settings.isTelegramConfigured

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Greeting + Telefy Wordmark + Monogram Circle
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Normal
                    )
                    Text(
                        text = "Telefy",
                        fontSize = 34.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(TelefyCharcoalCard)
                        .clickable { viewModel.openSubScreen(SubScreen.SETTINGS) }
                        .testTag("home_monogram_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "T",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // 2. Pill Search Bar
        item(key = "search_pill") {
            Surface(
                onClick = { viewModel.selectTab(MainTab.SEARCH) },
                shape = CircleShape,
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .liquidGlass(shape = CircleShape, elevated = true)
                    .testTag("home_search_pill")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Search files, photos, folders",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 3. Dark Charcoal Telefy Cloud Hero Card
        item(key = "cloud_hero") {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = TelefyCharcoalCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_cloud_hero_card")
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cloud,
                                contentDescription = null,
                                tint = PhotosBlue,
                                modifier = Modifier.size(30.dp)
                            )
                            Icon(
                                imageVector = Icons.Rounded.Send,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier
                                    .size(13.dp)
                                    .padding(top = 1.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Telefy Cloud",
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (isConnected) PhotosGreen else Color(0xFF9CA3AF))
                                )
                                Text(
                                    text = if (isConnected) {
                                        "Connected • ${state.backedUpCount} backed up"
                                    } else {
                                        "Not connected"
                                    },
                                    color = Color(0xFFB4BCC8),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    Text(
                        text = if (isConnected) {
                            if (state.pendingBackupCount > 0) {
                                "${state.pendingBackupCount} item(s) waiting to upload in original quality to your private Telegram channel."
                            } else {
                                "All synced files are safely stored in your own Telegram channel with encrypted Keystore credentials."
                            }
                        } else {
                            "Use your Telegram as a private cloud drive. Files stay in your own account."
                        },
                        color = Color(0xFFCBD2DC),
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 21.sp
                    )

                    // White inset pill CTA matching screenshot #6
                    Surface(
                        onClick = {
                            if (isConnected && state.pendingBackupCount > 0) {
                                viewModel.backupAllPhotos(silent = false)
                            } else {
                                viewModel.selectTab(MainTab.SETTINGS)
                            }
                        },
                        shape = CircleShape,
                        color = Color.White,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("home_connect_cta")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 20.dp, end = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    !isConnected -> "Connect Telegram"
                                    state.isBackingUpAll -> "Backing up..."
                                    state.pendingBackupCount > 0 -> "Back up ${state.pendingBackupCount} pending"
                                    else -> "Open Cloud"
                                },
                                color = TelefyInk,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(TelefyInk),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Private Vault White Card
        item(key = "private_vault_card") {
            Surface(
                onClick = { viewModel.selectTab(MainTab.VAULT) },
                shape = RoundedCornerShape(26.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(26.dp))
                    .testTag("home_private_vault_card")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (glass.isDark) TelefyInk else Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Private Vault",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(PhotosGreen)
                            )
                            Text(
                                text = "End-to-end encrypted · PIN & Fingerprint",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Open Private Vault",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 5. Library Grouped Card
        item(key = "library_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Library",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onBackground,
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
                        TelefyLibraryRow(
                            icon = Icons.Outlined.PhotoLibrary,
                            title = "Photos & videos",
                            subtitle = if (imagesCount + videosCount > 0) {
                                "${imagesCount + videosCount} items · On this phone"
                            } else {
                                "On this phone"
                            },
                            onClick = { viewModel.selectTab(MainTab.GALLERY) },
                            tag = "home_library_photos"
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        TelefyLibraryRow(
                            icon = Icons.Outlined.MusicNote,
                            title = "Music",
                            subtitle = if (audioCount > 0) {
                                "$audioCount track(s) · Songs, albums, playlists"
                            } else {
                                "Songs, albums, playlists"
                            },
                            onClick = { viewModel.openCollectionFilter(DriveFilter.AUDIO) },
                            tag = "home_library_music"
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        TelefyLibraryRow(
                            icon = Icons.Outlined.FaceRetouchingNatural,
                            title = "People",
                            subtitle = "Grouped by face",
                            onClick = onOpenPeople,
                            tag = "home_library_people"
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        TelefyLibraryRow(
                            icon = Icons.Outlined.StarOutline,
                            title = "Starred",
                            subtitle = if (state.favoritesCount > 0) {
                                "${state.favoritesCount} favorites · Cloud and device"
                            } else {
                                "Cloud and device"
                            },
                            onClick = { viewModel.openCollectionFilter(DriveFilter.STARRED) },
                            tag = "home_library_starred"
                        )
                    }
                }
            }
        }

        // 6. On this device Category Dot Pills
        item(key = "on_device_chips") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "On this device",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DeviceCountPill(
                        dotColor = PhotosGreen,
                        label = "Images",
                        count = imagesCount,
                        onClick = { viewModel.selectTab(MainTab.GALLERY) }
                    )
                    DeviceCountPill(
                        dotColor = PhotosPurple,
                        label = "Videos",
                        count = videosCount,
                        onClick = { viewModel.selectTab(MainTab.GALLERY) }
                    )
                    DeviceCountPill(
                        dotColor = TelefyBrown,
                        label = "Audio",
                        count = audioCount,
                        onClick = { viewModel.openSearchWithChip("Audio") }
                    )
                    DeviceCountPill(
                        dotColor = PhotosBlue,
                        label = "Docs",
                        count = docsCount,
                        onClick = { viewModel.openSearchWithChip("Docs") }
                    )
                    DeviceCountPill(
                        dotColor = Color(0xFF0F766E),
                        label = "Apps",
                        count = appsCount,
                        onClick = { viewModel.openSearchWithChip("Apps") }
                    )
                    DeviceCountPill(
                        dotColor = Color(0xFF9333EA),
                        label = "Archives",
                        count = archivesCount,
                        onClick = { viewModel.openSearchWithChip("Archives") }
                    )
                }
            }
        }

        // 7. Phone Storage Card (real StatFs telemetry!)
        item(key = "phone_storage") {
            Surface(
                onClick = { viewModel.setShowStorageSheet(true) },
                shape = RoundedCornerShape(26.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(26.dp))
                    .testTag("home_storage_card")
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Phone storage",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${deviceStorage.percent}%",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(deviceStorage.fraction.coerceAtLeast(0.03f))
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(if (glass.isDark) Color.White else TelefyInk)
                        )
                    }

                    Text(
                        text = "${Formatters.formatBytes(deviceStorage.usedBytes)} of ${Formatters.formatBytes(deviceStorage.totalBytes)} used · Library ${Formatters.formatBytes(state.totalDriveBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TelefyLibraryRow(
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
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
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

@Composable
private fun DeviceCountPill(
    dotColor: Color,
    label: String,
    count: Int,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Transparent,
        modifier = Modifier
            .height(48.dp)
            .liquidGlass(shape = CircleShape, elevated = true)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Normal
            )
            Text(
                text = "$count",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

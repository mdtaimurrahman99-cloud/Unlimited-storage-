package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import coil.request.ImageRequest
import com.example.data.local.DeviceMediaItem
import com.example.data.local.DeviceMediaPermissionState
import com.example.data.local.DeviceMediaStoreLoader
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.theme.LocalLiquidGlass
import com.example.ui.theme.PhotosGreen
import com.example.ui.theme.TelefyInk
import com.example.ui.theme.liquidGlass
import com.example.ui.utils.FileCategory
import com.example.ui.utils.resolveDisplayThumbnailFile
import com.example.ui.viewmodel.DisplayFile
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.TelefyUiState
import com.example.ui.viewmodel.TelefyViewModel
import kotlinx.coroutines.launch
import java.io.File

private enum class GalleryChip(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    ALBUMS("Albums"),
    CLOUD("Cloud")
}

private data class DeviceAlbumBucket(
    val name: String,
    val coverItem: DeviceMediaItem,
    val items: List<DeviceMediaItem>
)

@Composable
fun GalleryScreen(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    onPickGalleryMedia: () -> Unit,
    onExportFile: (DisplayFile) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val glass = LocalLiquidGlass.current
    val chunksBaseDir = remember(context) { File(context.filesDir, "chunks") }

    var activeChip by remember { mutableStateOf(GalleryChip.ALL) }
    var selectedAlbumName by remember { mutableStateOf<String?>(null) }
    var sortAsc by remember { mutableStateOf(false) }
    var permState by remember { mutableStateOf(DeviceMediaStoreLoader.permissionState(context)) }
    var deviceMedia by remember { mutableStateOf<List<DeviceMediaItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    var viewerItems by remember { mutableStateOf<List<DeviceMediaItem>>(emptyList()) }
    var viewerInitialIndex by remember { mutableIntStateOf(0) }
    var showViewer by remember { mutableStateOf(false) }
    var pendingDeleteMedia by remember { mutableStateOf<DeviceMediaItem?>(null) }
    var activeVideoPlayer by remember { mutableStateOf<PlayableMediaRequest?>(null) }

    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permState = DeviceMediaStoreLoader.permissionState(context)
        reloadNonce++
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val refreshed = DeviceMediaStoreLoader.permissionState(context)
        permState = refreshed
        if (refreshed != DeviceMediaPermissionState.DENIED) {
            reloadNonce++
        }
    }

    LaunchedEffect(permState, sortAsc, reloadNonce) {
        if (permState == DeviceMediaPermissionState.DENIED) {
            deviceMedia = emptyList()
            return@LaunchedEffect
        }
        isLoading = true
        deviceMedia = DeviceMediaStoreLoader.loadDeviceMedia(context, sortAsc = sortAsc)
        isLoading = false
    }

    BackHandler(enabled = selectedAlbumName != null) {
        selectedAlbumName = null
    }

    val columnsSetting = state.settings.galleryColumns.coerceIn(2, 4)
    val circleBg = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk
    val circleFg = if (glass.isDark) TelefyInk else Color.White

    val filteredDeviceMedia = remember(deviceMedia, activeChip, selectedAlbumName) {
        val base = when {
            selectedAlbumName != null -> deviceMedia.filter {
                it.bucketName.ifBlank { "Other" } == selectedAlbumName
            }
            activeChip == GalleryChip.PHOTOS -> deviceMedia.filter { !it.isVideo }
            activeChip == GalleryChip.VIDEOS -> deviceMedia.filter { it.isVideo }
            else -> deviceMedia
        }
        base
    }

    val deviceTimeline = remember(filteredDeviceMedia) {
        DeviceMediaStoreLoader.groupByTimeline(filteredDeviceMedia)
    }

    val deviceAlbums = remember(deviceMedia) {
        deviceMedia
            .groupBy { it.bucketName.ifBlank { "Other" } }
            .map { (name, items) -> DeviceAlbumBucket(name, items.first(), items) }
            .sortedByDescending { it.items.size }
    }

    val allCloudMedia = remember(state.galleryTimeline) {
        state.galleryTimeline.values.flatten()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Telefy Paper / Silver Glass Top Bar matching Screenshots
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = {
                    if (selectedAlbumName != null) {
                        selectedAlbumName = null
                    } else {
                        viewModel.selectTab(MainTab.HOME)
                    }
                },
                shape = CircleShape,
                color = circleBg,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("gallery_back_home_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = if (selectedAlbumName != null) "Back to albums" else "Back to Home",
                        tint = circleFg,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Text(
                text = selectedAlbumName ?: "Photos & videos",
                fontSize = 26.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Surface(
                onClick = { sortAsc = !sortAsc },
                shape = CircleShape,
                color = circleBg,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("gallery_sort_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = if (sortAsc) "Sort newest first" else "Sort oldest first",
                        tint = circleFg,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Surface(
                onClick = {
                    val next = when (columnsSetting) {
                        2 -> 3
                        3 -> 4
                        else -> 2
                    }
                    viewModel.setGalleryColumns(next)
                },
                shape = CircleShape,
                color = circleBg,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("gallery_density_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.GridView,
                        contentDescription = "Change grid columns",
                        tint = circleFg,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Surface(
                onClick = onPickGalleryMedia,
                shape = CircleShape,
                color = circleBg,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("gallery_backup_fab")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.AddPhotoAlternate,
                        contentDescription = "Add photos to cloud",
                        tint = circleFg,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }

        // Telefy Pill Filter Chips matching Search Screen Screenshot
        if (selectedAlbumName == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GalleryChip.entries.forEach { chip ->
                    val selected = activeChip == chip
                    Surface(
                        onClick = { activeChip = chip },
                        shape = CircleShape,
                        color = if (selected) circleBg else MaterialTheme.colorScheme.surface,
                        shadowElevation = if (selected || glass.isDark) 0.dp else 0.5.dp,
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("gallery_chip_${chip.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = chip.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Normal,
                                color = if (selected) circleFg else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Content Switch
        if (activeChip == GalleryChip.CLOUD && selectedAlbumName == null) {
            CloudPhotosGridContent(
                state = state,
                viewModel = viewModel,
                chunksBaseDir = chunksBaseDir,
                allCloudMedia = allCloudMedia,
                columnsSetting = columnsSetting,
                onPickGalleryMedia = onPickGalleryMedia
            )
        } else if (permState == DeviceMediaPermissionState.DENIED) {
            DeviceMediaPermissionCard(
                onGrantAccess = {
                    mediaPermissionLauncher.launch(DeviceMediaStoreLoader.requiredMediaPermissions())
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 112.dp)
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                if (permState == DeviceMediaPermissionState.GRANTED_LIMITED) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Showing selected photos & videos",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    mediaPermissionLauncher.launch(DeviceMediaStoreLoader.requiredMediaPermissions())
                                }
                            ) {
                                Text("Manage", color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }

                if (isLoading && deviceMedia.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 112.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.onBackground)
                    }
                } else if (activeChip == GalleryChip.ALBUMS && selectedAlbumName == null) {
                    if (deviceAlbums.isEmpty()) {
                        EmptyMediaState("No albums found on this device")
                    } else {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val cols = when {
                                maxWidth >= 840.dp -> 5
                                maxWidth >= 560.dp -> 4
                                else -> 3
                            }
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(cols),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(deviceAlbums, key = { it.name }) { album ->
                                    DeviceAlbumTile(
                                        album = album,
                                        onClick = { selectedAlbumName = album.name }
                                    )
                                }
                            }
                        }
                    }
                } else if (filteredDeviceMedia.isEmpty()) {
                    EmptyMediaState(
                        when (activeChip) {
                            GalleryChip.PHOTOS -> "No photos found on this device"
                            GalleryChip.VIDEOS -> "No videos found on this device"
                            else -> "No photos or videos found"
                        }
                    )
                } else {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val effectiveColumns = when {
                            maxWidth >= 840.dp -> columnsSetting + 2
                            maxWidth >= 580.dp -> columnsSetting + 1
                            else -> columnsSetting
                        }

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(effectiveColumns),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 6.dp,
                                bottom = 116.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.testTag("device_photos_grid")
                        ) {
                            deviceTimeline.forEach { (dateLabel, itemsInGroup) ->
                                item(
                                    key = "header_$dateLabel",
                                    span = { GridItemSpan(effectiveColumns) },
                                    contentType = "date_header"
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 12.dp, bottom = 4.dp, start = 2.dp, end = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = dateLabel,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Normal,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        Text(
                                            text = "${itemsInGroup.size}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                items(
                                    items = itemsInGroup,
                                    key = { "${it.isVideo}_${it.id}" },
                                    contentType = { "device_media_tile" }
                                ) { media ->
                                    DevicePhotoGridTile(
                                        item = media,
                                        onClick = {
                                            val idx = filteredDeviceMedia.indexOfFirst {
                                                it.id == media.id && it.isVideo == media.isVideo
                                            }.coerceAtLeast(0)
                                            viewerItems = filteredDeviceMedia
                                            viewerInitialIndex = idx
                                            showViewer = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showViewer && viewerItems.isNotEmpty()) {
        DeviceMediaViewerModal(
            items = viewerItems,
            initialIndex = viewerInitialIndex,
            onClose = { showViewer = false },
            onOpenVideo = { media ->
                val videoPlaylist = viewerItems.filter { it.isVideo }.map {
                    PlayableMediaRequest(
                        uri = it.uri,
                        title = it.name,
                        subtitle = it.bucketName.ifBlank { "Device video" },
                        mimeType = it.mimeType,
                        isVideo = true
                    )
                }
                val startIdx = viewerItems.filter { it.isVideo }.indexOfFirst { it.id == media.id }.coerceAtLeast(0)
                activeVideoPlayer = PlayableMediaRequest(
                    uri = media.uri,
                    title = media.name,
                    subtitle = media.bucketName.ifBlank { "Device video" },
                    mimeType = media.mimeType,
                    isVideo = true,
                    playlist = videoPlaylist,
                    initialIndex = startIdx
                )
            },
            onShare = { media ->
                DeviceMediaStoreLoader.shareMediaItem(context, media).onFailure {
                    viewModel.showMessage("Could not share '${media.name}'")
                }
            },
            onBackupToTelegram = { media ->
                if (!state.settings.isTelegramConfigured) {
                    viewModel.showMessage("Connect Telegram in Cloud tab first")
                } else {
                    viewModel.uploadFiles(listOf(media.uri), toVault = false)
                }
            },
            onMoveToVault = { media ->
                if (!state.settings.isVaultConfigured) {
                    showViewer = false
                    viewModel.selectTab(MainTab.VAULT)
                    viewModel.showMessage("Set up your Private Vault first")
                } else {
                    viewModel.uploadFiles(listOf(media.uri), toVault = true)
                    viewModel.showMessage("Encrypting '${media.name}' into Private Vault")
                }
            },
            onDelete = { media ->
                pendingDeleteMedia = media
            }
        )
    }

    pendingDeleteMedia?.let { media ->
        ConfirmDeleteDialog(
            title = "Delete '${media.name}'?",
            message = "This item will be permanently removed from your device.",
            confirmLabel = "Delete",
            onConfirm = {
                pendingDeleteMedia = null
                scope.launch {
                    DeviceMediaStoreLoader.deleteMediaItem(context, media)
                        .onSuccess {
                            viewModel.showMessage("Deleted '${media.name}'")
                            showViewer = false
                            reloadNonce++
                        }
                        .onFailure { err ->
                            viewModel.showMessage(err.message ?: "Permission needed to delete this item")
                        }
                }
            },
            onDismiss = { pendingDeleteMedia = null }
        )
    }

    activeVideoPlayer?.let { req ->
        DeviceMediaPlayerDialog(
            request = req,
            onClose = { activeVideoPlayer = null }
        )
    }
}

@Composable
private fun DeviceMediaPermissionCard(
    onGrantAccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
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
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = "Photos & videos access",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Text(
                    text = "Allow photos & videos",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Allow access to display all photos, videos, and albums from this device.",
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
                        .testTag("grant_media_permission_button")
                ) {
                    Text(
                        text = "Allow access",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun DevicePhotoGridTile(
    item: DeviceMediaItem,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val request = remember(item.uri) {
        ImageRequest.Builder(context)
            .data(item.uri)
            .crossfade(140)
            .build()
    }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .testTag("device_photo_${item.id}")
    ) {
        AsyncImage(
            model = request,
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        if (item.isVideo) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Video",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    if (item.durationMs > 0L) {
                        Text(
                            text = DeviceMediaStoreLoader.formatDuration(item.durationMs),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceAlbumTile(
    album: DeviceAlbumBucket,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val request = remember(album.coverItem.uri) {
        ImageRequest.Builder(context)
            .data(album.coverItem.uri)
            .crossfade(140)
            .build()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("device_album_${album.name}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            AsyncImage(
                model = request,
                contentDescription = album.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Normal,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = "${album.items.size}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun EmptyMediaState(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 112.dp, start = 24.dp, end = 24.dp),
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
                    .size(72.dp)
                    .liquidGlass(shape = CircleShape, elevated = true)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = message,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            Text(
                text = message,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun CloudPhotosGridContent(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    chunksBaseDir: File,
    allCloudMedia: List<DisplayFile>,
    columnsSetting: Int,
    onPickGalleryMedia: () -> Unit
) {
    val glass = LocalLiquidGlass.current
    if (state.galleryTimeline.isEmpty()) {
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
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudQueue,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "No cloud backups yet",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Normal
                    )
                    Text(
                        text = "Select photos or videos from your device to back up to Telegram Cloud.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onPickGalleryMedia,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk,
                            contentColor = if (glass.isDark) TelefyInk else Color.White
                        ),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Back up photos")
                    }
                }
            }
        }
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val effectiveColumns = when {
            maxWidth >= 840.dp -> columnsSetting + 2
            maxWidth >= 580.dp -> columnsSetting + 1
            else -> columnsSetting
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(effectiveColumns),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 116.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (state.isBackingUpAll || state.pendingBackupCount > 0 || state.allMediaFiles.isNotEmpty()) {
                item(span = { GridItemSpan(effectiveColumns) }) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(shape = RoundedCornerShape(20.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        state.isBackingUpAll -> Icons.Outlined.CloudUpload
                                        state.pendingBackupCount > 0 -> Icons.Outlined.CloudQueue
                                        else -> Icons.Outlined.CloudDone
                                    },
                                    contentDescription = null,
                                    tint = if (state.pendingBackupCount == 0 && !state.isBackingUpAll) PhotosGreen else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = when {
                                        state.isBackingUpAll -> state.backupAllProgressText.ifBlank { "Backing up..." }
                                        state.pendingBackupCount > 0 -> "${state.pendingBackupCount} pending upload"
                                        else -> "${state.backedUpCount} backed up to Telegram"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                if (state.settings.isBotApiConfigured) {
                                    IconButton(
                                        onClick = { viewModel.syncFromTelegramChannel(silent = false) }
                                    ) {
                                        Icon(Icons.Outlined.CloudSync, contentDescription = "Sync from Telegram")
                                    }
                                }
                                if (state.pendingBackupCount > 0 && !state.isBackingUpAll) {
                                    Button(
                                        onClick = { viewModel.backupAllPhotos(silent = false) },
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk,
                                            contentColor = if (glass.isDark) TelefyInk else Color.White
                                        )
                                    ) {
                                        Text("Back up")
                                    }
                                }
                            }
                            if (state.isBackingUpAll) {
                                LinearProgressIndicator(
                                    progress = { state.backupAllFraction.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape)
                                )
                            }
                        }
                    }
                }
            }

            state.galleryTimeline.forEach { (dateLabel, itemsInGroup) ->
                item(
                    key = "cloud_header_$dateLabel",
                    span = { GridItemSpan(effectiveColumns) }
                ) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                items(itemsInGroup, key = { "cloud_media_${it.entity.id}" }) { mediaItem ->
                    val thumbFile = remember(mediaItem.entity.id, mediaItem.entity.thumbnailLocalPath) {
                        if (mediaItem.category == FileCategory.IMAGE) {
                            resolveDisplayThumbnailFile(chunksBaseDir, mediaItem.entity)
                        } else null
                    }
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { viewModel.openPreview(mediaItem, allCloudMedia) }
                    ) {
                        if (thumbFile != null) {
                            AsyncImage(
                                model = thumbFile,
                                contentDescription = mediaItem.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (mediaItem.category == FileCategory.VIDEO) {
                                        Icons.Outlined.VideoLibrary
                                    } else {
                                        Icons.Outlined.PhotoLibrary
                                    },
                                    contentDescription = mediaItem.displayName,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (mediaItem.entity.telegramFileId != null) {
                            Icon(
                                imageVector = Icons.Outlined.CloudDone,
                                contentDescription = "Backed up",
                                tint = PhotosGreen,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

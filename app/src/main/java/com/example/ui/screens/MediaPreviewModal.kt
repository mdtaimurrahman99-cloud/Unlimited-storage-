package com.example.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Rational
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.ui.PlayerView
import com.example.media.TelefyPlaybackService
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.local.ChunkEntity
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.categoryVisual
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.utils.FileCategory
import com.example.ui.utils.Formatters
import com.example.ui.viewmodel.DisplayFile
import com.example.ui.viewmodel.PreviewUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaPreviewModal(
    previewState: PreviewUiState,
    onClose: () -> Unit,
    onResolvePageFile: suspend (DisplayFile) -> File?,
    onExportFile: (DisplayFile) -> Unit,
    onToggleFavorite: (DisplayFile) -> Unit,
    onToggleArchive: (DisplayFile) -> Unit,
    onMoveToVault: (DisplayFile) -> Unit,
    onTrashFile: (DisplayFile) -> Unit,
    onUpdateCaption: (DisplayFile, String) -> Unit,
    onSaveEditedPhoto: (DisplayFile, ByteArray) -> Unit
) {
    if (previewState is PreviewUiState.Hidden) return

    val context = LocalContext.current
    val chunksBaseDir = remember(context) { File(context.filesDir, "chunks") }

    var showChrome by remember { mutableStateOf(true) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var overflowOpen by remember { mutableStateOf(false) }
    var isCurrentPageZoomed by remember { mutableStateOf(false) }

    val baseFile = when (previewState) {
        is PreviewUiState.Loading -> previewState.file
        is PreviewUiState.Ready -> previewState.file
        is PreviewUiState.Error -> previewState.file
        PreviewUiState.Hidden -> null
    }

    val swipeItems = remember(previewState) {
        when (previewState) {
            is PreviewUiState.Ready -> {
                if (previewState.gallerySiblings.isNotEmpty() &&
                    (previewState.file.category == FileCategory.IMAGE || previewState.file.category == FileCategory.VIDEO)
                ) {
                    previewState.gallerySiblings
                } else {
                    listOf(previewState.file)
                }
            }
            else -> emptyList()
        }
    }

    val targetFileId = (previewState as? PreviewUiState.Ready)?.file?.entity?.id
    val initialPage = remember(targetFileId, swipeItems) {
        if (targetFileId == null || swipeItems.isEmpty()) 0
        else swipeItems.indexOfFirst { it.entity.id == targetFileId }.coerceAtLeast(0)
    }

    // Create a fresh PagerState strictly once Ready with the tapped photo's exact initialPage
    // (avoids getting stuck at page 0 when transitioning from PreviewUiState.Loading).
    val pagerState = remember(previewState is PreviewUiState.Ready, targetFileId, swipeItems.size) {
        androidx.compose.foundation.pager.PagerState(
            currentPage = initialPage,
            currentPageOffsetFraction = 0f,
            pageCount = { swipeItems.size.coerceAtLeast(1) }
        )
    }

    // Keep track of the currently visible item as the user swipes
    val activeFile: DisplayFile? = remember(pagerState.currentPage, swipeItems, baseFile) {
        if (swipeItems.isNotEmpty() && pagerState.currentPage in swipeItems.indices) {
            swipeItems[pagerState.currentPage]
        } else baseFile
    }

    // Resolve local file for the active swiped page (used by Share / Edit / Info)
    var activeLocalFile by remember(activeFile?.entity?.id) {
        mutableStateOf(
            if (previewState is PreviewUiState.Ready && activeFile?.entity?.id == previewState.file.entity.id) {
                previewState.localFile
            } else {
                activeFile?.takeIf { it.category == FileCategory.IMAGE && !it.entity.isSplit && !it.entity.isEncrypted }?.let {
                    File(chunksBaseDir, "${it.entity.id}/part_000.bin").takeIf { f -> f.exists() }
                }
            }
        )
    }

    LaunchedEffect(activeFile?.entity?.id) {
        isCurrentPageZoomed = false
        val target = activeFile ?: return@LaunchedEffect
        if (activeLocalFile == null || !activeLocalFile!!.exists()) {
            activeLocalFile = onResolvePageFile(target)
        }
    }

    val isImmersiveMedia = activeFile?.category == FileCategory.IMAGE || activeFile?.category == FileCategory.VIDEO

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isImmersiveMedia) Color.Black else MaterialTheme.colorScheme.background)
        ) {
            when (previewState) {
                is PreviewUiState.Loading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = if (isImmersiveMedia) Color.White else MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Opening ${previewState.file.displayName}...",
                            color = if (isImmersiveMedia) Color.White else MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                is PreviewUiState.Error -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Preview Unavailable", style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text(
                            text = previewState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                is PreviewUiState.Ready -> {
                    if (isImmersiveMedia && swipeItems.isNotEmpty()) {
                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = !isCurrentPageZoomed,
                            pageSpacing = 12.dp,
                            beyondViewportPageCount = 1,
                            key = { idx -> swipeItems[idx].entity.id },
                            modifier = Modifier.fillMaxSize()
                        ) { pageIdx ->
                            val pageItem = swipeItems[pageIdx]
                            val fastLocal = remember(pageItem.entity.id) {
                                if (pageItem.entity.id == previewState.file.entity.id) {
                                    previewState.localFile
                                } else if (pageItem.category == FileCategory.IMAGE && !pageItem.entity.isSplit && !pageItem.entity.isEncrypted) {
                                    File(chunksBaseDir, "${pageItem.entity.id}/part_000.bin").takeIf { it.exists() }
                                } else null
                            }
                            var resolvedPageFile by remember(pageItem.entity.id, fastLocal?.absolutePath) {
                                mutableStateOf(fastLocal)
                            }
                            LaunchedEffect(pageItem.entity.id) {
                                if (resolvedPageFile == null || !resolvedPageFile!!.exists()) {
                                    resolvedPageFile = onResolvePageFile(pageItem)
                                }
                            }

                            val fileForPage = resolvedPageFile
                            if (fileForPage == null) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = Color.White)
                                }
                            } else {
                                when (pageItem.category) {
                                    FileCategory.IMAGE -> ZoomableImagePage(
                                        file = fileForPage,
                                        isCurrentPage = pagerState.currentPage == pageIdx,
                                        contentDescription = pageItem.displayName,
                                        onSingleTap = { showChrome = !showChrome },
                                        onZoomChanged = { zoomed ->
                                            if (pagerState.currentPage == pageIdx) {
                                                isCurrentPageZoomed = zoomed
                                            }
                                        }
                                    )
                                    FileCategory.VIDEO -> VideoPlayerPreview(
                                        localFile = fileForPage,
                                        fileName = pageItem.displayName,
                                        rawMime = pageItem.displayMime,
                                        isCurrentPage = pagerState.currentPage == pageIdx
                                    )
                                    else -> Unit
                                }
                            }
                        }
                    } else {
                        when (previewState.file.category) {
                            FileCategory.AUDIO -> AudioPlayerPreview(
                                fileName = previewState.file.displayName,
                                localFile = previewState.localFile,
                                rawMime = previewState.file.displayMime
                            )
                            FileCategory.PDF -> PdfPreview(
                                localFile = previewState.localFile,
                                modifier = Modifier.padding(top = 72.dp, bottom = 84.dp)
                            )
                            FileCategory.TEXT -> TextCodePreview(
                                localFile = previewState.localFile,
                                modifier = Modifier.padding(top = 72.dp, bottom = 84.dp)
                            )
                            else -> GenericBinaryPreview(
                                file = previewState.file,
                                onExport = { onExportFile(previewState.file) }
                            )
                        }
                    }
                }

                PreviewUiState.Hidden -> Unit
            }

            // Google Photos Top Floating Overlay Bar
            AnimatedVisibility(
                visible = showChrome || !isImmersiveMedia,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                val fg = if (isImmersiveMedia) Color.White else MaterialTheme.colorScheme.onSurface
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isImmersiveMedia) {
                                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent))
                            } else {
                                Brush.verticalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.surface,
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                                    )
                                )
                            }
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close", tint = fg)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeFile?.displayName ?: "",
                            style = MaterialTheme.typography.titleMedium,
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        activeFile?.let {
                            val pageCounter = if (swipeItems.size > 1) {
                                "${pagerState.currentPage + 1}/${swipeItems.size} • "
                            } else ""
                            Text(
                                text = "$pageCounter${Formatters.formatDateTime(it.entity.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = fg.copy(alpha = 0.82f),
                                maxLines = 1
                            )
                        }
                    }
                    if (previewState is PreviewUiState.Ready && activeFile != null) {
                        IconButton(onClick = { onToggleFavorite(activeFile) }) {
                            Icon(
                                imageVector = if (activeFile.entity.isStarred) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (activeFile.entity.isStarred) Color(0xFFFF6B81) else fg
                            )
                        }
                        Box {
                            IconButton(onClick = { overflowOpen = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = fg)
                            }
                            DropdownMenu(expanded = overflowOpen, onDismissRequest = { overflowOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Save / Export") },
                                    leadingIcon = { Icon(Icons.Rounded.Download, null) },
                                    onClick = { overflowOpen = false; onExportFile(activeFile) }
                                )
                                if (!activeFile.entity.isVault) {
                                    DropdownMenuItem(
                                        text = { Text(if (activeFile.entity.isArchived) "Unarchive" else "Move to Archive") },
                                        leadingIcon = { Icon(Icons.Rounded.Archive, null) },
                                        onClick = { overflowOpen = false; onToggleArchive(activeFile) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Move to Locked Folder") },
                                        leadingIcon = { Icon(Icons.Rounded.Lock, null) },
                                        onClick = { overflowOpen = false; onMoveToVault(activeFile) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Google Photos Bottom Action Bar
            AnimatedVisibility(
                visible = (showChrome || !isImmersiveMedia) && previewState is PreviewUiState.Ready && activeFile != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                if (previewState is PreviewUiState.Ready && activeFile != null) {
                    val fg = if (isImmersiveMedia) Color.White else MaterialTheme.colorScheme.onSurface
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isImmersiveMedia) {
                                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)))
                                } else {
                                    Brush.verticalGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                            MaterialTheme.colorScheme.surface
                                        )
                                    )
                                }
                            )
                            .navigationBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ViewerBottomAction(
                            icon = Icons.Rounded.Share,
                            label = "Share",
                            tint = fg,
                            onClick = {
                                val fileToShare = activeLocalFile ?: return@ViewerBottomAction
                                runCatching {
                                    val authority = "${context.packageName}.fileprovider"
                                    val uri = FileProvider.getUriForFile(context, authority, fileToShare)
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = activeFile.displayMime.ifBlank { "*/*" }
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share via"))
                                }
                            }
                        )
                        if (activeFile.category == FileCategory.IMAGE && !activeFile.entity.isVault && activeLocalFile != null) {
                            ViewerBottomAction(
                                icon = Icons.Rounded.Tune,
                                label = "Edit",
                                tint = fg,
                                onClick = { showEditorDialog = true }
                            )
                        }
                        ViewerBottomAction(
                            icon = Icons.Rounded.Info,
                            label = "Info",
                            tint = fg,
                            onClick = { showInfoSheet = true }
                        )
                        ViewerBottomAction(
                            icon = Icons.Rounded.Delete,
                            label = "Delete",
                            tint = fg,
                            onClick = {
                                onTrashFile(activeFile)
                                onClose()
                            }
                        )
                    }
                }
            }

            if (previewState is PreviewUiState.Ready && activeFile != null && showInfoSheet) {
                FileMetadataBottomSheet(
                    file = activeFile,
                    chunks = if (activeFile.entity.id == previewState.file.entity.id) previewState.chunks else emptyList(),
                    onUpdateCaption = { onUpdateCaption(activeFile, it) },
                    onDismiss = { showInfoSheet = false }
                )
            }

            if (previewState is PreviewUiState.Ready && activeFile != null && activeLocalFile != null && showEditorDialog) {
                PhotoEditorDialog(
                    imageFile = activeLocalFile!!,
                    onDismiss = { showEditorDialog = false },
                    onSaveCopy = { editedBytes ->
                        onSaveEditedPhoto(activeFile, editedBytes)
                    }
                )
            }
        }
    }
}

@Composable
private fun ViewerBottomAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        IconButton(onClick = onClick) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        }
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

@Composable
private fun ZoomableImagePage(
    file: File,
    isCurrentPage: Boolean,
    contentDescription: String,
    onSingleTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit
) {
    var scale by remember(file.absolutePath) { mutableFloatStateOf(1f) }
    var offset by remember(file.absolutePath) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage && scale != 1f) {
            scale = 1f
            offset = Offset.Zero
        }
    }

    LaunchedEffect(scale, isCurrentPage) {
        if (isCurrentPage) {
            onZoomChanged(scale > 1.05f)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(file.absolutePath) {
                detectTapGestures(
                    onTap = { onSingleTap() },
                    onDoubleTap = {
                        if (scale > 1.2f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    }
                )
            }
            .pointerInput(file.absolutePath) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        val shouldHandleTransform = pressedCount >= 2 || scale > 1.05f
                        if (shouldHandleTransform) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val nextScale = (scale * zoomChange).coerceIn(1f, 5f)
                            if (nextScale != scale || (nextScale > 1.05f && panChange != Offset.Zero)) {
                                scale = nextScale
                                offset = if (nextScale > 1.05f) {
                                    val maxX = (size.width * (nextScale - 1f)) / 2f
                                    val maxY = (size.height * (nextScale - 1f)) / 2f
                                    Offset(
                                        x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                        y = (offset.y + panChange.y).coerceIn(-maxY, maxY)
                                    )
                                } else {
                                    Offset.Zero
                                }
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        }
                        // When scale <= 1.05f and only 1 finger drags, DO NOT consume:
                        // HorizontalPager receives the swipe cleanly!
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = file,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                )
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun VideoPlayerPreview(
    localFile: File,
    fileName: String,
    rawMime: String,
    isCurrentPage: Boolean
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val supportsPip = remember(context) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }
    val resolvedMime = remember(fileName, rawMime) {
        inferPlaybackMimeType(fileName, rawMime, isVideo = true)
    }
    var playbackError by remember(localFile.absolutePath) { mutableStateOf<String?>(null) }

    val exoPlayer = remember(localFile.absolutePath, resolvedMime) {
        ExoPlayer.Builder(context)
            .setAudioAttributes(
                androidx.media3.common.AudioAttributes.Builder()
                    .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE)
                    .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                    .build(),
                true
            )
            .build()
            .apply {
                setMediaItem(
                    MediaItem.Builder()
                        .setUri(Uri.fromFile(localFile))
                        .setMimeType(resolvedMime)
                        .build()
                )
                prepare()
                playWhenReady = isCurrentPage
            }
    }

    LaunchedEffect(isCurrentPage, exoPlayer) {
        if (isCurrentPage) {
            if (playbackError == null && exoPlayer.playbackState != androidx.media3.common.Player.STATE_ENDED) {
                exoPlayer.playWhenReady = true
            }
        } else {
            exoPlayer.playWhenReady = false
            exoPlayer.pause()
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                playbackError = error.localizedMessage ?: "Video format not supported in preview."
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        playbackError?.let { msg ->
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF1D232E).copy(alpha = 0.94f),
                modifier = Modifier.padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Unable to play video",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                playbackError = null
                                exoPlayer.prepare()
                                exoPlayer.playWhenReady = true
                            },
                            shape = CircleShape
                        ) { Text("Retry") }
                        Button(
                            onClick = {
                                runCatching {
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        localFile
                                    )
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(uri, resolvedMime)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Open video"))
                                }
                            },
                            shape = CircleShape
                        ) { Text("Open external") }
                    }
                }
            }
        }

        if (supportsPip && activity != null && playbackError == null) {
            Surface(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        val size = exoPlayer.videoSize
                        val ratio = if (size.width > 0 && size.height > 0) {
                            val raw = size.width.toFloat() / size.height.toFloat()
                            val clamped = raw.coerceIn(0.45f, 2.35f)
                            Rational((clamped * 1000).toInt(), 1000)
                        } else {
                            Rational(16, 9)
                        }
                        runCatching {
                            activity.enterPictureInPictureMode(
                                PictureInPictureParams.Builder()
                                    .setAspectRatio(ratio)
                                    .build()
                            )
                        }
                    }
                },
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.62f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 72.dp, end = 16.dp)
                    .size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PictureInPictureAlt,
                        contentDescription = "Picture in Picture",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioPlayerPreview(
    fileName: String,
    localFile: File,
    rawMime: String
) {
    val context = LocalContext.current
    val resolvedMime = remember(fileName, rawMime) {
        inferPlaybackMimeType(fileName, rawMime, isVideo = false)
    }
    var activePlayer by remember { mutableStateOf<Player?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var durationMs by remember { mutableIntStateOf(1) }
    var positionMs by remember { mutableIntStateOf(0) }
    var usingBackgroundService by remember { mutableStateOf(false) }
    var playbackError by remember(localFile.absolutePath) { mutableStateOf<String?>(null) }

    DisposableEffect(localFile.absolutePath, resolvedMime) {
        var controllerFuture: com.google.common.util.concurrent.ListenableFuture<MediaController>? = null
        var fallbackExo: ExoPlayer? = null
        var listener: Player.Listener? = null
        var disposed = false

        fun buildItem(): MediaItem = MediaItem.Builder()
            .setUri(Uri.fromFile(localFile))
            .setMimeType(resolvedMime)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(fileName)
                    .setArtist("Telefy Cloud")
                    .build()
            )
            .build()

        fun attachPlayer(player: Player, isServiceBacked: Boolean) {
            if (disposed) return
            listener?.let { prev -> activePlayer?.removeListener(prev) }
            usingBackgroundService = isServiceBacked
            activePlayer = player
            playbackError = null
            player.setMediaItem(buildItem())
            player.prepare()
            val pListener = object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    val dur = player.duration
                    if (dur > 0L) durationMs = dur.toInt().coerceAtLeast(1)
                    if (playbackState == Player.STATE_ENDED) isPlaying = false
                }

                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    isPlaying = false
                    if (isServiceBacked && fallbackExo == null && !disposed) {
                        // Retry directly via local ExoPlayer if MediaController fails on file URI
                        val exo = ExoPlayer.Builder(context)
                            .setAudioAttributes(
                                androidx.media3.common.AudioAttributes.Builder()
                                    .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MUSIC)
                                    .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                                    .build(),
                                true
                            )
                            .build()
                        fallbackExo = exo
                        attachPlayer(exo, isServiceBacked = false)
                    } else {
                        playbackError = error.localizedMessage ?: "Audio file could not be played."
                    }
                }
            }
            listener = pListener
            player.addListener(pListener)
        }

        // Start with instant local ExoPlayer so play never hangs; upgrade seamlessly only if needed
        val instantExo = ExoPlayer.Builder(context)
            .setAudioAttributes(
                androidx.media3.common.AudioAttributes.Builder()
                    .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                    .build(),
                true
            )
            .build()
        fallbackExo = instantExo
        attachPlayer(instantExo, isServiceBacked = false)

        val token = SessionToken(context, ComponentName(context, TelefyPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                if (disposed) return@addListener
                val connected = runCatching { future.get() }.getOrNull()
                if (connected != null && !instantExo.isPlaying && positionMs == 0) {
                    listener?.let { instantExo.removeListener(it) }
                    instantExo.release()
                    fallbackExo = null
                    attachPlayer(connected, isServiceBacked = true)
                }
            },
            ContextCompat.getMainExecutor(context)
        )

        onDispose {
            disposed = true
            listener?.let { l -> activePlayer?.removeListener(l) }
            fallbackExo?.release()
            controllerFuture?.let { MediaController.releaseFuture(it) }
            activePlayer = null
        }
    }

    LaunchedEffect(isPlaying, activePlayer) {
        while (activePlayer != null) {
            val p = activePlayer
            if (p != null) {
                positionMs = p.currentPosition.toInt().coerceAtLeast(0)
                if (p.duration > 0L) durationMs = p.duration.toInt().coerceAtLeast(1)
            }
            delay(if (isPlaying) 200L else 600L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AudioFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(64.dp)
                )
                Text(fileName, style = MaterialTheme.typography.titleLarge, maxLines = 2)
                if (playbackError != null) {
                    Text(
                        text = playbackError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (usingBackgroundService) {
                    Text(
                        text = "Background playback ready",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Slider(
                    value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                    onValueChange = {
                        positionMs = it.toInt()
                        activePlayer?.seekTo(positionMs.toLong())
                    },
                    valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatMillis(positionMs), style = MaterialTheme.typography.labelSmall)
                    Text(formatMillis(durationMs), style = MaterialTheme.typography.labelSmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            val p = activePlayer ?: return@Button
                            playbackError = null
                            if (p.isPlaying) {
                                p.pause()
                            } else {
                                if (p.playbackState == Player.STATE_ENDED) p.seekTo(0L)
                                if (p.playbackState == Player.STATE_IDLE) p.prepare()
                                p.play()
                            }
                        },
                        enabled = activePlayer != null,
                        shape = CircleShape
                    ) {
                        Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isPlaying) "Pause" else "Play")
                    }
                    if (playbackError != null) {
                        Button(
                            onClick = {
                                runCatching {
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        localFile
                                    )
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(uri, resolvedMime)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Open audio"))
                                }
                            },
                            shape = CircleShape
                        ) {
                            Text("External")
                        }
                    }
                }
            }
        }
    }
}

private fun formatMillis(ms: Int): String {
    val totalSec = ms / 1000
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}

@Composable
private fun PdfPreview(localFile: File, modifier: Modifier = Modifier) {
    var pages by remember(localFile.absolutePath) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var loading by remember(localFile.absolutePath) { mutableStateOf(true) }

    LaunchedEffect(localFile.absolutePath) {
        loading = true
        pages = withContext(Dispatchers.IO) {
            val list = mutableListOf<Bitmap>()
            runCatching {
                ParcelFileDescriptor.open(localFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val count = minOf(renderer.pageCount, 30)
                        for (i in 0 until count) {
                            renderer.openPage(i).use { page ->
                                val bmp = Bitmap.createBitmap(
                                    (page.width * 1.5f).toInt().coerceAtLeast(300),
                                    (page.height * 1.5f).toInt().coerceAtLeast(400),
                                    Bitmap.Config.ARGB_8888
                                )
                                bmp.eraseColor(android.graphics.Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                list += bmp
                            }
                        }
                    }
                }
            }
            list
        }
        loading = false
    }

    if (loading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else if (pages.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Unable to render PDF pages.")
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(pages) { index, bmp ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Page ${index + 1}", style = MaterialTheme.typography.labelSmall)
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "PDF Page ${index + 1}",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                    )
                }
            }
        }
    }
}

@Composable
private fun TextCodePreview(localFile: File, modifier: Modifier = Modifier) {
    val clipboard = LocalClipboardManager.current
    var text by remember(localFile.absolutePath) { mutableStateOf("") }

    LaunchedEffect(localFile.absolutePath) {
        text = withContext(Dispatchers.IO) {
            runCatching {
                localFile.bufferedReader().use { reader ->
                    val buf = CharArray(128_000)
                    val read = reader.read(buf)
                    if (read > 0) String(buf, 0, read) else ""
                }
            }.getOrDefault("Unable to read text file.")
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.End
        ) {
            OutlinedButton(onClick = { clipboard.setText(AnnotatedString(text)) }, shape = CircleShape) {
                Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy")
            }
        }
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Text(
                text = text,
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            )
        }
    }
}

@Composable
private fun GenericBinaryPreview(file: DisplayFile, onExport: () -> Unit) {
    val (icon, tint) = categoryVisual(file.category)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(60.dp))
                Text(file.displayName, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "${file.displayMime} • ${Formatters.formatBytes(file.entity.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Stored across ${file.entity.chunkCount} chunk(s). Export to merge into a single file.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(onClick = onExport, shape = CircleShape) {
                    Icon(Icons.Rounded.Download, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Merge & Export")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FileMetadataBottomSheet(
    file: DisplayFile,
    chunks: List<ChunkEntity>,
    onUpdateCaption: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var captionText by remember(file.entity.id, file.entity.caption) {
        mutableStateOf(file.entity.caption)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Details", style = MaterialTheme.typography.headlineSmall)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            OutlinedTextField(
                value = captionText,
                onValueChange = { captionText = it },
                label = { Text("Add a description") },
                placeholder = { Text("Write a note about this memory...") },
                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                trailingIcon = {
                    if (captionText != file.entity.caption) {
                        Button(
                            onClick = { onUpdateCaption(captionText) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text("Save")
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(file.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${Formatters.formatBytes(file.entity.sizeBytes)} • ${file.displayMime}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Backed up: ${Formatters.formatDateTime(file.entity.createdAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Storage: ${file.entity.storageMode} • SHA-256 ${file.entity.sha256.take(18)}...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (file.entity.telegramFileId != null) {
                        Text(
                            "Telegram file_id: ${file.entity.telegramFileId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (chunks.isNotEmpty()) {
                Text("Chunks (${chunks.size})", style = MaterialTheme.typography.titleMedium)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(chunks) { _, chunk ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "Part #${chunk.chunkIndex + 1} • ${Formatters.formatBytes(chunk.sizeBytes)}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = chunk.telegramFileId?.let { "Telegram: ${it.take(22)}..." } ?: "Local Cache",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

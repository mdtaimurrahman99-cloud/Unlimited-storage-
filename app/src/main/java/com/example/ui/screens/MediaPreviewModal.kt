package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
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
    onNavigateSibling: (DisplayFile) -> Unit,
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
    var showChrome by remember { mutableStateOf(true) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var overflowOpen by remember { mutableStateOf(false) }

    val currentFile = when (previewState) {
        is PreviewUiState.Loading -> previewState.file
        is PreviewUiState.Ready -> previewState.file
        is PreviewUiState.Error -> previewState.file
        PreviewUiState.Hidden -> null
    }
    val isImmersiveMedia = currentFile?.category == FileCategory.IMAGE || currentFile?.category == FileCategory.VIDEO

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isImmersiveMedia) Color.Black else MaterialTheme.colorScheme.background)
        ) {
            // Content Canvas
            when (previewState) {
                is PreviewUiState.Loading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = if (isImmersiveMedia) Color.White else MaterialTheme.colorScheme.primary)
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
                    when (previewState.file.category) {
                        FileCategory.IMAGE -> ZoomableImagePreview(
                            file = previewState.localFile,
                            contentDescription = previewState.file.displayName,
                            siblings = previewState.gallerySiblings,
                            currentId = previewState.file.entity.id,
                            showChrome = showChrome,
                            onSingleTap = { showChrome = !showChrome },
                            onNavigateSibling = onNavigateSibling
                        )
                        FileCategory.VIDEO -> VideoPlayerPreview(localFile = previewState.localFile)
                        FileCategory.AUDIO -> AudioPlayerPreview(
                            fileName = previewState.file.displayName,
                            localFile = previewState.localFile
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
                            text = currentFile?.displayName ?: "",
                            style = MaterialTheme.typography.titleMedium,
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        currentFile?.let {
                            Text(
                                text = Formatters.formatDateTime(it.entity.createdAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = fg.copy(alpha = 0.8f),
                                maxLines = 1
                            )
                        }
                    }
                    if (previewState is PreviewUiState.Ready) {
                        IconButton(onClick = { onToggleFavorite(previewState.file) }) {
                            Icon(
                                imageVector = if (previewState.file.entity.isStarred) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (previewState.file.entity.isStarred) Color(0xFFFF6B81) else fg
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
                                    onClick = { overflowOpen = false; onExportFile(previewState.file) }
                                )
                                if (!previewState.file.entity.isVault) {
                                    DropdownMenuItem(
                                        text = { Text(if (previewState.file.entity.isArchived) "Unarchive" else "Move to Archive") },
                                        leadingIcon = { Icon(Icons.Rounded.Archive, null) },
                                        onClick = { overflowOpen = false; onToggleArchive(previewState.file) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Move to Locked Folder") },
                                        leadingIcon = { Icon(Icons.Rounded.Lock, null) },
                                        onClick = { overflowOpen = false; onMoveToVault(previewState.file) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Google Photos Bottom Action Bar
            AnimatedVisibility(
                visible = (showChrome || !isImmersiveMedia) && previewState is PreviewUiState.Ready,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                if (previewState is PreviewUiState.Ready) {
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
                                runCatching {
                                    val authority = "${context.packageName}.fileprovider"
                                    val uri = FileProvider.getUriForFile(context, authority, previewState.localFile)
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = previewState.file.displayMime.ifBlank { "*/*" }
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share via"))
                                }
                            }
                        )
                        if (previewState.file.category == FileCategory.IMAGE && !previewState.file.entity.isVault) {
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
                                onTrashFile(previewState.file)
                                onClose()
                            }
                        )
                    }
                }
            }

            if (previewState is PreviewUiState.Ready && showInfoSheet) {
                FileMetadataBottomSheet(
                    file = previewState.file,
                    chunks = previewState.chunks,
                    onUpdateCaption = { onUpdateCaption(previewState.file, it) },
                    onDismiss = { showInfoSheet = false }
                )
            }

            if (previewState is PreviewUiState.Ready && showEditorDialog) {
                PhotoEditorDialog(
                    imageFile = previewState.localFile,
                    onDismiss = { showEditorDialog = false },
                    onSaveCopy = { editedBytes ->
                        onSaveEditedPhoto(previewState.file, editedBytes)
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
private fun ZoomableImagePreview(
    file: File,
    contentDescription: String,
    siblings: List<DisplayFile>,
    currentId: String,
    showChrome: Boolean,
    onSingleTap: () -> Unit,
    onNavigateSibling: (DisplayFile) -> Unit
) {
    var scale by remember(file.absolutePath) { mutableFloatStateOf(1f) }
    var offset by remember(file.absolutePath) { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(file.absolutePath) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val nextScale = (scale * zoom).coerceIn(1f, 5f)
                    scale = nextScale
                    offset = if (nextScale > 1f) offset + pan else Offset.Zero
                }
            }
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

        if (showChrome && siblings.size > 1) {
            val idx = siblings.indexOfFirst { it.entity.id == currentId }
            if (idx > 0) {
                Surface(
                    onClick = { onNavigateSibling(siblings[idx - 1]) },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.5f),
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(12.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.NavigateBefore,
                        contentDescription = "Previous",
                        tint = Color.White,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            if (idx in 0 until siblings.lastIndex) {
                Surface(
                    onClick = { onNavigateSibling(siblings[idx + 1]) },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.5f),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(12.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.NavigateNext,
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoPlayerPreview(localFile: File) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    val controller = MediaController(ctx)
                    controller.setAnchorView(this)
                    setMediaController(controller)
                    setVideoURI(Uri.fromFile(localFile))
                    setOnPreparedListener { mp ->
                        mp.isLooping = false
                        start()
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun AudioPlayerPreview(fileName: String, localFile: File) {
    var isPlaying by remember { mutableStateOf(false) }
    var durationMs by remember { mutableIntStateOf(1) }
    var positionMs by remember { mutableIntStateOf(0) }

    val player = remember(localFile.absolutePath) {
        MediaPlayer().apply {
            setDataSource(localFile.absolutePath)
            prepare()
            durationMs = duration.coerceAtLeast(1)
            setOnCompletionListener { isPlaying = false }
        }
    }

    DisposableEffect(player) {
        onDispose {
            runCatching { player.stop() }
            runCatching { player.release() }
        }
    }

    LaunchedEffect(isPlaying, player) {
        while (isPlaying) {
            positionMs = runCatching { player.currentPosition }.getOrDefault(0)
            delay(250L)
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
                Slider(
                    value = positionMs.toFloat(),
                    onValueChange = {
                        positionMs = it.toInt()
                        player.seekTo(positionMs)
                    },
                    valueRange = 0f..durationMs.toFloat()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatMillis(positionMs), style = MaterialTheme.typography.labelSmall)
                    Text(formatMillis(durationMs), style = MaterialTheme.typography.labelSmall)
                }
                Button(
                    onClick = {
                        if (isPlaying) {
                            player.pause()
                            isPlaying = false
                        } else {
                            player.start()
                            isPlaying = true
                        }
                    },
                    shape = CircleShape
                ) {
                    Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isPlaying) "Pause" else "Play")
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

            // Google Photos Caption / Description Box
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
            Spacer(Modifier.height(16.dp))
        }
    }
}

package com.example.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Rational
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.TelefyInk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.random.Random

data class PlayableMediaRequest(
    val uri: Uri,
    val title: String,
    val subtitle: String = "",
    val mimeType: String,
    val isVideo: Boolean,
    val playlist: List<PlayableMediaRequest> = emptyList(),
    val initialIndex: Int = 0
)

enum class AudioRepeatMode {
    OFF, ALL, ONE;

    fun next(): AudioRepeatMode = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }
}

internal val PLAYER_SPEED_OPTIONS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

internal fun computeNextTrackIndex(
    currentIndex: Int,
    playlistSize: Int,
    shuffleEnabled: Boolean,
    repeatMode: AudioRepeatMode,
    isAutoAdvance: Boolean,
    random: Random = Random.Default
): Int? {
    if (playlistSize <= 0) return null
    if (playlistSize == 1) {
        return if (repeatMode != AudioRepeatMode.OFF || !isAutoAdvance) 0 else null
    }
    if (isAutoAdvance && repeatMode == AudioRepeatMode.ONE) return currentIndex.coerceIn(0, playlistSize - 1)
    if (shuffleEnabled) {
        var candidate = random.nextInt(playlistSize)
        if (candidate == currentIndex) candidate = (candidate + 1) % playlistSize
        return candidate
    }
    return when {
        currentIndex < playlistSize - 1 -> currentIndex + 1
        repeatMode == AudioRepeatMode.ALL || !isAutoAdvance -> 0
        else -> null
    }
}

internal fun computePrevTrackIndex(
    currentIndex: Int,
    playlistSize: Int,
    currentPositionMs: Long
): Pair<Int, Boolean> {
    if (playlistSize <= 0) return 0 to true
    if (currentPositionMs > 3_000L || playlistSize == 1) return currentIndex.coerceIn(0, playlistSize - 1) to true
    val prev = if (currentIndex > 0) currentIndex - 1 else playlistSize - 1
    return prev to false
}

internal fun formatPlayerMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val min = (totalSec % 3600L) / 60L
    val sec = totalSec % 60L
    return if (hrs > 0L) "%d:%02d:%02d".format(Locale.US, hrs, min, sec)
    else "%d:%02d".format(Locale.US, min, sec)
}

internal fun formatSpeedLabel(speed: Float): String {
    return if (speed == speed.toInt().toFloat()) "${speed.toInt()}x" else "${speed}x"
}

fun inferPlaybackMimeType(fileName: String, rawMime: String, isVideo: Boolean): String {
    val clean = rawMime.trim().lowercase(Locale.US)
    if (clean.isNotEmpty() && clean != "application/octet-stream" && clean != "*/*") {
        if ((isVideo && clean.startsWith("video/")) || (!isVideo && clean.startsWith("audio/"))) {
            return clean
        }
    }
    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
    return when (ext) {
        "mp4", "m4v" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "webm" -> if (isVideo) "video/webm" else "audio/webm"
        "mov" -> "video/quicktime"
        "3gp" -> "video/3gpp"
        "avi" -> "video/x-msvideo"
        "ts" -> "video/mp2t"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "aac" -> "audio/aac"
        "wav" -> "audio/wav"
        "ogg", "oga" -> "audio/ogg"
        "opus" -> "audio/opus"
        "flac" -> "audio/flac"
        "amr" -> "audio/amr"
        else -> if (isVideo) "video/mp4" else "audio/mpeg"
    }
}

@OptIn(UnstableApi::class)
internal fun buildTunedExoPlayer(context: Context, isVideo: Boolean): ExoPlayer {
    val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            /* minBufferMs = */ 10_000,
            /* maxBufferMs = */ 45_000,
            /* bufferForPlaybackMs = */ 1_200,
            /* bufferForPlaybackAfterRebufferMs = */ 2_500
        )
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()
    return ExoPlayer.Builder(context)
        .setLoadControl(loadControl)
        .setHandleAudioBecomingNoisy(true)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setContentType(if (isVideo) C.AUDIO_CONTENT_TYPE_MOVIE else C.AUDIO_CONTENT_TYPE_MUSIC)
                .setUsage(C.USAGE_MEDIA)
                .build(),
            true
        )
        .build()
        .apply {
            setSeekParameters(SeekParameters.CLOSEST_SYNC)
        }
}

private tailrec fun Context.findPlayerActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findPlayerActivity()
    else -> null
}

private fun resolveShareableUri(context: Context, uri: Uri): Uri {
    if (uri.scheme.equals("file", ignoreCase = true)) {
        val path = uri.path ?: return uri
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
        }.getOrElse { uri }
    }
    return uri
}

private fun openWithExternalPlayer(context: Context, item: PlayableMediaRequest) {
    val safeUri = resolveShareableUri(context, item.uri)
    val mime = inferPlaybackMimeType(item.title, item.mimeType, item.isVideo)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(safeUri, mime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        if (it is ActivityNotFoundException || it is SecurityException) {
            runCatching {
                val fallback = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(safeUri, if (item.isVideo) "video/*" else "audio/*")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(fallback, "Open with"))
            }
        }
    }
}

private suspend fun loadEmbeddedArtwork(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
    val retriever = MediaMetadataRetriever()
    try {
        when (uri.scheme?.lowercase(Locale.US)) {
            "file" -> uri.path?.let { retriever.setDataSource(it) } ?: return@withContext null
            else -> retriever.setDataSource(context, uri)
        }
        val bytes = retriever.embeddedPicture ?: return@withContext null
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@OptIn(UnstableApi::class)
@Composable
fun DeviceMediaPlayerDialog(
    request: PlayableMediaRequest,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findPlayerActivity() }
    val supportsPip = remember(context) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    val effectivePlaylist = remember(request) {
        if (request.playlist.isNotEmpty()) request.playlist else listOf(request)
    }
    var currentIndex by remember(request) {
        mutableIntStateOf(request.initialIndex.coerceIn(0, (effectivePlaylist.size - 1).coerceAtLeast(0)))
    }
    val currentItem = effectivePlaylist.getOrElse(currentIndex) { request }

    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var speedMenuOpen by remember { mutableStateOf(false) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableStateOf(AudioRepeatMode.OFF) }
    var showQueueSheet by remember { mutableStateOf(false) }

    // Video-specific UX state
    var showVideoControls by remember { mutableStateOf(true) }
    var controlsLocked by remember { mutableStateOf(false) }
    var isZoomedResize by remember { mutableStateOf(false) }
    var doubleTapHint by remember { mutableStateOf<String?>(null) }
    var interactionNonce by remember { mutableIntStateOf(0) }
    var isScrubbing by remember { mutableStateOf(false) }

    // Cached album artwork for audio tracks
    var albumArt by remember(currentItem.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(currentItem.uri, currentItem.isVideo) {
        if (!currentItem.isVideo) {
            albumArt = loadEmbeddedArtwork(context, currentItem.uri)
        }
    }

    val exoPlayer = remember { buildTunedExoPlayer(context, isVideo = request.isVideo) }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (exoPlayer.duration > 0L) durationMs = exoPlayer.duration
                if (playbackState == Player.STATE_ENDED) {
                    val nextIdx = computeNextTrackIndex(
                        currentIndex = currentIndex,
                        playlistSize = effectivePlaylist.size,
                        shuffleEnabled = shuffleEnabled,
                        repeatMode = repeatMode,
                        isAutoAdvance = true
                    )
                    when {
                        nextIdx == null -> isPlaying = false
                        nextIdx == currentIndex -> {
                            exoPlayer.seekTo(0L)
                            exoPlayer.playWhenReady = true
                        }
                        else -> currentIndex = nextIdx
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                isPlaying = false
                errorMessage = error.localizedMessage ?: "Unsupported format or file could not be played."
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(playbackSpeed, exoPlayer) {
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
    }

    LaunchedEffect(currentItem.uri, currentItem.title) {
        errorMessage = null
        isBuffering = true
        positionMs = 0L
        durationMs = 0L
        val resolvedMime = inferPlaybackMimeType(currentItem.title, currentItem.mimeType, currentItem.isVideo)
        val mediaItem = MediaItem.Builder()
            .setUri(currentItem.uri)
            .setMimeType(resolvedMime)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(currentItem.title)
                    .setArtist(currentItem.subtitle.ifBlank { "Telefy" })
                    .build()
            )
            .build()
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    // Smooth progress polling without thrashing when paused or scrubbing
    LaunchedEffect(isPlaying, isScrubbing, exoPlayer, errorMessage) {
        while (errorMessage == null) {
            if (!isScrubbing) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                if (exoPlayer.duration > 0L) durationMs = exoPlayer.duration
            }
            delay(if (isPlaying) 250L else 600L)
        }
    }

    // Auto-hide video overlay while playing
    LaunchedEffect(currentItem.isVideo, showVideoControls, isPlaying, interactionNonce, speedMenuOpen, controlsLocked) {
        if (currentItem.isVideo && showVideoControls && isPlaying && !speedMenuOpen && !isScrubbing && !controlsLocked) {
            delay(4_000L)
            showVideoControls = false
        }
    }

    // Brief double-tap seek indicator
    LaunchedEffect(doubleTapHint) {
        if (doubleTapHint != null) {
            delay(750L)
            doubleTapHint = null
        }
    }

    val togglePlayPause: () -> Unit = {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_ENDED) exoPlayer.seekTo(0L)
            if (exoPlayer.playbackState == Player.STATE_IDLE) exoPlayer.prepare()
            exoPlayer.play()
        }
        interactionNonce++
    }

    val goPrev: () -> Unit = {
        val (targetIdx, restartOnly) = computePrevTrackIndex(currentIndex, effectivePlaylist.size, exoPlayer.currentPosition)
        if (restartOnly) exoPlayer.seekTo(0L) else currentIndex = targetIdx
        interactionNonce++
    }

    val goNext: () -> Unit = {
        computeNextTrackIndex(
            currentIndex = currentIndex,
            playlistSize = effectivePlaylist.size,
            shuffleEnabled = shuffleEnabled,
            repeatMode = repeatMode,
            isAutoAdvance = false
        )?.let { targetIdx ->
            if (targetIdx == currentIndex) exoPlayer.seekTo(0L) else currentIndex = targetIdx
        }
        interactionNonce++
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (currentItem.isVideo) {
                        Brush.verticalGradient(listOf(Color.Black, Color.Black))
                    } else {
                        Brush.verticalGradient(
                            listOf(Color(0xFF0A1220), Color(0xFF152236), Color(0xFF0B111B))
                        )
                    }
                )
        ) {
            if (currentItem.isVideo) {
                // Full-bleed video surface with custom Liquid Glass controls
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = false
                            keepScreenOn = true
                            resizeMode = if (isZoomedResize) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                    },
                    update = { view ->
                        if (view.player !== exoPlayer) view.player = exoPlayer
                        view.resizeMode = if (isZoomedResize) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Gesture overlay: single tap toggle controls, double-tap left/right seek ±10s
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(controlsLocked, durationMs) {
                            detectTapGestures(
                                onTap = {
                                    showVideoControls = !showVideoControls
                                    interactionNonce++
                                },
                                onDoubleTap = { offset ->
                                    if (controlsLocked) return@detectTapGestures
                                    val third = size.width / 3f
                                    when {
                                        offset.x < third -> {
                                            val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                            exoPlayer.seekTo(target)
                                            positionMs = target
                                            doubleTapHint = "-10s"
                                        }
                                        offset.x > third * 2f -> {
                                            val maxPos = if (durationMs > 0L) durationMs else Long.MAX_VALUE
                                            val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(maxPos)
                                            exoPlayer.seekTo(target)
                                            positionMs = target
                                            doubleTapHint = "+10s"
                                        }
                                        else -> togglePlayPause()
                                    }
                                    interactionNonce++
                                }
                            )
                        }
                )

                // Double-tap seek pill feedback
                AnimatedVisibility(
                    visible = doubleTapHint != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                    ) {
                        Text(
                            text = doubleTapHint.orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp)
                        )
                    }
                }

                // Buffering spinner
                if (isBuffering && errorMessage == null && !showVideoControls) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 3.dp,
                        modifier = Modifier.align(Alignment.Center).size(42.dp)
                    )
                }

                // Floating Liquid Glass bottom controls
                AnimatedVisibility(
                    visible = showVideoControls && !controlsLocked && errorMessage == null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 18.dp)
                ) {
                    GlassPlayerPanel {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val safeDuration = durationMs.coerceAtLeast(1L)
                            Slider(
                                value = positionMs.toFloat().coerceIn(0f, safeDuration.toFloat()),
                                onValueChange = {
                                    isScrubbing = true
                                    positionMs = it.toLong()
                                },
                                onValueChangeFinished = {
                                    exoPlayer.seekTo(positionMs)
                                    isScrubbing = false
                                    interactionNonce++
                                },
                                valueRange = 0f..safeDuration.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = Color(0xFF60A5FA),
                                    inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatPlayerMs(positionMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    // Speed picker
                                    Box {
                                        GlassControlChip(
                                            label = formatSpeedLabel(playbackSpeed),
                                            onClick = { speedMenuOpen = true },
                                            testTag = "video_speed_button"
                                        )
                                        DropdownMenu(
                                            expanded = speedMenuOpen,
                                            onDismissRequest = { speedMenuOpen = false }
                                        ) {
                                            PLAYER_SPEED_OPTIONS.forEach { spd ->
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = formatSpeedLabel(spd),
                                                            fontWeight = if (spd == playbackSpeed) FontWeight.Bold else FontWeight.Normal
                                                        )
                                                    },
                                                    onClick = {
                                                        playbackSpeed = spd
                                                        speedMenuOpen = false
                                                        interactionNonce++
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    GlassControlChip(
                                        label = if (isZoomedResize) "Zoom" else "Fit",
                                        onClick = {
                                            isZoomedResize = !isZoomedResize
                                            interactionNonce++
                                        },
                                        testTag = "video_resize_button"
                                    )
                                }
                                Text(
                                    text = formatPlayerMs(durationMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { controlsLocked = true },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Rounded.LockOpen, contentDescription = "Lock controls", tint = Color.White)
                                }
                                if (effectivePlaylist.size > 1) {
                                    IconButton(onClick = goPrev, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous video", tint = Color.White, modifier = Modifier.size(28.dp))
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                        exoPlayer.seekTo(target)
                                        positionMs = target
                                        doubleTapHint = "-10s"
                                        interactionNonce++
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Replay10, contentDescription = "Back 10 seconds", tint = Color.White, modifier = Modifier.size(26.dp))
                                }
                                Surface(
                                    onClick = togglePlayPause,
                                    shape = CircleShape,
                                    color = Color.White,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .testTag("video_play_pause_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (isBuffering && errorMessage == null) {
                                            CircularProgressIndicator(
                                                color = TelefyInk,
                                                strokeWidth = 2.5.dp,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = if (isPlaying) "Pause" else "Play",
                                                tint = TelefyInk,
                                                modifier = Modifier.size(30.dp)
                                            )
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        val maxPos = if (durationMs > 0L) durationMs else Long.MAX_VALUE
                                        val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(maxPos)
                                        exoPlayer.seekTo(target)
                                        positionMs = target
                                        doubleTapHint = "+10s"
                                        interactionNonce++
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10 seconds", tint = Color.White, modifier = Modifier.size(26.dp))
                                }
                                if (effectivePlaylist.size > 1) {
                                    IconButton(onClick = goNext, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next video", tint = Color.White, modifier = Modifier.size(28.dp))
                                    }
                                } else {
                                    IconButton(
                                        onClick = { isZoomedResize = !isZoomedResize; interactionNonce++ },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.AspectRatio, contentDescription = "Toggle aspect ratio", tint = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }

                // Floating unlock pill when screen controls are locked
                if (controlsLocked && showVideoControls) {
                    Surface(
                        onClick = { controlsLocked = false; interactionNonce++ },
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 32.dp)
                            .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                            .minimumInteractiveComponentSize()
                            .testTag("video_unlock_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = "Unlock controls", tint = Color.White, modifier = Modifier.size(18.dp))
                            Text("Tap to unlock", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            } else {
                // Upgraded Liquid Glass Audio / Music Player
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 22.dp)
                        .navigationBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    // Ambient glowing album art frame
                    Box(
                        modifier = Modifier
                            .size(224.dp)
                            .clip(RoundedCornerShape(38.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF38BDF8).copy(alpha = 0.34f),
                                        Color(0xFF818CF8).copy(alpha = 0.28f),
                                        Color(0xFF2DD4BF).copy(alpha = 0.18f)
                                    )
                                )
                            )
                            .border(
                                width = 1.25.dp,
                                brush = Brush.linearGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.52f),
                                        Color(0xFF7DD3FC).copy(alpha = 0.22f),
                                        Color.White.copy(alpha = 0.12f)
                                    )
                                ),
                                shape = RoundedCornerShape(38.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        val art = albumArt
                        if (art != null) {
                            Image(
                                bitmap = art.asImageBitmap(),
                                contentDescription = currentItem.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = currentItem.title,
                                tint = Color.White,
                                modifier = Modifier.size(92.dp)
                            )
                        }

                        // Subtle animated equalizer overlay pill at bottom of album art
                        if (isPlaying) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 14.dp)
                            ) {
                                EqualizerBars(
                                    isPlaying = true,
                                    color = Color(0xFF7DD3FC),
                                    modifier = Modifier
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                        .width(56.dp)
                                        .height(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(26.dp))

                    LiquidGlassCard(
                        shape = RoundedCornerShape(32.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = currentItem.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = currentItem.subtitle.ifBlank {
                                    if (isPlaying) "Now Playing" else "Telefy Music"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.74f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            val safeDuration = durationMs.coerceAtLeast(1L)
                            Slider(
                                value = positionMs.toFloat().coerceIn(0f, safeDuration.toFloat()),
                                onValueChange = {
                                    isScrubbing = true
                                    positionMs = it.toLong()
                                },
                                onValueChangeFinished = {
                                    exoPlayer.seekTo(positionMs)
                                    isScrubbing = false
                                },
                                valueRange = 0f..safeDuration.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = Color(0xFF60A5FA),
                                    inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = formatPlayerMs(positionMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.82f)
                                )
                                Text(
                                    text = formatPlayerMs(durationMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.82f)
                                )
                            }

                            // Primary transport row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = goPrev,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.SkipPrevious,
                                        contentDescription = "Previous track",
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                        exoPlayer.seekTo(target)
                                        positionMs = target
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Replay10,
                                        contentDescription = "Back 10 seconds",
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Surface(
                                    onClick = togglePlayPause,
                                    shape = CircleShape,
                                    color = Color.White,
                                    modifier = Modifier
                                        .size(66.dp)
                                        .testTag("audio_play_pause_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (isBuffering && errorMessage == null) {
                                            CircularProgressIndicator(
                                                color = TelefyInk,
                                                strokeWidth = 2.5.dp,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = if (isPlaying) "Pause" else "Play",
                                                tint = TelefyInk,
                                                modifier = Modifier.size(34.dp)
                                            )
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        val maxPos = if (durationMs > 0L) durationMs else Long.MAX_VALUE
                                        val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(maxPos)
                                        exoPlayer.seekTo(target)
                                        positionMs = target
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Forward10,
                                        contentDescription = "Forward 10 seconds",
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                IconButton(
                                    onClick = goNext,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.SkipNext,
                                        contentDescription = "Next track",
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }

                            // Secondary audio controls: Shuffle, Speed, Repeat, Queue
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { shuffleEnabled = !shuffleEnabled },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("audio_shuffle_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.Shuffle,
                                        contentDescription = "Toggle shuffle",
                                        tint = if (shuffleEnabled) Color(0xFF60A5FA) else Color.White.copy(alpha = 0.62f),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Box {
                                    GlassControlChip(
                                        label = formatSpeedLabel(playbackSpeed),
                                        onClick = { speedMenuOpen = true },
                                        testTag = "audio_speed_button"
                                    )
                                    DropdownMenu(
                                        expanded = speedMenuOpen,
                                        onDismissRequest = { speedMenuOpen = false }
                                    ) {
                                        PLAYER_SPEED_OPTIONS.forEach { spd ->
                                            DropdownMenuItem(
                                                leadingIcon = { Icon(Icons.Rounded.Speed, null, modifier = Modifier.size(18.dp)) },
                                                text = {
                                                    Text(
                                                        text = formatSpeedLabel(spd),
                                                        fontWeight = if (spd == playbackSpeed) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                },
                                                onClick = {
                                                    playbackSpeed = spd
                                                    speedMenuOpen = false
                                                }
                                            )
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { repeatMode = repeatMode.next() },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("audio_repeat_button")
                                ) {
                                    Icon(
                                        imageVector = if (repeatMode == AudioRepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                        contentDescription = "Repeat mode: ${repeatMode.name}",
                                        tint = if (repeatMode != AudioRepeatMode.OFF) Color(0xFF60A5FA) else Color.White.copy(alpha = 0.62f),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { showQueueSheet = true },
                                    enabled = effectivePlaylist.size > 1,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("audio_queue_button")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.QueueMusic,
                                        contentDescription = "Open playlist queue",
                                        tint = if (effectivePlaylist.size > 1) Color.White else Color.White.copy(alpha = 0.35f),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Playback error overlay with Retry + External player fallback
            errorMessage?.let { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = Color(0xFF1D232E),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Could not play here",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f),
                                textAlign = TextAlign.Center
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        errorMessage = null
                                        exoPlayer.prepare()
                                        exoPlayer.playWhenReady = true
                                    },
                                    shape = CircleShape
                                ) {
                                    Text("Retry", color = Color.White)
                                }
                                Button(
                                    onClick = { openWithExternalPlayer(context, currentItem) },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = TelefyInk
                                    )
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("External")
                                }
                            }
                        }
                    }
                }
            }

            // Top Floating Controls
            AnimatedVisibility(
                visible = !currentItem.isVideo || showVideoControls,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.68f), Color.Transparent))
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Close player",
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentItem.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (effectivePlaylist.size > 1) {
                            Text(
                                text = "${currentIndex + 1} / ${effectivePlaylist.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }
                    }
                    if (currentItem.isVideo && supportsPip && activity != null) {
                        IconButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    val size = exoPlayer.videoSize
                                    val ratio = if (size.width > 0 && size.height > 0) {
                                        val raw = (size.width.toFloat() / size.height.toFloat()).coerceIn(0.45f, 2.35f)
                                        Rational((raw * 1000).toInt(), 1000)
                                    } else {
                                        Rational(16, 9)
                                    }
                                    runCatching {
                                        activity.enterPictureInPictureMode(
                                            PictureInPictureParams.Builder().setAspectRatio(ratio).build()
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = "Picture in picture",
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(
                        onClick = { openWithExternalPlayer(context, currentItem) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Open in external player",
                            tint = Color.White
                        )
                    }
                }
            }

            // Audio Playlist Queue Sheet
            if (showQueueSheet) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ModalBottomSheet(
                    onDismissRequest = { showQueueSheet = false },
                    sheetState = sheetState,
                    containerColor = Color(0xFF121B29),
                    contentColor = Color.White
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(bottom = 16.dp)
                    ) {
                        Text(
                            text = "Up Next (${effectivePlaylist.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemsIndexed(
                                items = effectivePlaylist,
                                key = { idx, item -> "${idx}_${item.uri}" }
                            ) { idx, track ->
                                val active = idx == currentIndex
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (active) Color(0xFF38BDF8).copy(alpha = 0.22f)
                                            else Color.White.copy(alpha = 0.05f)
                                        )
                                        .clickable {
                                            currentIndex = idx
                                            showQueueSheet = false
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = if (active) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = if (active) Color(0xFF7DD3FC) else Color.White.copy(alpha = 0.7f),
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (track.subtitle.isNotBlank()) {
                                            Text(
                                                text = track.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.65f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.55f)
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

@Composable
private fun GlassPlayerPanel(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1F2A3A).copy(alpha = 0.74f), Color(0xFF0E1520).copy(alpha = 0.80f))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.36f),
                        Color.White.copy(alpha = 0.14f),
                        Color(0xFF60A5FA).copy(alpha = 0.24f)
                    )
                ),
                shape = shape
            )
    ) {
        content()
    }
}

@Composable
private fun GlassControlChip(
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.16f),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun EqualizerBars(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "eq")
    val bar0 by transition.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(460, easing = FastOutSlowInEasing), AnimRepeatMode.Reverse),
        label = "eq0"
    )
    val bar1 by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 0.24f,
        animationSpec = infiniteRepeatable(tween(390, easing = FastOutSlowInEasing), AnimRepeatMode.Reverse),
        label = "eq1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), AnimRepeatMode.Reverse),
        label = "eq2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(tween(430, easing = FastOutSlowInEasing), AnimRepeatMode.Reverse),
        label = "eq3"
    )
    Canvas(modifier = modifier) {
        val bars = 4
        val gap = size.width * 0.12f
        val barWidth = (size.width - gap * (bars - 1)) / bars
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
        val heights = if (isPlaying) floatArrayOf(bar0, bar1, bar2, bar3) else floatArrayOf(0.3f, 0.45f, 0.35f, 0.25f)
        for (i in 0 until bars) {
            val h = size.height * heights[i]
            drawRoundRect(
                color = color,
                topLeft = Offset(x = i * (barWidth + gap), y = (size.height - h) / 2f),
                size = Size(width = barWidth, height = h),
                cornerRadius = radius
            )
        }
    }
}

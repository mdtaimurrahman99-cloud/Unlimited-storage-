package com.example.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Rational
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.TelefyInk
import kotlinx.coroutines.delay
import java.util.Locale

data class PlayableMediaRequest(
    val uri: Uri,
    val title: String,
    val subtitle: String = "",
    val mimeType: String,
    val isVideo: Boolean,
    val playlist: List<PlayableMediaRequest> = emptyList(),
    val initialIndex: Int = 0
)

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

private tailrec fun Context.findPlayerActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findPlayerActivity()
    else -> null
}

private fun openWithExternalPlayer(context: Context, item: PlayableMediaRequest) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(item.uri, inferPlaybackMimeType(item.title, item.mimeType, item.isVideo))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        if (it is ActivityNotFoundException) {
            runCatching {
                val fallback = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(item.uri, if (item.isVideo) "video/*" else "audio/*")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(fallback, "Open with"))
            }
        }
    }
}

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
        mutableStateOf(request.initialIndex.coerceIn(0, (effectivePlaylist.size - 1).coerceAtLeast(0)))
    }
    val currentItem = effectivePlaylist.getOrElse(currentIndex) { request }

    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val exoPlayer = remember {
        ExoPlayer.Builder(context)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(if (request.isVideo) C.AUDIO_CONTENT_TYPE_MOVIE else C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .build()
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (exoPlayer.duration > 0L) durationMs = exoPlayer.duration
                if (playbackState == Player.STATE_ENDED) {
                    if (currentIndex < effectivePlaylist.lastIndex) {
                        currentIndex++
                    } else {
                        isPlaying = false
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
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    LaunchedEffect(isPlaying, exoPlayer, errorMessage) {
        while (errorMessage == null) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (exoPlayer.duration > 0L) durationMs = exoPlayer.duration
            delay(if (isPlaying) 200L else 600L)
        }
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
                            listOf(Color(0xFF0E131B), Color(0xFF1A2230), Color(0xFF0D1117))
                        )
                    }
                )
        ) {
            if (currentItem.isVideo) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = true
                            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        }
                    },
                    update = { view ->
                        if (view.player !== exoPlayer) view.player = exoPlayer
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // Sleek Liquid Glass Audio Player UI
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp)
                        .navigationBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(36.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.size(210.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFF38BDF8).copy(alpha = 0.35f),
                                            Color(0xFF818CF8).copy(alpha = 0.25f),
                                            Color.White.copy(alpha = 0.08f)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = currentItem.title,
                                tint = Color.White,
                                modifier = Modifier.size(88.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(30.dp))

                    LiquidGlassCard(
                        shape = RoundedCornerShape(30.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            if (currentItem.subtitle.isNotBlank()) {
                                Text(
                                    text = currentItem.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            val safeDuration = durationMs.coerceAtLeast(1L)
                            Slider(
                                value = positionMs.toFloat().coerceIn(0f, safeDuration.toFloat()),
                                onValueChange = {
                                    val target = it.toLong()
                                    positionMs = target
                                    exoPlayer.seekTo(target)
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
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = formatPlayerMs(durationMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { if (currentIndex > 0) currentIndex-- },
                                    enabled = currentIndex > 0,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.SkipPrevious,
                                        contentDescription = "Previous track",
                                        tint = if (currentIndex > 0) Color.White else Color.White.copy(alpha = 0.35f),
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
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
                                    onClick = {
                                        if (exoPlayer.isPlaying) {
                                            exoPlayer.pause()
                                        } else {
                                            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                                                exoPlayer.seekTo(0L)
                                            }
                                            if (exoPlayer.playbackState == Player.STATE_IDLE) {
                                                exoPlayer.prepare()
                                            }
                                            exoPlayer.play()
                                        }
                                    },
                                    shape = CircleShape,
                                    color = Color.White,
                                    modifier = Modifier
                                        .size(64.dp)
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
                                                modifier = Modifier.size(32.dp)
                                            )
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        val maxPos = if (durationMs > 0L) durationMs else Long.MAX_VALUE
                                        exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(maxPos))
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
                                    onClick = { if (currentIndex < effectivePlaylist.lastIndex) currentIndex++ },
                                    enabled = currentIndex < effectivePlaylist.lastIndex,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.SkipNext,
                                        contentDescription = "Next track",
                                        tint = if (currentIndex < effectivePlaylist.lastIndex) Color.White else Color.White.copy(alpha = 0.35f),
                                        modifier = Modifier.size(30.dp)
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
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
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
    }
}

private fun formatPlayerMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}

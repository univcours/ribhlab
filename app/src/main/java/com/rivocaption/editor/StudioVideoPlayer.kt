package com.rivocaption.editor

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException

/** Actual player state is hoisted from Media3 events, rather than a decorative preview. */
@UnstableApi
@Composable
fun StudioVideoPlayer(
    uri: Uri,
    captions: List<Caption>,
    style: CaptionStyle,
    appearance: CaptionAppearance = CaptionAppearance(),
    showStyleSample: Boolean = false,
    seekToMs: Long?,
    maxPreviewHeight: Dp,
    onPositionChanged: (Long) -> Unit,
    onChangeVideo: () -> Unit,
    onLocalCopy: (Uri) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var expanded by remember(uri) { mutableStateOf(false) }
    var aspect by remember(uri) { mutableFloatStateOf(16f / 9f) }
    var currentMs by remember(uri) { mutableLongStateOf(0L) }
    var durationMs by remember(uri) { mutableLongStateOf(0L) }
    var playbackError by remember(uri) { mutableStateOf<String?>(null) }
    var isPlaying by remember(uri) { mutableStateOf(false) }
    var loading by remember(uri) { mutableStateOf(true) }
    var muted by remember(uri) { mutableStateOf(false) }
    var speed by remember(uri) { mutableFloatStateOf(1f) }
    var canMakeCopy by remember(uri) { mutableStateOf(false) }
    var copying by remember(uri) { mutableStateOf(false) }
    var copyPercent by remember(uri) { mutableIntStateOf(0) }
    var copyJob by remember(uri) { mutableStateOf<Job?>(null) }
    var copyError by remember(uri) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val startLocalCopy = {
        if (!copying) {
            copying = true
            copyError = null
            copyJob = scope.launch {
                try {
                    val local = LocalVideoCopy.create(context.applicationContext, uri) {
                        progress -> if (progress % 5 == 0) {
                            scope.launch { copyPercent = progress }
                        }
                    }
                    onLocalCopy(local)
                } catch (_: CancellationException) {
                    copyError = "Copy cancelled"
                } catch (failure: Exception) {
                    copyError = "Copy failed: " + (failure.message ?: "unknown error")
                } finally {
                    copying = false
                    copyJob = null
                }
            }
        }
    }

    val player = remember(uri) {
        ExoPlayer.Builder(context.applicationContext).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            // Keep controls visible and let the user deliberately start playback.
            playWhenReady = false
            prepare()
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                canMakeCopy = error.errorCode in 2000..2999
                playbackError = when (error.errorCode) {
                    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                    PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
                        "Video inaccessible. Select it again from Files to restore permission."
                    PlaybackException.ERROR_CODE_DECODING_FAILED,
                    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ->
                        "This video codec cannot be decoded on this phone. Try MP4 (H.264/AAC)."
                    else -> "Playback failed: " + error.errorCodeName +
                        (error.cause?.message?.let { " • " + it.take(100) } ?: "")
                }
                loading = false
                isPlaying = false
            }
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
            override fun onPlaybackStateChanged(state: Int) {
                loading = state == Player.STATE_BUFFERING || state == Player.STATE_IDLE
                if (state == Player.STATE_READY) {
                    playbackError = null
                    durationMs = player.duration.coerceAtLeast(0L)
                }
                if (state == Player.STATE_ENDED) {
                    // Prevent a black final frame and a stuck 00:51 / 00:51
                    // state. Return to the beginning without auto-playing.
                    player.pause()
                    player.seekTo(0)
                    currentMs = 0L
                }
            }
            override fun onVideoSizeChanged(size: VideoSize) {
                if (size.width > 0 && size.height > 0) {
                    aspect = (size.width.toFloat() * size.pixelWidthHeightRatio /
                        size.height.toFloat()).coerceIn(0.35f, 3.0f)
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    // Player belongs to this screen; never recreate it on every progress change.
    LaunchedEffect(player, seekToMs) {
        seekToMs?.let { player.seekTo(it.coerceAtLeast(0L)) }
    }
    LaunchedEffect(player) {
        while (true) {
            currentMs = player.currentPosition.coerceAtLeast(0L)
            durationMs = player.duration.coerceAtLeast(0L)
            onPositionChanged(currentMs)
            delay(220)
        }
    }

    val caption = captions.lastOrNull {
        currentMs >= it.startMs && currentMs < it.endMs
    }
    val previewText = caption?.text ?: if (showStyleSample)
        ui("Caption sample") else null
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val height = minOf(maxPreviewHeight, maxWidth / aspect).coerceAtLeast(100.dp)
            val width = minOf(maxWidth, height * aspect)
            Surface(
                modifier = Modifier.fillMaxWidth().height(height),
                shape = RoundedCornerShape(12.dp),
                color = Color.Black
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(modifier = Modifier.width(width).height(height)) {
                        if (!expanded) {
                            Media3Surface(player, Modifier.fillMaxSize())
                            if (previewText != null) {
                                ReaderCaption(
                                    previewText, style, appearance, width,
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                        .padding(bottom = height * (1f - appearance.position(style)))
                                )
                                if (caption == null && showStyleSample) {
                                    Text(ui("SAMPLE · not exported"), color = Color.White,
                                        fontSize = 10.sp,
                                        modifier = Modifier.align(Alignment.TopCenter)
                                            .background(Color(0x98000000))
                                            .padding(horizontal = 6.dp, vertical = 3.dp))
                                }
                            }
                        }
                    }
                    if (loading && playbackError == null) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(36.dp),
                            color = Color(0xFFFFD468)
                        )
                    }
                    if (playbackError != null) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(ui("Cannot play this video"), color = Color.White,
                                style = MaterialTheme.typography.titleSmall)
                            Text(playbackError.orEmpty(), color = Color(0xFFFFD0D0),
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center, maxLines = 4)
                            Row {
                                TextButton(onClick = {
                                    playbackError = null
                                    loading = true
                                    player.prepare()
                                    player.play()
                                }) { Text(ui("Retry")) }
                                TextButton(onClick = onChangeVideo) {
                                    Text(ui("Choose another"))
                                }
                            }
                            if (canMakeCopy && !copying) {
                                TextButton(onClick = startLocalCopy) {
                                    Text(ui("Save local copy & retry"))
                                }
                            }
                            if (copying) {
                                LinearProgressIndicator(
                                    progress = { copyPercent / 100f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(ui("Copying video locally • ") + copyPercent + "%",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall)
                                TextButton(onClick = { copyJob?.cancel() }) {
                                    Text(ui("Cancel copy"))
                                }
                            }
                            if (copyError != null) {
                                Text(copyError.orEmpty(), color = Color(0xFFFFD0D0),
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    // One play control in the transport bar; no duplicated video overlay.
                    // Fullscreen is also controlled exclusively from the transport bar.
                }
            }
        }
        PlayerTransportControls(
            currentMs = currentMs,
            durationMs = durationMs,
            playing = isPlaying,
            muted = muted,
            speed = speed,
            enabled = playbackError == null,
            onPlayPause = {
                if (player.isPlaying) player.pause() else {
                    if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
                    player.play()
                }
            },
            onSeek = { player.seekTo(it) },
            onMute = { muted = !muted; player.volume = if (muted) 0f else 1f },
            onSpeed = { speed = if (speed < 1.25f) 1.5f else 1f; player.setPlaybackSpeed(speed) },
            onFullscreen = { expanded = true }
        )
    }

    if (expanded) {
        Dialog(
            onDismissRequest = { expanded = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize().background(Color(0xFF080808))
                    .padding(horizontal = 5.dp, vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                val maxFrameHeight = minOf(maxHeight - 78.dp, maxWidth / aspect)
                val width = minOf(maxWidth, maxFrameHeight * aspect)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(modifier = Modifier.width(width).height(maxFrameHeight)) {
                        Media3Surface(player, Modifier.fillMaxSize())
                        if (previewText != null) {
                            ReaderCaption(
                                previewText, style, appearance, width,
                                modifier = Modifier.align(Alignment.BottomCenter)
                                    .padding(bottom =
                                        maxFrameHeight * (1f - appearance.position(style)))
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    PlayerTransportControls(
                        currentMs = currentMs, durationMs = durationMs,
                        playing = isPlaying, muted = muted, speed = speed,
                        enabled = playbackError == null,
                        onPlayPause = {
                if (player.isPlaying) player.pause() else {
                    if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
                    player.play()
                }
            },
                        onSeek = { player.seekTo(it) },
                        onMute = { muted = !muted; player.volume = if (muted) 0f else 1f },
                        onSpeed = { speed = if (speed < 1.25f) 1.5f else 1f; player.setPlaybackSpeed(speed) },
                        onFullscreen = { expanded = false }
                    )
                    TextButton(onClick = { expanded = false }) { Text(ui("Close fullscreen")) }
                }
            }
        }
    }
}

@UnstableApi
@Composable
private fun Media3Surface(player: ExoPlayer, modifier: Modifier) {
    AndroidView(
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                this.player = player
                useController = false // Transport controls are visible Compose components.
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setKeepContentOnPlayerReset(true)
            }
        },
        update = { view -> if (view.player !== player) view.player = player },
        modifier = modifier
    )
}

@Composable
private fun PlayerTransportControls(
    currentMs: Long,
    durationMs: Long,
    playing: Boolean,
    muted: Boolean,
    speed: Float,
    enabled: Boolean,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onMute: () -> Unit,
    onSpeed: () -> Unit,
    onFullscreen: () -> Unit
) {
    var scrub by remember { mutableStateOf<Float?>(null) }
    val safeDuration = durationMs.coerceAtLeast(1L)
    val progress = scrub ?: (currentMs.toDouble() / safeDuration).toFloat().coerceIn(0f, 1f)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(11.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 1.dp)) {
            Slider(
                value = progress,
                onValueChange = { scrub = it },
                onValueChangeFinished = {
                    scrub?.let { onSeek((it * safeDuration).toLong()) }
                    scrub = null
                },
                enabled = enabled && durationMs > 0L,
                modifier = Modifier.fillMaxWidth().height(18.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatPlayerTime(currentMs) + " / " + formatPlayerTime(durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton(onClick = { onSeek((currentMs - 10_000).coerceAtLeast(0L)) },
                    enabled = enabled, modifier = Modifier.size(29.dp)) {
                    Icon(painterResource(R.drawable.ic_ms_replay_10),
                        contentDescription = "Back 10 seconds", modifier = Modifier.size(18.dp))
                }
                FilledIconButton(onClick = onPlayPause, enabled = enabled,
                    modifier = Modifier.size(30.dp)) {
                    Icon(
                        painterResource(if (playing) R.drawable.ic_ms_pause
                            else R.drawable.ic_ms_play_arrow),
                        contentDescription = if (playing) "Pause" else "Play",
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = {
                    onSeek((currentMs + 10_000L).coerceAtMost(safeDuration))
                }, enabled = enabled, modifier = Modifier.size(30.dp)) {
                    Icon(painterResource(R.drawable.ic_ms_forward_10),
                        contentDescription = "Forward 10 seconds", modifier = Modifier.size(19.dp))
                }
                Box(
                    modifier = Modifier.size(width = 33.dp, height = 34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = enabled, onClick = onSpeed),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (speed == 1f) "1×" else "1.5×",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onMute, modifier = Modifier.size(29.dp)) {
                    Icon(painterResource(if (muted) R.drawable.ic_ms_volume_off
                        else R.drawable.ic_ms_volume_up),
                        contentDescription = if (muted) "Unmute" else "Mute",
                        modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onFullscreen, modifier = Modifier.size(30.dp)) {
                    Icon(painterResource(R.drawable.ic_ms_fullscreen),
                        contentDescription = "Fullscreen video",
                        modifier = Modifier.size(21.dp))
                }
            }
        }
    }
}

private fun formatPlayerTime(ms: Long): String {
    val seconds = (ms.coerceAtLeast(0L) / 1000L)
    return if (seconds >= 3600) {
        "%02d:%02d:%02d".format(seconds / 3600, (seconds / 60) % 60, seconds % 60)
    } else "%02d:%02d".format(seconds / 60, seconds % 60)
}

@Composable
private fun ReaderCaption(
    text: String, style: CaptionStyle, appearance: CaptionAppearance,
    frameWidth: Dp, modifier: Modifier = Modifier
) {
    val size = (frameWidth.value * appearance.fontFraction(style, text))
        .coerceIn(10f, 70f)
    Surface(
        modifier = modifier.fillMaxWidth(0.86f),
        color = Color(appearance.backgroundColor(style)),
        shape = RoundedCornerShape(9.dp)
    ) {
        Text(text, textAlign = TextAlign.Center,
            color = Color(appearance.textColor(style)),
            fontWeight = FontWeight.Bold, fontSize = size.sp,
            lineHeight = (size * 1.23f).sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
    }
}

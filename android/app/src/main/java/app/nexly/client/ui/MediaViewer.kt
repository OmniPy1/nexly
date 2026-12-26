package app.nexly.client.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem as Playable
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import app.nexly.client.data.Look
import app.nexly.client.data.MediaItem
import app.nexly.client.theme.NexlyPalette
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/** Only the settled page can own a video decoder. The gallery retains no account data on disk. */
@Composable
internal fun MediaViewer(
    item: MediaItem,
    palette: NexlyPalette,
    look: Look,
    onSave: (MediaItem) -> Unit,
    gallery: List<MediaItem> = emptyList(),
    close: () -> Unit,
) {
    BackHandler(onBack = close)
    val pages = remember(item, gallery) {
        if (item in gallery) gallery.distinctBy { it.url } else listOf(item)
    }
    val pager = rememberPagerState(initialPage = pages.indexOfFirst { it.url == item.url }.coerceAtLeast(0)) { pages.size }
    val scope = rememberCoroutineScope()
    val current = pages[pager.currentPage.coerceIn(pages.indices)]
    var chrome by remember { mutableStateOf(true) }
    var zoomed by remember { mutableStateOf(false) }
    var details by remember(current.url) { mutableStateOf(false) }
    var saveWarning by remember(current.url) { mutableStateOf(false) }
    LaunchedEffect(pager.settledPage) { chrome = true; zoomed = false }
    val backdrop = palette.ink.copy(alpha = .08f).compositeOver(Color.Black)
    Box(Modifier.fillMaxSize().background(backdrop)
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
            onClickLabel = "Toggle media controls") { chrome = !chrome }
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        HorizontalPager(
            state = pager, modifier = Modifier.fillMaxSize(),
            key = { pages[it].url }, userScrollEnabled = !zoomed && pages.size > 1,
        ) { index ->
            val page = pages[index]
            if (index == pager.settledPage) {
                if (page.isVideo) {
                    VideoPage(page, palette, look, chrome, details || saveWarning,
                        { chrome = !chrome }, { zoomed = it })
                } else {
                    PhotoPage(page, { chrome = !chrome }, { zoomed = it })
                }
            } else if (!look.dataSaver) {
                val preview = page.preview ?: page.url.takeUnless { page.isVideo }
                if (preview != null) AsyncImage(mediaRequest(preview), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
        }
        if (chrome) {
            Row(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(.7f), Color.Transparent)))
                    .statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MediaButton(Icons.Outlined.Close, "Close media", onClick = close)
                Spacer(Modifier.weight(1f))
                if (pages.size > 1) {
                    MediaButton(Icons.Outlined.ChevronLeft, "Previous", enabled = pager.currentPage > 0) {
                        scope.launch {
                            val next = (pager.currentPage - 1).coerceAtLeast(0)
                            if (look.reduceMotion) pager.scrollToPage(next) else pager.animateScrollToPage(next)
                        }
                    }
                    Text("${pager.currentPage + 1} / ${pages.size}", fontSize = 13.sp, color = Color.White)
                    MediaButton(Icons.Outlined.ChevronRight, "Next", enabled = pager.currentPage < pages.lastIndex) {
                        scope.launch {
                            val next = (pager.currentPage + 1).coerceAtMost(pages.lastIndex)
                            if (look.reduceMotion) pager.scrollToPage(next) else pager.animateScrollToPage(next)
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (current.downloadAvailable())
                    MediaButton(Icons.Outlined.Download, "Save media") { saveWarning = true }
                MediaButton(Icons.Outlined.Info, "Media details") { details = true }
            }
            if (!current.isVideo && look.captions && current.alt.isNotBlank()) Text(
                current.alt, color = Color.White, fontSize = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(.85f))))
                    .navigationBarsPadding().padding(start = 18.dp, end = 18.dp, top = 32.dp, bottom = 16.dp),
            )
        }
    }
    if (details) AlertDialog(
        onDismissRequest = { details = false },
        title = { Text(when (current.type) { "video" -> "Video"; "animated_gif" -> "Animated GIF"; else -> "Photo" }) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(current.alt.ifBlank { "No description was provided." })
                if (current.variants.isNotEmpty()) {
                    Text("Available quality")
                    current.variants.forEach { Text(it.label, fontSize = 13.sp) }
                }
                Text("Pinch or double tap to zoom. Tap once to hide or show controls.", fontSize = 13.sp)
            }
        },
        confirmButton = { TextButton(onClick = { details = false }) { Text("Done", color = palette.text) } },
    )
    if (saveWarning && current.downloadAvailable()) AlertDialog(
        onDismissRequest = { saveWarning = false },
        title = { Text("Save to this device?") },
        text = { Text("Only save media you own or have permission to download. Saved files can be visible to other apps on this device.") },
        confirmButton = { TextButton(onClick = { saveWarning = false; onSave(current) }) { Text("Continue", color = palette.text) } },
        dismissButton = { TextButton(onClick = { saveWarning = false }) { Text("Cancel", color = palette.text) } },
    )
}

@Composable
private fun MediaButton(
    icon: ImageVector, description: String, enabled: Boolean = true,
    large: Boolean = false, onClick: () -> Unit,
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(if (large) 64.dp else 48.dp)) {
        Icon(icon, description, tint = Color.White.copy(if (enabled) 1f else .4f),
            modifier = Modifier.size(if (large) 62.dp else 38.dp).clip(CircleShape)
                .background(Color.Black.copy(alpha = .52f)).padding(if (large) 15.dp else 8.dp))
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun ZoomSurface(
    onTap: () -> Unit, onZoom: (Boolean) -> Unit, content: @Composable BoxScope.() -> Unit,
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val latestTap by rememberUpdatedState(onTap)
    val latestZoom by rememberUpdatedState(onZoom)
    fun update(scale: Float, delta: Offset) {
        val next = scale.coerceIn(1f, 5f)
        val maxX = (next - 1f) * size.width / 2f
        val maxY = (next - 1f) * size.height / 2f
        val shifted = pan * (next / zoom) + delta
        pan = Offset(shifted.x.coerceIn(-maxX, maxX), shifted.y.coerceIn(-maxY, maxY))
        zoom = next
        latestZoom(zoom > 1f)
    }
    val transform = rememberTransformableState { change, delta, _ -> update(zoom * change, delta) }
    Box(Modifier.fillMaxSize().clipToBounds()
        .onSizeChanged { if (size != it) { size = it; update(1f, Offset.Zero) } }
        .transformable(state = transform, canPan = { zoom > 1f })
        .pointerInput(Unit) {
            detectTapGestures(onTap = { latestTap() }, onDoubleTap = { tap ->
                if (zoom > 1f) update(1f, Offset.Zero)
                else update(2.5f, (Offset(size.width / 2f, size.height / 2f) - tap) * 1.5f)
            })
        }) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y
        }, contentAlignment = Alignment.Center, content = content)
    }
}

@Composable
private fun PhotoPage(item: MediaItem, onTap: () -> Unit, onZoom: (Boolean) -> Unit) {
    var failed by remember(item.url) { mutableStateOf(false) }
    var attempt by remember(item.url) { mutableIntStateOf(0) }
    ZoomSurface(onTap, onZoom) {
        if (failed) {
            RetryMedia { failed = false; attempt++ }
        } else key(attempt) {
            var loading by remember { mutableStateOf(true) }
            AsyncImage(model = mediaRequest(item.url), contentDescription = item.alt.ifBlank { "Photo" },
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit,
                onError = { failed = true }, onSuccess = { loading = false })
            if (loading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
        }
    }
}

@Composable
private fun RetryMedia(retry: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Couldn’t load this media.", color = Color.White)
        TextButton(onClick = retry) { Text("Try again", color = Color.White) }
    }
}

internal fun MediaItem.downloadAvailable() =
    url.startsWith("https://") && (
        canDownload ||
        url.contains("i.redd.it") || url.contains("v.redd.it") ||
        url.contains("preview.redd.it") || url.contains("external-preview.redd.it") ||
        url.contains("i.imgur.com") || url.endsWith(".jpg") || url.endsWith(".jpeg") ||
        url.endsWith(".png") || url.endsWith(".webp") || url.endsWith(".gif") ||
        url.endsWith(".mp4") || isVideo
    )

internal fun playbackUrl(item: MediaItem, quality: String, dataSaver: Boolean): String {
    val choices = item.variants.sortedBy { it.bitrate }
    return when {
        choices.isEmpty() -> item.url
        dataSaver || quality == "low" -> choices.first().url
        quality == "medium" -> choices[(choices.size - 1) / 2].url
        else -> choices.last().url
    }
}

@Composable
private fun VideoPage(
    item: MediaItem, palette: NexlyPalette, look: Look, chrome: Boolean, suspended: Boolean,
    toggleChrome: () -> Unit, onZoom: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var foreground by remember(lifecycle) { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    val url = remember(item, look.videoQuality, look.dataSaver) { playbackUrl(item, look.videoQuality, look.dataSaver) }
    var requested by rememberSaveable(url) {
        mutableStateOf(!look.dataSaver && (look.autoPlay == "always" || look.autoPlay == "wifi" && onWifi(context)))
    }
    var position by rememberSaveable(url) { mutableLongStateOf(0L) }
    var muted by rememberSaveable(url) { mutableStateOf(true) }
    var resume by rememberSaveable(url) { mutableStateOf(true) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ -> foreground = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (!foreground || !requested || suspended) {
            if (item.preview != null && !look.dataSaver) {
                AsyncImage(mediaRequest(item.preview), item.alt, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
            if (!requested) MediaButton(Icons.Filled.PlayArrow, "Play", large = true) { requested = true }
            return@Box
        }
        // Dispose both the decoder and network stream on page change, dialog entry or app background.
        val player = remember(url) { ExoPlayer.Builder(context.applicationContext).build() }
        var playing by remember(player) { mutableStateOf(false) }
        var buffering by remember(player) { mutableStateOf(true) }
        var failure by remember(player) { mutableStateOf(false) }
        var ratio by remember(player) { mutableFloatStateOf(16f / 9f) }
        var ready by remember(player) { mutableStateOf(false) }
        DisposableEffect(player) {
            val listener = object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
                override fun onPlaybackStateChanged(playbackState: Int) {
                    buffering = playbackState == Player.STATE_BUFFERING
                }
                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0)
                        ratio = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                }
                override fun onRenderedFirstFrame() { ready = true }
                override fun onPlayerError(error: PlaybackException) { failure = true }
            }
            player.addListener(listener)
            player.setAudioAttributes(AudioAttributes.DEFAULT, true)
            player.setHandleAudioBecomingNoisy(true)
            player.repeatMode = Player.REPEAT_MODE_ONE
            player.setPlaybackSpeed(look.videoSpeed)
            player.volume = 0f
            player.volume = if (muted) 0f else 1f
            player.setMediaItem(Playable.fromUri(url), position)
            player.playWhenReady = resume
            player.prepare()
            onDispose {
                position = player.currentPosition.coerceAtLeast(0L)
                resume = player.playWhenReady
                player.removeListener(listener)
                player.release()
            }
        }
        ZoomSurface(toggleChrome, onZoom) {
            AndroidView(
                factory = { ctx -> TextureView(ctx).also { player.setVideoTextureView(it) } },
                update = { it.keepScreenOn = playing },
                modifier = Modifier.aspectRatio(ratio.coerceIn(.12f, 8f))
                    .semantics { contentDescription = item.alt.ifBlank { "Video" } },
            )
            if (!ready && item.preview != null && !look.dataSaver) {
                AsyncImage(mediaRequest(item.preview), item.alt, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
        }
        when {
            failure -> RetryMedia {
                failure = false; buffering = true
                player.prepare(); player.play()
            }
            buffering -> CircularProgressIndicator(color = Color.White, modifier = Modifier.size(32.dp), strokeWidth = 2.dp)
            chrome || !playing -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    MediaButton(Icons.Outlined.Replay10, "Back 10 seconds") {
                        player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0L))
                    }
                    MediaButton(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        if (playing) "Pause" else "Play", large = true) {
                        if (playing) player.pause() else player.play()
                    }
                    MediaButton(Icons.Outlined.Forward10, "Forward 10 seconds") {
                        if (player.duration > 0L) player.seekTo((player.currentPosition + 10_000).coerceAtMost(player.duration))
                    }
                }
            }
        }
        if (chrome && !failure) {
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(.85f))))
                .navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
                if (look.captions && item.alt.isNotBlank()) Text(item.alt, color = Color.White, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                VideoControls(player, palette, muted, playing) {
                    muted = !muted
                    player.volume = if (muted) 0f else 1f
                }
            }
        }
    }
}

@Composable
private fun VideoControls(player: Player, palette: NexlyPalette, muted: Boolean, playing: Boolean, toggleMute: () -> Unit) {
    var duration by remember(player) { mutableLongStateOf(0L) }
    var time by remember(player) { mutableLongStateOf(0L) }
    var scrub by remember(player) { mutableStateOf<Float?>(null) }
    LaunchedEffect(player, playing) {
        while (true) {
            duration = player.duration.coerceAtLeast(0L)
            time = player.currentPosition.coerceAtLeast(0L)
            delay(if (playing) 300L else 800L)
        }
    }
    val progress = if (duration == 0L) 0f else time.toFloat() / duration
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MediaButton(if (muted) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
            if (muted) "Unmute" else "Mute", onClick = toggleMute)
        Text(mediaTime(scrub?.let { (it * duration).toLong() } ?: time), color = Color.White, fontSize = 11.sp)
        Slider(value = scrub ?: progress.coerceIn(0f, 1f), onValueChange = { scrub = it }, enabled = duration > 0,
            modifier = Modifier.weight(1f).semantics { contentDescription = "Playback position" },
            onValueChangeFinished = {
                scrub?.let { player.seekTo((it * duration).toLong()) }
                scrub = null
            },
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = palette.accent,
                inactiveTrackColor = Color.White.copy(.38f)))
        Text(mediaTime(duration), color = Color.White, fontSize = 11.sp)
    }
}

internal fun mediaTime(milliseconds: Long): String {
    val seconds = milliseconds.coerceAtLeast(0L) / 1000
    return if (seconds >= 3600) String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
        else String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
}

private fun onWifi(context: Context): Boolean = runCatching {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = manager.activeNetwork ?: return false
    val caps = manager.getNetworkCapabilities(network) ?: return false
    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
}.getOrDefault(false)

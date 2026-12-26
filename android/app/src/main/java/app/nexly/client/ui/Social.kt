package app.nexly.client.ui

import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nexly.client.data.Look
import app.nexly.client.data.MediaItem
import app.nexly.client.data.Post
import app.nexly.client.theme.NexlyPalette
import app.nexly.client.theme.NexlyTokens
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem as PlayerItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import kotlin.math.abs

/** Local assets are public. Private file paths and remote media must not outlive the viewing session. */
@Composable
internal fun mediaRequest(url: String?, isPublic: Boolean = false): Any? {
    if (url.isNullOrBlank()) return null
    if (url.startsWith("android.resource://")) return url
    val context = LocalContext.current
    return remember(context, url, isPublic) {
        ImageRequest.Builder(context)
            .data(url)
            .size(1080, 1920)  // request higher resolution for feed thumbnails
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .crossfade(true)
            .build()
    }
}

internal val LocalOpenGallery = staticCompositionLocalOf<((List<MediaItem>, MediaItem) -> Unit)?> { null }

internal fun swipeAction(look: Look, distance: Float, threshold: Float): String? {
    if (!look.gestures || !distance.isFinite() || threshold <= 0f || abs(distance) < threshold) return null
    return (if (distance > 0f) look.swipeRight else look.swipeLeft).takeUnless { it == "none" }
}

internal val Look.postGap: Dp get() = when (density) {
    "compact" -> 4.dp
    "roomy" -> 16.dp
    else -> 10.dp
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Feed(
    posts: List<Post>,
    busy: Boolean,
    more: Boolean,
    palette: NexlyPalette,
    look: Look,
    mine: String,
    hidden: Set<String>,
    onRefresh: () -> Unit,
    onMore: () -> Unit,
    onReply: (String) -> Unit,
    onAuthor: (String) -> Unit,
    onThread: (String) -> Unit,
    onMedia: (MediaItem) -> Unit,
    onLike: (Post) -> Unit,
    onRepost: (Post) -> Unit,
    onSave: (Post) -> Unit,
    onHide: (String) -> Unit,
    onDelete: (Post) -> Unit,
    onLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
) {
    val muted = LocalMuted.current
    val rows by remember(posts, hidden, muted, look.keywordFilter) {
        derivedStateOf {
            val keys = look.keywordFilter.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
            posts.distinctBy { it.id }.filter { p ->
                p.id !in hidden && !muted(p) && (keys.isEmpty() || keys.none { p.text.lowercase().contains(it) })
            }
        }
    }
    val listState = rememberLazyListState()
    if (look.lazyScroll && rows.isNotEmpty()) {
        LaunchedEffect(look.lazyScroll) {
            while (look.lazyScroll) {
                kotlinx.coroutines.delay(2500)
                val info = listState.layoutInfo
                val first = info.visibleItemsInfo.firstOrNull()?.index ?: 0
                if (first < rows.size - 1) listState.animateScrollToItem(first + 1)
            }
        }
    }
    PullToRefreshBox(
        isRefreshing = busy && rows.isNotEmpty(),
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = (look.navHeight + look.navLift + 80).dp),
        ) {
            if (header != null) item(key = "feed-header") { header() }
            if (rows.isEmpty()) item(key = "feed-empty") {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 46.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (busy) {
                        CircularProgressIndicator(color = palette.text, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                    } else {
                        Icon(Icons.Outlined.DynamicFeed, null, tint = palette.muted, modifier = Modifier.size(34.dp))
                        Text(
                            if (posts.isEmpty()) "No posts here yet" else "All posts are filtered",
                            fontWeight = FontWeight.SemiBold, color = palette.text,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                        Text(
                            if (posts.isEmpty()) "Pull down to refresh." else "Review hidden posts and mutes in Labs.",
                            color = palette.muted, fontSize = 14.sp,
                        )
                    }
                }
            }
            items(rows, key = { "post-${it.id}" }, contentType = { "post" }) { post ->
                PostCard(post, palette, look, mine, look.postGap, onReply, onAuthor, onThread, onMedia,
                    onLike, onRepost, onSave, onHide, onDelete, onLink)
            }
            if (more) item(key = "feed-more") {
                TextButton(onClick = onMore, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text("Load more", color = palette.text)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PostCard(
    post: Post,
    palette: NexlyPalette,
    look: Look,
    mine: String,
    gap: androidx.compose.ui.unit.Dp,
    onReply: (String) -> Unit,
    onAuthor: (String) -> Unit,
    onThread: (String) -> Unit,
    onMedia: (MediaItem) -> Unit,
    onLike: (Post) -> Unit,
    onRepost: (Post) -> Unit,
    onSave: (Post) -> Unit,
    onHide: (String) -> Unit,
    onDelete: (Post) -> Unit,
    onLink: (String) -> Unit,
) {
    var menu by remember(post.id, mine) { mutableStateOf(false) }
    var deleting by remember(post.id, mine) { mutableStateOf(false) }
    val share = LocalShare.current
    val quote = LocalQuote.current
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val buzz = LocalHapticFeedback.current
    val card = look.feedStyle == "cards"
    val compact = look.viewMode == "compact" || look.density == "compact"
    val action: (String) -> Unit = { kind ->
        if (haptics && kind != "none") buzz.performHapticFeedback(HapticFeedbackType.LongPress)
        when (kind) {
            "save" -> onSave(post)
            "like" -> onLike(post)
            "hide" -> onHide(post.id)
            "reply" -> onReply(post.id)
            "repost" -> onRepost(post)
            "share" -> share(post)
        }
    }
    val latestAction by rememberUpdatedState(action)
    val doubleTap: (() -> Unit)? = if (look.doubleTapLike) {
        { if (!post.liked) action("like") }
    } else null
    val gestures = look.gestures && (look.swipeLeft != "none" || look.swipeRight != "none")
    val threshold = with(LocalDensity.current) { look.swipeThreshold.dp.toPx() }
    var drag by remember(post.id, mine, gestures) { mutableFloatStateOf(0f) }
    var dragging by remember(post.id, mine, gestures) { mutableStateOf(false) }
    val offset = animateFloatAsState(drag, LocalMotion.current.spec(), label = "post swipe")
    val swipe = if (!gestures) Modifier else Modifier.pointerInput(post.id, mine, look, threshold) {
        try {
            detectHorizontalDragGestures(
                onDragStart = { dragging = true },
                onHorizontalDrag = { _, delta ->
                    drag = (drag + delta).coerceIn(
                        if (look.swipeLeft == "none") 0f else -threshold * 1.35f,
                        if (look.swipeRight == "none") 0f else threshold * 1.35f,
                    )
                },
                onDragEnd = {
                    swipeAction(look, drag, threshold)?.let(latestAction)
                    dragging = false
                    drag = 0f
                },
                onDragCancel = { dragging = false; drag = 0f },
            )
        } finally {
            dragging = false
            drag = 0f
        }
    }
    val body = when (look.typeScale) {
        "sm" -> 14.sp
        "lg" -> 18.sp
        else -> 15.sp
    }
    val shape = NexlyTokens.cardShape
    Box(Modifier.fillMaxWidth().clip(androidx.compose.ui.graphics.RectangleShape)) {
        if (drag != 0f) {
            val kind = if (drag > 0) look.swipeRight else look.swipeLeft
            val reveal = (abs(drag) / threshold).coerceIn(0f, 1f)
            Text(kind.replaceFirstChar { it.uppercase() }, color = palette.text.copy(alpha = reveal),
                fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(if (drag > 0) androidx.compose.ui.AbsoluteAlignment.CenterLeft else androidx.compose.ui.AbsoluteAlignment.CenterRight).padding(horizontal = 8.dp))
        }
        Column(
            Modifier.fillMaxWidth()
                .graphicsLayer { translationX = if (dragging || look.reduceMotion) drag else offset.value }
                .then(if (card) Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    .clip(shape).background(palette.surface).border(1.dp, palette.line, shape) else Modifier)
                .then(swipe)
                .combinedClickable(
                    onClickLabel = "Open conversation",
                    onClick = { onThread(post.id) },
                    onDoubleClick = doubleTap,
                    onLongClick = { menu = true },
                    onLongClickLabel = "Post options",
                )
                .padding(horizontal = 16.dp)
                .padding(top = gap, bottom = gap * 0.25f),
        ) {
            if (post.repostedBy.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 5.dp)) {
                    Icon(Icons.Outlined.ArrowDownward, null, tint = palette.muted, modifier = Modifier.size(15.dp))
                    Text("Reposted by ${post.repostedBy}", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).heightIn(min = 48.dp)
                        .clickable(enabled = post.authorId.isNotBlank(), onClickLabel = "Open profile") { onAuthor(post.authorId) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(post.authorPortrait, post.authorName, if (compact) 34.dp else 40.dp, palette)
                    Column(Modifier.padding(start = 10.dp).weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val tag = LocalUserTags.current.firstOrNull { it.handle.equals(post.authorHandle, true) }
                        Text((post.authorName.ifBlank { post.authorHandle.ifBlank { "Unknown author" } }) + (tag?.let { " · ${it.label}" } ?: ""),
                                color = palette.text, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            if (post.verified) VerifiedBadge(palette)
                        }
                        val meta = listOfNotNull(
                            post.authorHandle.takeIf(String::isNotBlank)?.let { "@$it" },
                            relTime(post.createdAt).takeIf(String::isNotBlank),
                        ).joinToString("  ·  ")
                        if (meta.isNotBlank()) Text(meta, color = palette.muted, fontSize = 12.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Outlined.MoreHoriz, "Post options", tint = palette.text)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = palette.surface) {
                        if (!post.isProtected) DropdownMenuItem(text = { Text("Quote post") }, onClick = { menu = false; quote(post) })
                        if (look.actionBar == "minimal") {
                            DropdownMenuItem(text = { Text(if (post.saved) "Remove bookmark" else "Bookmark") }, onClick = { menu = false; action("save") })
                            if (!post.isProtected) DropdownMenuItem(text = { Text(if (post.reposted) "Clear vote" else "Downvote") }, onClick = { menu = false; action("repost") })
                        }
                        if (!post.isProtected && post.id.isNotBlank() && post.id.all(Char::isDigit) && !mine.startsWith("local-")) {
                            DropdownMenuItem(text = { Text("Share link") }, onClick = {
                                menu = false
                                val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(Intent.EXTRA_TEXT, "https://www.reddit.com${post.id}")
                                context.startActivity(Intent.createChooser(intent, "Share post"))
                            })
                        }
                        if (!post.isProtected) DropdownMenuItem(text = { Text("Share as image") }, onClick = { menu = false; share(post) })
                        DropdownMenuItem(text = { Text("Hide on this device") }, onClick = { menu = false; action("hide") })
                        if (post.authorId == mine && mine.isNotBlank()) {
                            DropdownMenuItem(text = { Text("Delete post", color = palette.danger) }, onClick = { menu = false; deleting = true })
                        }
                    }
                }
            }
            val poster = look.viewMode == "poster"
            var revealed by remember(post.id) { mutableStateOf(!look.blurSpoilers || !post.spoiler) }
            if (revealed) {
                if ((look.mediaFirst || poster) && post.media.isNotEmpty()) MediaBlock(post.media, palette, look, doubleTap, !post.isProtected && !mine.startsWith("local-"), onMedia, poster)
                if (post.text.isNotBlank() && !poster) PostBody(post.text, palette, body, Modifier.fillMaxWidth().padding(top = gap * 0.55f), onLink)
                if (!look.mediaFirst && !poster && post.media.isNotEmpty()) MediaBlock(post.media, palette, look, doubleTap, !post.isProtected && !mine.startsWith("local-"), onMedia, false)
                if (poster && post.text.isNotBlank()) PostBody(post.text, palette, body, Modifier.fillMaxWidth().padding(top = gap * 0.55f), onLink)
            } else {
                Box(Modifier.fillMaxWidth().height(160.dp).background(Color.Black.copy(0.85f)).clickable { revealed = true },
                    contentAlignment = Alignment.Center) {
                    Text("Spoiler — tap to reveal", color = Color.White, fontSize = 14.sp)
                }
            }
            if (post.quoteText.isNotBlank()) {
                Column(Modifier.fillMaxWidth().padding(top = 10.dp)
                    .clip(NexlyTokens.buttonShape).border(1.dp, palette.line, NexlyTokens.buttonShape).padding(14.dp)) {
                    if (post.quoteHandle.isNotBlank()) Text("@${post.quoteHandle}", color = palette.muted, fontSize = 12.sp)
                    PostBody(post.quoteText, palette, 14.sp, Modifier, onLink)
                }
            }
            PostActions(post, palette, look, action) { share(post) }
        }
        if (!card) HorizontalDivider(Modifier.align(Alignment.BottomCenter), color = palette.line.copy(alpha = .6f))
    }
    if (deleting && mine.isNotBlank() && post.authorId == mine) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Delete this post?") },
            text = { Text("This permanently removes the post by @${post.authorHandle}.") },
            confirmButton = {
                TextButton(onClick = { deleting = false; onDelete(post) }) { Text("Delete", color = palette.danger) }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel", color = palette.text) } },
        )
    }
}

@Composable
internal fun VerifiedBadge(palette: NexlyPalette) {
    Icon(Icons.Filled.Verified, "Verified on Reddit", tint = if (palette.dark) Color(0xFF69BCFF) else Color(0xFF0865BD),
        modifier = Modifier.padding(start = 4.dp).size(16.dp))
}

@Composable
private fun PostActions(post: Post, palette: NexlyPalette, look: Look, action: (String) -> Unit, share: () -> Unit) {
    val counts = look.actionBar == "full"
    val full = look.actionBar != "minimal"
    val dark = palette.dark
    val liked = if (dark) Color(0xFFFF568B) else Color(0xFFB5094C)
    val reposted = if (dark) Color(0xFF5CD8BB) else Color(0xFF006349)
    val scale by animateFloatAsState(if (post.liked && !look.reduceMotion) 1.15f else 1f, LocalMotion.current.spec(), label = "like")
    Row(Modifier.fillMaxWidth().padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Action(Icons.Outlined.ChatBubbleOutline, "Reply", post.replies, counts, palette.text) { action("reply") }
        if (full && !post.isProtected) Action(Icons.Outlined.ArrowDownward, if (post.reposted) "Clear vote" else "Downvote", post.reposts, counts,
            if (post.reposted) reposted else palette.text) { action("repost") }
        Action(if (post.liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, if (post.liked) "Unlike" else "Like",
            post.likes, counts, if (post.liked) liked else palette.text, scale) { action("like") }
        if (full) {
            IconButton(onClick = { action("save") }) {
                Icon(if (post.saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    if (post.saved) "Remove bookmark" else "Bookmark", tint = palette.text, modifier = Modifier.size(21.dp))
            }
            if (!post.isProtected) IconButton(onClick = share) { Icon(Icons.Outlined.Share, "Share as image", tint = palette.text, modifier = Modifier.size(20.dp)) }
        }
    }
}

@Composable
private fun RowScope.Action(
    icon: ImageVector, description: String, count: Int, showCount: Boolean, color: Color,
    scale: Float = 1f, onClick: () -> Unit,
) {
    Row(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
        .semantics(mergeDescendants = true) { contentDescription = if (showCount) "$description, $count" else description }
        .clickable(role = Role.Button, onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = color, modifier = Modifier.size(21.dp).graphicsLayer { scaleX = scale; scaleY = scale })
        if (showCount && count > 0) Text(compact(count), color = color, fontSize = 12.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 5.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val WebLink = Regex("https://\\S+")

@Composable
internal fun PostBody(text: String, palette: NexlyPalette, size: TextUnit, modifier: Modifier, onLink: (String) -> Unit) {
    val callback = rememberUpdatedState(onLink)
    val annotated = remember(text, palette.text) {
        buildAnnotatedString {
            var index = 0
            WebLink.findAll(text).forEach { match ->
                append(text.substring(index, match.range.first))
                val url = match.value.trimEnd('.', ',', ')')
                val styles = TextLinkStyles(style = SpanStyle(color = palette.text, textDecoration = TextDecoration.Underline))
                withLink(LinkAnnotation.Url(url, styles) { callback.value(url) }) { append(url) }
                index = match.range.first + url.length
            }
            if (index < text.length) append(text.substring(index))
        }
    }
    Text(annotated, modifier = modifier, color = palette.text, fontSize = size, lineHeight = size * 1.36f)
}

@Composable
private fun MediaBlock(
    media: List<MediaItem>,
    palette: NexlyPalette,
    look: Look,
    doubleTap: (() -> Unit)?,
    isPublic: Boolean,
    onOpen: (MediaItem) -> Unit,
    poster: Boolean = false,
) {
    val showGallery = LocalOpenGallery.current
    val items = remember(media) { media.distinctBy { it.url } }
    val open: (MediaItem) -> Unit = { item -> showGallery?.invoke(items, item) ?: onOpen(item) }
    val photoRatio = if (look.density == "compact") 2.05f else 1.64f
    Spacer(Modifier.height(if (look.density == "compact") 6.dp else 10.dp))
    when {
        items.size == 1 -> Thumb(items.first(), palette, look, Modifier.fillMaxWidth().aspectRatio(if (poster) 0.75f else photoRatio), doubleTap, isPublic, open)
        look.mediaGrid == "carousel" -> LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            items(items, key = { it.url }) { photo ->
                Thumb(photo, palette, look, Modifier.fillParentMaxWidth(.86f).aspectRatio(1.4f), doubleTap, isPublic, open)
            }
        }
        look.mediaGrid == "stack" -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items.forEach { photo -> Thumb(photo, palette, look, Modifier.fillMaxWidth().aspectRatio(photoRatio), doubleTap, isPublic, open) }
        }
        else -> Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            items.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    pair.forEach { photo ->
                        Thumb(photo, palette, look, Modifier.weight(1f).aspectRatio(if (pair.size == 1) 2.05f else 1f), doubleTap, isPublic, open)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Thumb(
    item: MediaItem,
    palette: NexlyPalette,
    look: Look,
    modifier: Modifier,
    doubleTap: (() -> Unit)? = null,
    isPublic: Boolean = false,
    onOpen: (MediaItem) -> Unit,
) {
    val still = item.preview?.takeIf { it.isNotBlank() } ?: item.url.takeUnless { item.isVideo }
    var failed by remember(still) { mutableStateOf(false) }
    val kind = when (item.type) { "animated_gif" -> "GIF"; "video" -> "Video"; else -> "Photo" }
    val suppressed = look.dataSaver && still?.startsWith("https:") == true
    Box(
        modifier.clip(NexlyTokens.buttonShape).background(palette.raised)
            .combinedClickable(onClickLabel = "Open $kind", onClick = { onOpen(item) }, onDoubleClick = doubleTap),
    ) {
        val shouldAutoplay = item.isVideo && look.autoPlay != "never"
        if (shouldAutoplay) {
            InlineMutedVideo(item.url, Modifier.fillMaxSize())
        } else if (!suppressed && still != null && !failed) {
            AsyncImage(mediaRequest(still, isPublic), item.alt.ifBlank { kind }, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, onError = { failed = true })
            if (item.isVideo) Box(
                Modifier.align(Alignment.Center).size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = .52f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(28.dp))
            }
        } else {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(if (item.isVideo) Icons.Filled.PlayArrow else Icons.Outlined.Photo, null, tint = palette.text)
                Text(if (suppressed) "Load $kind" else "Open $kind", color = palette.text, fontSize = 13.sp)
            }
        }
        if (item.galleryCount > 1) {
            Text("${item.galleryCount}", color = Color.White, fontSize = 11.sp,
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                    .clip(CircleShape).background(Color.Black.copy(.6f)).padding(horizontal = 6.dp, vertical = 2.dp))
        }
        if (item.url.startsWith("https://")) {
            val download = LocalDownload.current
            IconButton(onClick = { download(item) }, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                Icon(Icons.Outlined.Download, "Download $kind", tint = Color.White,
                    modifier = Modifier.size(36.dp).clip(CircleShape).background(Color.Black.copy(alpha = .7f)).padding(8.dp))
            }
        }
        if (look.captions && item.alt.isNotBlank()) {
            Text(item.alt, color = Color.White, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color.Black.copy(alpha = .64f))
                    .padding(horizontal = 10.dp, vertical = 6.dp))
        }
    }
}


@Composable
private fun InlineMutedVideo(url: String, modifier: Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var muted by remember(url) { mutableStateOf(true) }
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(PlayerItem.fromUri(url))
            volume = 0f
            repeatMode = androidx.media3.common.Player.REPEAT_MODE_ONE
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    Box(modifier) {
        AndroidView(
            factory = {
                PlayerView(it).apply {
                    useController = false
                    this.player = player
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        IconButton(onClick = {
            muted = !muted
            player.volume = if (muted) 0f else 1f
        }, modifier = Modifier.align(Alignment.BottomStart).padding(4.dp)) {
            Icon(if (muted) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
                if (muted) "Unmute" else "Mute", tint = Color.White,
                modifier = Modifier.size(28.dp).clip(CircleShape).background(Color.Black.copy(alpha = .55f)).padding(5.dp))
        }
    }
}

package app.nexly.client.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.nexly.client.NexlyViewModel
import app.nexly.client.applyFps
import app.nexly.client.data.Look
import app.nexly.client.data.MediaItem
import app.nexly.client.data.MuteRule
import app.nexly.client.data.Post
import app.nexly.client.panelHz
import app.nexly.client.theme.NexlyPalette
import app.nexly.client.theme.namedPalette
import app.nexly.client.theme.rememberPalette
import app.nexly.client.theme.themeChoices
import coil.compose.AsyncImage
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val tabs = listOf("home", "search", "media", "alerts", "saved")
private val icons = mapOf(
    "home" to Icons.Filled.Home,
    "search" to Icons.Filled.Search,
    "media" to Icons.Filled.PlayArrow,
    "alerts" to Icons.Filled.Notifications,
    "saved" to Icons.Filled.Bookmark,
)
private val springy = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
private val slide = spring<IntOffset>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NexlyApp(model: NexlyViewModel) {
    val context = LocalContext.current
    val palette = rememberPalette(model.look.theme)
    LaunchedEffect(Unit) { model.notePanel(panelHz(context)) }
    LaunchedEffect(model.look.fps) { (context as? Activity)?.let { applyFps(it, model.look.fps) } }
    val session = model.session
    var cookieGate by remember { mutableStateOf(false) }
    if (session == null) {
        if (cookieGate) CookieLogin(model, palette) { cookieGate = false } else Welcome(model, palette) { cookieGate = true }
        return
    }
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState { tabs.size }
    val tab = tabs[pager.currentPage]
    var composing by remember { mutableStateOf(false) }
    var replyTo by remember { mutableStateOf<String?>(null) }
    var settings by remember { mutableStateOf(false) }
    var viewer by remember { mutableStateOf<MediaItem?>(null) }
    var draft by remember { mutableStateOf("") }
    var forYou by remember { mutableStateOf(false) }
    val mine = session.account.id
    val openLink: (String) -> Unit = { model.openLink(context, it) }
    LaunchedEffect(tab) {
        when (tab) {
            "alerts" -> if (!model.alertsReady) model.refresh("alerts")
            "saved" -> if (!model.savedReady) model.refresh("saved")
            "home", "media" -> if (model.home.isEmpty()) model.refresh("home")
        }
    }
    val overlay = settings || composing || viewer != null || model.threadId != null || model.profileId != null || model.listId != null
    if (overlay) {
        BackHandler {
            when {
                viewer != null -> viewer = null
                composing -> composing = false
                model.threadId != null -> model.closeThread()
                model.profileId != null -> model.closeProfile()
                model.listId != null -> model.closeList()
                settings -> settings = false
            }
        }
    }
    Box(Modifier.fillMaxSize().background(palette.ink)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Header(tab, session.account.handle, session.account.portrait, palette, model.busy, { model.openProfile(session.account.id) }, {
                when (tab) {
                    "search" -> model.refresh("search")
                    "alerts" -> model.refresh("alerts")
                    "saved" -> model.refresh("saved")
                    else -> model.refresh("home")
                }
            }, { settings = true }, { replyTo = null; composing = true })
            if (model.error != null) {
                Text(
                    model.error ?: "",
                    color = palette.danger,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).bounce { model.dismissError() },
                    fontSize = 13.sp,
                )
            }
            HorizontalPager(pager, Modifier.weight(1f).fillMaxSize(), userScrollEnabled = !overlay) { page ->
                when (tabs[page]) {
                    "search" -> SearchTab(model, palette, draft, { draft = it }, { replyTo = it; composing = true }, { model.openProfile(it) }, { model.openThread(it) }, { viewer = it }, openLink)
                    "media" -> Feed(model.home.filter { it.media.isNotEmpty() }, model.busy, model.homeMore, palette, model.look, mine, model.hidden, model.muteRules, { model.refresh("home") }, { model.refresh("home", append = true) }, { replyTo = it; composing = true }, { model.openProfile(it) }, { model.openThread(it) }, { viewer = it }, model::like, model::repost, model::savePost, model::hidePost, model::deletePost, openLink)
                    "alerts" -> Column(Modifier.fillMaxSize()) {
                        Text("Replies and mentions. Direct messages stay on X.", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                        Feed(model.alerts, model.busy, model.alertsMore, palette, model.look, mine, model.hidden, model.muteRules, { model.refresh("alerts") }, { model.refresh("alerts", append = true) }, { replyTo = it; composing = true }, { model.openProfile(it) }, { model.openThread(it) }, { viewer = it }, model::like, model::repost, model::savePost, model::hidePost, model::deletePost, openLink, Modifier.weight(1f))
                    }
                    "saved" -> Feed(model.saved, model.busy, model.savedMore, palette, model.look, mine, model.hidden, model.muteRules, { model.refresh("saved") }, { model.refresh("saved", append = true) }, { replyTo = it; composing = true }, { model.openProfile(it) }, { model.openThread(it) }, { viewer = it }, model::like, model::repost, model::savePost, model::hidePost, model::deletePost, openLink)
                    else -> Column(Modifier.fillMaxSize()) {
                        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Following", color = palette.accentInk, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(palette.accent).padding(horizontal = 12.dp, vertical = 6.dp))
                            Text("For You", color = if (forYou) palette.accentInk else palette.text, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (forYou) palette.accent else palette.raised).bounce { forYou = !forYou }.padding(horizontal = 12.dp, vertical = 6.dp))
                        }
                        if (forYou) Text("X does not give other apps the For You ranking. This is your Following timeline.", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                        if (!model.look.hideStories) Stories(model.home, palette) { model.openProfile(it) }
                        Feed(model.home, model.busy, model.homeMore, palette, model.look, mine, model.hidden, model.muteRules, { model.refresh("home") }, { model.refresh("home", append = true) }, { replyTo = it; composing = true }, { model.openProfile(it) }, { model.openThread(it) }, { viewer = it }, model::like, model::repost, model::savePost, model::hidePost, model::deletePost, openLink, Modifier.weight(1f))
                    }
                }
            }
        }
        CapsuleNav(tab, model.look, palette, { scope.launch { pager.animateScrollToPage(tabs.indexOf(it)) } }, Modifier.align(Alignment.BottomCenter))
        Sheet(composing, palette) { Composer(model, palette, replyTo) { composing = false } }
        Sheet(settings, palette) { Settings(model, palette) { settings = false } }
        Sheet(model.profileId != null, palette) { ProfileSheet(model, palette, { replyTo = it; composing = true }, { model.openThread(it) }, { viewer = it }) }
        Sheet(model.threadId != null, palette) { ThreadSheet(model, palette, { replyTo = it; composing = true }, { model.openProfile(it) }, { viewer = it }) }
        Sheet(model.listId != null, palette) { ListSheet(model, palette, { replyTo = it; composing = true }, { model.openProfile(it) }, { model.openThread(it) }, { viewer = it }) }
        viewer?.let { item ->
            MediaViewer(item, palette, model.look.imageFormat, { scale, chosen ->
                val video = item.type == "video" || item.type == "animated_gif"
                model.download(item.type, item.url, if (video) "video" else "image", scale, if (video) "mp4" else chosen)
            }) { viewer = null }
        }
    }
}

@Composable
private fun Welcome(model: NexlyViewModel, palette: NexlyPalette, onCookies: () -> Unit) {
    val context = LocalContext.current
    val scale = remember { Animatable(0.72f) }
    val fade = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
        fade.animateTo(1f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow))
    }
    Box(Modifier.fillMaxSize().background(palette.ink)) {
        WaveBackdrop(palette, Modifier.fillMaxSize())
        Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(28.dp).graphicsLayer { alpha = fade.value },
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(84.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value }.clip(RoundedCornerShape(26.dp)).background(palette.surface),
            contentAlignment = Alignment.Center,
        ) {
            Text("N", color = palette.text, fontSize = 42.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(20.dp))
        Text("Nexly", color = palette.text, fontSize = 42.sp, fontWeight = FontWeight.SemiBold)
        Text("Social. Personalized. Yours.", color = palette.muted, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(28.dp))
        if (model.error != null) Text(model.error ?: "", color = palette.danger, modifier = Modifier.padding(bottom = 12.dp))
        Button(
            onClick = { model.signIn { model.openAuth(context, it) } },
            enabled = !model.busy,
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentInk),
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(27.dp),
        ) { Text(if (model.busy) "Signing in" else "Sign in with X") }
        Button(
            onClick = onCookies,
            enabled = !model.busy,
            colors = ButtonDefaults.buttonColors(containerColor = palette.raised, contentColor = palette.text),
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(54.dp),
            shape = RoundedCornerShape(27.dp),
        ) { Text("Use my X session") }
        Text("The session button opens X in the app and keeps the login on this phone. Nexly never asks for your password.", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
        }
    }
}

@Composable
private fun WaveBackdrop(palette: NexlyPalette, modifier: Modifier) {
    val shift by rememberInfiniteTransition(label = "wave").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart),
        label = "shift",
    )
    Canvas(modifier) {
        val width = size.width
        val height = size.height
        repeat(3) { band ->
            val path = Path()
            val amp = 16f + band * 12f
            val base = height * (0.58f + band * 0.1f)
            path.moveTo(0f, height)
            path.lineTo(0f, base)
            var x = 0f
            while (x <= width) {
                val y = base + kotlin.math.sin((x / width + shift + band * 0.18f) * 6.28318f * 1.5f) * amp
                path.lineTo(x, y)
                x += 10f
            }
            path.lineTo(width, height)
            path.close()
            drawPath(path, palette.raised.copy(alpha = 0.72f - band * 0.16f))
        }
    }
}

@Composable
private fun CookieLogin(model: NexlyViewModel, palette: NexlyPalette, close: () -> Unit) {
    Column(Modifier.fillMaxSize().background(palette.ink)) {
        Row(Modifier.statusBarsPadding().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = close) { Text("Back", color = palette.accent) }
            Text("Sign in on X", color = palette.text, fontWeight = FontWeight.SemiBold)
        }
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.userAgentString = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            val jar = CookieManager.getInstance().getCookie("https://x.com").orEmpty()
                            if (jar.contains("auth_token=") && jar.contains("ct0=")) model.finishWebSignIn(jar)
                        }
                    }
                    loadUrl("https://x.com/i/flow/login")
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
    }
}

@Composable
private fun Header(tab: String, handle: String, portrait: String?, palette: NexlyPalette, busy: Boolean, onProfile: () -> Unit, onRefresh: () -> Unit, onSettings: () -> Unit, onCompose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(portrait, handle, 36.dp, palette, Modifier.bounce(onProfile))
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(title(tab), color = palette.text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Text("@$handle", color = palette.muted, fontSize = 12.sp)
        }
        if (busy) CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, "Refresh", tint = palette.text) }
        IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, "Settings", tint = palette.text) }
        IconButton(onClick = onCompose) { Icon(Icons.Filled.Edit, "New post", tint = palette.text) }
    }
}

@Composable
private fun Stories(posts: List<Post>, palette: NexlyPalette, onOpen: (String) -> Unit) {
    val people = posts.mapNotNull { post ->
        if (post.authorId.isBlank()) null else post.authorId to post
    }.distinctBy { it.first }.take(12)
    if (people.isEmpty()) return
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(people, key = { it.first }) { (_, post) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.bounce { onOpen(post.authorId) }) {
                Box(Modifier.size(62.dp).clip(CircleShape).border(2.dp, palette.accent, CircleShape).padding(3.dp)) {
                    Avatar(post.authorPortrait, post.authorName, 56.dp, palette)
                }
                Text(post.authorName.ifBlank { post.authorHandle }.take(10), color = palette.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Feed(
    posts: List<Post>,
    busy: Boolean,
    more: Boolean,
    palette: NexlyPalette,
    look: Look,
    mine: String,
    hidden: Set<String>,
    mutes: List<MuteRule>,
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
    modifier: Modifier = Modifier.fillMaxSize(),
) {
    val rows = posts.filter { post -> post.id !in hidden && mutes.none { rule -> matchesMute(post, rule) } }
    val gap = when (look.density) {
        "compact" -> 4.dp
        "roomy" -> 16.dp
        else -> 10.dp
    }
    PullToRefreshBox(isRefreshing = busy && rows.isNotEmpty(), onRefresh = onRefresh, modifier = modifier.fillMaxWidth()) {
        if (busy && rows.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = palette.accent) }
        } else if (rows.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(bottom = 120.dp, start = 28.dp, end = 28.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (posts.isEmpty()) "Nothing here yet" else "Hidden posts are in Settings", color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (posts.isEmpty()) "Pull to refresh. If this stays empty, X has no API credit left on this app." else "Unhide them from Settings.",
                        color = palette.muted,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 128.dp)) {
                items(rows, key = { it.id }) { post ->
                    PostCard(post, palette, look, mine, gap, onReply, onAuthor, onThread, onMedia, onLike, onRepost, onSave, onHide, onDelete, onLink)
                }
                if (more) {
                    item {
                        TextButton(onClick = onMore, modifier = Modifier.fillMaxWidth()) { Text("Load more", color = palette.accent) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PostCard(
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
    val scope = rememberCoroutineScope()
    val shift = remember { Animatable(0f) }
    val body = when (look.typeScale) {
        "sm" -> 14.sp
        "lg" -> 18.sp
        else -> 16.sp
    }
    Box(Modifier.fillMaxWidth()) {
        Row(Modifier.matchParentSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Save", color = palette.accent, fontWeight = FontWeight.SemiBold)
            Text("Hide", color = palette.muted, fontWeight = FontWeight.SemiBold)
        }
        Column(
            Modifier
                .fillMaxWidth()
                .offset { IntOffset(shift.value.roundToInt(), 0) }
                .background(palette.ink)
                .padding(horizontal = 14.dp, vertical = gap)
                .then(
                    if (!look.gestures) Modifier.bounce { onThread(post.id) }
                    else Modifier.pointerInput(post.id) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { _, drag -> scope.launch { shift.snapTo((shift.value + drag).coerceIn(-220f, 220f)) } },
                            onDragEnd = {
                                val value = shift.value
                                if (value > 140f) onSave(post)
                                if (value < -140f) onHide(post.id)
                                scope.launch { shift.animateTo(0f, springy) }
                            },
                            onDragCancel = { scope.launch { shift.animateTo(0f, springy) } },
                        )
                    },
                ),
        ) {
            if (post.repostedBy.isNotBlank()) Text("Reposted by ${post.repostedBy}", color = palette.muted, fontSize = 12.sp)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.bounce { onAuthor(post.authorId) }) {
                Avatar(post.authorPortrait, post.authorName, 40.dp, palette)
                Column(Modifier.padding(start = 10.dp).weight(1f)) {
                    Text(post.authorName.ifBlank { "Post" }, color = palette.text, fontWeight = FontWeight.SemiBold)
                    Text("@${post.authorHandle.ifBlank { "x" }}  ${relTime(post.createdAt)}", color = palette.muted, fontSize = 12.sp)
                }
            }
            if (look.mediaFirst && post.media.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                MediaBlock(post.media, palette, look, onMedia)
            }
            if (post.text.isNotBlank()) PostBody(post.text, palette, body, Modifier.padding(top = 8.dp).bounce { onThread(post.id) }, onLink)
            if (!look.mediaFirst && post.media.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                MediaBlock(post.media, palette, look, onMedia)
            }
            if (post.quoteText.isNotBlank()) {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, palette.line, RoundedCornerShape(16.dp)).padding(12.dp)) {
                    if (post.quoteHandle.isNotBlank()) Text("@${post.quoteHandle}", color = palette.muted, fontSize = 12.sp)
                    Text(post.quoteText, color = palette.text, fontSize = 14.sp)
                }
            }
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Action(Icons.Filled.Edit, post.replies, palette.muted, palette) { onReply(post.id) }
                Action(Icons.Filled.Repeat, post.reposts, if (post.reposted) palette.accent else palette.muted, palette) { onRepost(post) }
                Action(Icons.Filled.Favorite, post.likes, if (post.liked) palette.accent else palette.muted, palette) { onLike(post) }
                Action(Icons.Filled.Bookmark, 0, if (post.saved) palette.accent else palette.muted, palette) { onSave(post) }
                if (post.authorId == mine && mine.isNotBlank()) {
                    Text("Delete", color = palette.danger, fontSize = 12.sp, modifier = Modifier.bounce { onDelete(post) })
                }
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
}

@Composable
private fun Action(icon: ImageVector, count: Int, tint: Color, palette: NexlyPalette, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.bounce(onClick).padding(end = 14.dp)) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        if (count > 0) Text(compact(count), color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun MediaBlock(media: List<MediaItem>, palette: NexlyPalette, look: Look, onOpen: (MediaItem) -> Unit) {
    if (media.size == 1) {
        Thumb(media[0], palette, look, Modifier.fillMaxWidth().height(if (look.density == "compact") 180.dp else 230.dp), onOpen)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        media.take(4).chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { item -> Thumb(item, palette, look, Modifier.weight(1f).height(140.dp), onOpen) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Thumb(item: MediaItem, palette: NexlyPalette, look: Look, modifier: Modifier, onOpen: (MediaItem) -> Unit) {
    val still = item.preview ?: if (item.type == "photo") item.url else null
    Box(modifier.clip(RoundedCornerShape(18.dp)).background(palette.raised).bounce { onOpen(item) }) {
        if (look.dataSaver || still == null) {
            Text(if (item.type == "photo") "Photo" else "Video", color = palette.muted, modifier = Modifier.align(Alignment.Center))
        } else {
            AsyncImage(still, item.alt.ifBlank { null }, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        if (item.type != "photo") Icon(Icons.Filled.PlayArrow, "Play", tint = Color.White, modifier = Modifier.align(Alignment.Center).size(36.dp))
        if (look.captions && item.alt.isNotBlank()) {
            Text(item.alt, color = Color.White, fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomStart).background(Color.Black.copy(alpha = 0.45f)).padding(6.dp))
        }
    }
}

@Composable
private fun SearchTab(
    model: NexlyViewModel,
    palette: NexlyPalette,
    draft: String,
    onDraft: (String) -> Unit,
    onReply: (String) -> Unit,
    onAuthor: (String) -> Unit,
    onThread: (String) -> Unit,
    onMedia: (MediaItem) -> Unit,
    onLink: (String) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        LaunchedEffect(Unit) { model.loadTrends() }
        if (model.trends.isNotEmpty() || model.customFeeds.isNotEmpty()) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(model.trends, key = { "t:" + it.name }) { trend ->
                    Text(trend.name, color = palette.text, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(palette.raised).bounce {
                        onDraft(trend.name)
                        model.refresh("search", trend.name.removePrefix("#"))
                    }.padding(horizontal = 12.dp, vertical = 8.dp))
                }
                items(model.customFeeds, key = { "f:" + it.id }) { feed ->
                    Text(feed.name, color = palette.accentInk, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(palette.accent).bounce {
                        onDraft(feed.query)
                        model.refresh("search", feed.query)
                    }.padding(horizontal = 12.dp, vertical = 8.dp))
                }
            }
        }
        OutlinedTextField(
            draft,
            onDraft,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text("Search X") },
            shape = RoundedCornerShape(18.dp),
            colors = fieldColors(palette),
            singleLine = true,
        )
        Button(
            onClick = { if (draft.isNotBlank()) model.refresh("search", draft) },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentInk),
            shape = RoundedCornerShape(18.dp),
        ) { Text("Search") }
        Feed(model.found, model.busy, model.foundMore, palette, model.look, model.session?.account?.id.orEmpty(), model.hidden, model.muteRules, { model.refresh("search") }, { model.refresh("search", append = true) }, onReply, onAuthor, onThread, onMedia, model::like, model::repost, model::savePost, model::hidePost, model::deletePost, onLink, Modifier.weight(1f))
    }
}

@Composable
private fun PostBody(text: String, palette: NexlyPalette, size: androidx.compose.ui.unit.TextUnit, modifier: Modifier, onLink: (String) -> Unit) {
    val annotated = buildAnnotatedString {
        var index = 0
        Regex("https://\\S+").findAll(text).forEach { match ->
            append(text.substring(index, match.range.first))
            pushStringAnnotation("url", match.value.trimEnd('.', ',', ')'))
            withStyle(SpanStyle(color = palette.accent)) { append(match.value) }
            pop()
            index = match.range.last + 1
        }
        if (index < text.length) append(text.substring(index))
    }
    ClickableText(annotated, modifier, androidx.compose.ui.text.TextStyle(color = palette.text, fontSize = size)) { offset ->
        annotated.getStringAnnotations("url", offset, offset).firstOrNull()?.let { onLink(it.item) }
    }
}

@Composable
private fun Composer(model: NexlyViewModel, palette: NexlyPalette, replyTo: String?, close: () -> Unit) {
    var text by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(18.dp).imePadding().navigationBarsPadding()) {
        Text(if (replyTo == null) "New post" else "Reply", color = palette.text, fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
        OutlinedTextField(text, { text = it }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), placeholder = { Text("What’s happening") }, colors = fieldColors(palette), minLines = 3)
        if (model.error != null) Text(model.error ?: "", color = palette.danger, modifier = Modifier.padding(top = 8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("${text.length}", color = if (text.length > 280) palette.danger else palette.muted, fontSize = 12.sp)
            Row {
                TextButton(onClick = { model.saveDraft(text) }) { Text("Draft", color = palette.muted) }
                TextButton(onClick = close) { Text("Close", color = palette.muted) }
                Button(onClick = { model.publish(text, replyTo, close) }, enabled = text.isNotBlank() && !model.busy, colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentInk)) { Text("Post") }
            }
        }
    }
}

@Composable
private fun Settings(model: NexlyViewModel, palette: NexlyPalette, close: () -> Unit) {
    val context = LocalContext.current
    val look = model.look
    var backup by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { model.refreshMe() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Settings", color = palette.text, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton(onClick = close) { Text("Done", color = palette.accent) }
        }
        Section("Account", palette)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(model.session?.account?.portrait, model.session?.account?.name ?: "", 48.dp, palette)
            Column(Modifier.padding(start = 12.dp)) {
                Text(model.session?.account?.name ?: "", color = palette.text, fontWeight = FontWeight.SemiBold)
                Text("@${model.session?.account?.handle}", color = palette.muted)
            }
        }
        if (!model.session?.account?.bio.isNullOrBlank()) Text(model.session?.account?.bio ?: "", color = palette.muted, modifier = Modifier.padding(top = 8.dp))
        model.accounts.forEach { account ->
            val current = account.id == model.session?.account?.id
            TextButton(onClick = { model.switchAccount(account.id) }) {
                Text(if (current) "@${account.handle} · current" else "Switch to @${account.handle}", color = if (current) palette.accent else palette.text)
            }
        }
        TextButton(onClick = { model.signIn { model.openAuth(context, it) } }) { Text("Add account", color = palette.accent) }
        TextButton(onClick = { model.signOut() }) { Text("Sign out", color = palette.danger) }
        Text("Direct messages stay on X. This app cannot read them.", color = palette.muted, fontSize = 12.sp)
        Section("Themes", palette)
        Text("The bar stays solid and takes its color from the theme. Expressive reads your wallpaper.", color = palette.muted, fontSize = 13.sp)
        themeChoices.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (id, label) ->
                    val preview = namedPalette(id)
                    val on = look.theme == id
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(if (on) palette.accent else palette.raised).bounce { model.updateLook(look.copy(theme = id)) }.padding(10.dp),
                    ) {
                        Box(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp)).background(preview.ink))
                        Text(label, color = if (on) palette.accentInk else palette.text, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 8.dp))
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Section("Feed", palette)
        ChoiceRow(listOf("sm", "md", "lg"), look.typeScale, palette) { model.updateLook(look.copy(typeScale = it)) }
        ChoiceRow(listOf("compact", "regular", "roomy"), look.density, palette) { model.updateLook(look.copy(density = it)) }
        TextButton(onClick = { model.updateLook(look.copy(hideStories = !look.hideStories)) }) { Text(if (look.hideStories) "Stories hidden" else "Stories shown", color = palette.text) }
        TextButton(onClick = { model.updateLook(look.copy(mediaFirst = !look.mediaFirst)) }) { Text(if (look.mediaFirst) "Media first" else "Text first", color = palette.text) }
        TextButton(onClick = { model.updateLook(look.copy(captions = !look.captions)) }) { Text(if (look.captions) "Captions on" else "Captions off", color = palette.text) }
        TextButton(onClick = { model.updateLook(look.copy(dataSaver = !look.dataSaver)) }) { Text(if (look.dataSaver) "Data saver on" else "Data saver off", color = palette.text) }
        TextButton(onClick = { model.updateLook(look.copy(gestures = !look.gestures)) }) { Text(if (look.gestures) "Swipe to save or hide" else "Swipes off", color = palette.text) }
        if (model.hidden.isNotEmpty()) TextButton(onClick = { model.clearHidden() }) { Text("Show ${model.hidden.size} hidden", color = palette.accent) }
        Section("This phone", palette)
        Text("Panel ${look.panelHz} Hz. Target ${look.fps} fps. Motion ${look.smoothness}.", color = palette.muted, fontSize = 13.sp)
        ChoiceRow(listOf("30", "60", "90", "120"), look.fps.toString(), palette) { model.updateLook(look.copy(fps = it.toInt())) }
        ChoiceRow(listOf("calm", "balanced", "fluid"), look.smoothness, palette) { model.updateLook(look.copy(smoothness = it)) }
        TextButton(onClick = { model.updateLook(look.copy(fps = nearest(look.panelHz), smoothness = if (look.panelHz >= 90) "fluid" else "balanced")) }) {
            Text("Match this phone", color = palette.accent)
        }
        Section("Lists", palette)
        TextButton(onClick = { if (!model.listsReady) model.refresh("lists") }) { Text(if (model.listsReady) "Refresh lists" else "Load your lists", color = palette.text) }
        model.lists.forEach { list ->
            TextButton(onClick = { model.openList(list); close() }) { Text(list.name, color = palette.text) }
        }
        Section("Nexly Labs", palette)
        Text("Mutes, drafts, and saved searches stay on this phone.", color = palette.muted, fontSize = 13.sp)
        var muteText by remember { mutableStateOf("") }
        var feedName by remember { mutableStateOf("") }
        var feedQuery by remember { mutableStateOf("") }
        OutlinedTextField(muteText, { muteText = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Mute a word or @handle") }, colors = fieldColors(palette), singleLine = true)
        Row {
            TextButton(onClick = { model.addMute(muteText, if (muteText.trim().startsWith("@")) "user" else "keyword"); muteText = "" }) { Text("Mute", color = palette.text) }
        }
        model.muteRules.forEach { rule ->
            TextButton(onClick = { model.removeMute(rule.id) }) { Text("Remove ${rule.pattern}", color = palette.danger) }
        }
        OutlinedTextField(feedName, { feedName = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Saved search name") }, colors = fieldColors(palette), singleLine = true)
        OutlinedTextField(feedQuery, { feedQuery = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Search query") }, colors = fieldColors(palette), singleLine = true)
        TextButton(onClick = { model.addFeed(feedName, feedQuery); feedName = ""; feedQuery = "" }) { Text("Save search", color = palette.accent) }
        model.drafts.take(6).forEach { item ->
            TextButton(onClick = { model.deleteDraft(item.id) }) { Text("Draft · ${item.text.take(48)}", color = palette.text) }
        }
        Section("Downloads", palette)
        Text("Photos save at 1x, 2x, or 3x. Streams that are not a direct file stay where they are.", color = palette.muted, fontSize = 13.sp)
        ChoiceRow(listOf("jpeg", "png", "webp"), look.imageFormat, palette) { model.updateLook(look.copy(imageFormat = it)) }
        if (model.downloads.isEmpty()) Text("Nothing saved yet.", color = palette.muted, fontSize = 13.sp)
        model.downloads.take(10).forEach { job ->
            Text("${job.title} · ${job.scale}x ${job.format} · ${job.status}", color = palette.text, fontSize = 14.sp)
            if (job.detail.isNotBlank()) Text(job.detail, color = palette.muted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
        }
        Section("Backup", palette)
        TextButton(onClick = {
            val text = model.exportLook()
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Nexly", text))
            backup = text
        }) { Text("Copy settings", color = palette.accent) }
        OutlinedTextField(backup, { backup = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Paste a backup") }, colors = fieldColors(palette))
        TextButton(onClick = { if (backup.isNotBlank()) model.importLook(backup) }) { Text("Restore", color = palette.text) }
        Text("Nexly 1.6.0", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 18.dp))
    }
}

@Composable
private fun ProfileSheet(model: NexlyViewModel, palette: NexlyPalette, onReply: (String) -> Unit, onThread: (String) -> Unit, onMedia: (MediaItem) -> Unit) {
    val context = LocalContext.current
    val account = model.profile
    var people by remember { mutableStateOf("posts") }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
            TextButton(onClick = { model.closeProfile() }) { Text("Back", color = palette.accent) }
            Text(account?.name ?: "Profile", color = palette.text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        }
        if (account == null && model.busy) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = palette.accent) }
            return
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            Box(Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(22.dp)).background(palette.raised))
            Avatar(account?.portrait, account?.name ?: "", 72.dp, palette, Modifier.offset(x = 16.dp, y = (-36).dp))
            Text(account?.name ?: "", color = palette.text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            Text("@${account?.handle ?: ""}", color = palette.muted)
            if (!account?.bio.isNullOrBlank()) Text(account?.bio ?: "", color = palette.text, modifier = Modifier.padding(top = 8.dp))
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("posts", "following", "followers").forEach { id ->
                    val on = people == id
                    Text(
                        when (id) {
                            "following" -> "${compact(account?.following ?: 0)} following"
                            "followers" -> "${compact(account?.followers ?: 0)} followers"
                            else -> "Posts"
                        },
                        color = if (on) palette.accentInk else palette.text,
                        fontSize = 13.sp,
                        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) palette.accent else palette.raised).bounce {
                            people = id
                            if (id != "posts") model.loadPeople(id)
                        }.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            if (account != null && account.id != model.session?.account?.id) {
                Button(
                    onClick = { model.follow(account) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentInk),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) { Text(if (account.youFollow) "Following" else "Follow") }
            }
        }
        if (people == "posts") {
            Feed(model.profilePosts, model.busy, model.profileMore, palette, model.look, model.session?.account?.id.orEmpty(), model.hidden, model.muteRules, { model.profileId?.let { model.refresh("profile", listId = it) } }, { model.profileId?.let { model.refresh("profile", listId = it, append = true) } }, onReply, { model.openProfile(it) }, onThread, onMedia, model::like, model::repost, model::savePost, model::hidePost, model::deletePost, { model.openLink(context, it) }, Modifier.weight(1f))
        } else {
            val rows = if (people == "following") model.following else model.followers
            if (model.busy && rows.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = palette.accent) }
            } else if (rows.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                    Text("No $people yet. If this stays empty, X has no API credit left.", color = palette.muted)
                }
            } else {
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(rows, key = { it.id }) { person ->
                        Row(Modifier.fillMaxWidth().bounce { model.openProfile(person.id) }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(person.portrait, person.name, 42.dp, palette)
                            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                                Text(person.name, color = palette.text, fontWeight = FontWeight.SemiBold)
                                Text("@${person.handle}", color = palette.muted, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThreadSheet(model: NexlyViewModel, palette: NexlyPalette, onReply: (String) -> Unit, onAuthor: (String) -> Unit, onMedia: (MediaItem) -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
            TextButton(onClick = { model.closeThread() }) { Text("Back", color = palette.accent) }
            Text("Thread", color = palette.text, fontWeight = FontWeight.SemiBold)
        }
        Feed(model.thread, model.busy, false, palette, model.look, model.session?.account?.id.orEmpty(), model.hidden, model.muteRules, { model.threadId?.let { model.refresh("thread", listId = it) } }, {}, onReply, onAuthor, {}, onMedia, model::like, model::repost, model::savePost, model::hidePost, model::deletePost, { model.openLink(context, it) }, Modifier.weight(1f))
    }
}

@Composable
private fun ListSheet(model: NexlyViewModel, palette: NexlyPalette, onReply: (String) -> Unit, onAuthor: (String) -> Unit, onThread: (String) -> Unit, onMedia: (MediaItem) -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
            TextButton(onClick = { model.closeList() }) { Text("Back", color = palette.accent) }
            Text(model.listTitle, color = palette.text, fontWeight = FontWeight.SemiBold)
        }
        Feed(model.listPosts, model.busy, model.listMore, palette, model.look, model.session?.account?.id.orEmpty(), model.hidden, model.muteRules, { model.listId?.let { model.refresh("list", listId = it) } }, { model.listId?.let { model.refresh("list", listId = it, append = true) } }, onReply, onAuthor, onThread, onMedia, model::like, model::repost, model::savePost, model::hidePost, model::deletePost, { model.openLink(context, it) }, Modifier.weight(1f))
    }
}

@Composable
private fun MediaViewer(item: MediaItem, palette: NexlyPalette, format: String, onSave: (Int, String) -> Unit, close: () -> Unit) {
    val context = LocalContext.current
    val video = item.type == "video" || item.type == "animated_gif"
    var scale by remember { mutableStateOf(0.86f) }
    val shown by animateFloatAsState(scale, springy, label = "viewer")
    LaunchedEffect(item.url) { scale = 1f }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.96f)).graphicsLayer { scaleX = shown; scaleY = shown }) {
        if (video) {
            val view = remember { VideoView(context) }
            DisposableEffect(item.url) {
                view.setVideoURI(Uri.parse(item.url))
                view.setOnPreparedListener { it.isLooping = true; view.start() }
                onDispose { view.stopPlayback() }
            }
            AndroidView(factory = { view }, modifier = Modifier.align(Alignment.Center).fillMaxSize().padding(bottom = 96.dp))
        } else {
            AsyncImage(item.url, null, Modifier.align(Alignment.Center).fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(18.dp)), contentScale = ContentScale.Fit)
        }
        Row(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)) {
            IconButton(onClick = close) { Icon(Icons.Filled.Close, "Close", tint = Color.White) }
        }
        var pick by remember { mutableIntStateOf(1) }
        var chosen by remember { mutableStateOf(format) }
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp).clip(RoundedCornerShape(22.dp)).background(palette.surface).padding(16.dp),
        ) {
            Text(if (video) "Download video" else "Download photo", color = palette.text, fontWeight = FontWeight.SemiBold)
            Text(if (video) "Saves the original stream." else "Pick a scale and format, then download.", color = palette.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                listOf(1, 2, 3).forEach { step ->
                    if (!video || step == 1) {
                        val on = pick == step
                        Text("${step}x", color = if (on) palette.accentInk else palette.text, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) palette.accent else palette.raised).bounce { pick = step }.padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                }
            }
            if (!video) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    listOf("jpeg", "png", "webp").forEach { kind ->
                        val on = chosen == kind
                        Text(kind, color = if (on) palette.accentInk else palette.text, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) palette.accent else palette.raised).bounce { chosen = kind }.padding(horizontal = 12.dp, vertical = 8.dp))
                    }
                }
            }
            Button(
                onClick = { onSave(pick, chosen); close() },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentInk),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                shape = RoundedCornerShape(18.dp),
            ) { Text("Download") }
        }
    }
}

@Composable
private fun Sheet(open: Boolean, palette: NexlyPalette, content: @Composable () -> Unit) {
    AnimatedVisibility(open, enter = slideInVertically(slide) { it } + fadeIn(), exit = slideOutVertically(slide) { it } + fadeOut()) {
        Box(Modifier.fillMaxSize().background(palette.ink.copy(alpha = 0.98f))) { content() }
    }
}

@Composable
private fun CapsuleNav(current: String, look: Look, palette: NexlyPalette, onPick: (String) -> Unit, modifier: Modifier) {
    val index = tabs.indexOf(current).coerceAtLeast(0)
    val stiffness = when (look.smoothness) {
        "calm" -> Spring.StiffnessLow
        "fluid" -> Spring.StiffnessMedium
        else -> Spring.StiffnessMediumLow
    }
    val shift by animateFloatAsState(index.toFloat(), spring(Spring.DampingRatioMediumBouncy, stiffness), label = "lens")
    var width by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val fill = palette.surface
    Box(modifier.navigationBarsPadding().padding(bottom = 14.dp, start = 18.dp, end = 18.dp)) {
        Box(
            Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(32.dp)).background(fill).border(1.dp, palette.line, RoundedCornerShape(32.dp)).onSizeChanged { width = it.width },
        ) {
            val inset = with(density) { 4.dp.toPx() }
            val slot = if (width == 0) 0f else (width - inset * 2) / tabs.size
            Box(
                Modifier
                    .offset { IntOffset((inset + shift * slot).roundToInt(), inset.roundToInt()) }
                    .width(with(density) { slot.toDp() })
                    .height(56.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(palette.accent),
            )
            Row(Modifier.fillMaxSize()) {
                tabs.forEach { tab ->
                    val on = tab == current
                    val pop by animateFloatAsState(if (on) 1.12f else 1f, springy, label = tab)
                    Box(Modifier.weight(1f).fillMaxSize().graphicsLayer { scaleX = pop; scaleY = pop }.bounce { onPick(tab) }, contentAlignment = Alignment.Center) {
                        Icon(icons.getValue(tab), tab, tint = if (on) palette.accentInk else palette.muted, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun Avatar(url: String?, label: String, size: androidx.compose.ui.unit.Dp, palette: NexlyPalette, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(palette.raised), contentAlignment = Alignment.Center) {
        Text(label.firstOrNull()?.uppercase() ?: "·", color = palette.text, fontWeight = FontWeight.SemiBold)
        if (!url.isNullOrBlank()) AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun Section(title: String, palette: NexlyPalette) {
    Text(title, color = palette.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 22.dp, bottom = 6.dp))
}

@Composable
private fun ChoiceRow(values: List<String>, current: String, palette: NexlyPalette, onPick: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { value ->
            val on = value == current
            Text(
                value,
                color = if (on) palette.accentInk else palette.text,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) palette.accent else palette.raised).bounce { onPick(value) }.padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun fieldColors(palette: NexlyPalette) = OutlinedTextFieldDefaults.colors(
    focusedTextColor = palette.text,
    unfocusedTextColor = palette.text,
    cursorColor = palette.accent,
    focusedBorderColor = palette.accent,
    unfocusedBorderColor = palette.line,
    focusedPlaceholderColor = palette.muted,
    unfocusedPlaceholderColor = palette.muted,
)

@Composable
private fun Modifier.bounce(onClick: () -> Unit): Modifier {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, springy, label = "press")
    return this.graphicsLayer { scaleX = scale; scaleY = scale }.pointerInput(onClick) {
        detectTapGestures(onPress = {
            pressed = true
            val released = tryAwaitRelease()
            pressed = false
            if (released) onClick()
        })
    }
}

private fun title(tab: String) = when (tab) {
    "search" -> "Discover"
    "media" -> "Media"
    "alerts" -> "Alerts"
    "saved" -> "Saved"
    else -> "Home"
}

private fun nearest(hz: Int) = when {
    hz >= 110 -> 120
    hz >= 80 -> 90
    hz >= 45 -> 60
    else -> 30
}

private fun compact(n: Int) = when {
    n >= 1_000_000 -> "${n / 1_000_000}m"
    n >= 1_000 -> "${n / 1_000}k"
    else -> n.toString()
}

private fun relTime(iso: String): String {
    if (iso.isBlank()) return ""
    return try {
        val seconds = java.time.Duration.between(java.time.Instant.parse(iso), java.time.Instant.now()).seconds
        when {
            seconds < 60 -> "now"
            seconds < 3600 -> "${seconds / 60}m"
            seconds < 86400 -> "${seconds / 3600}h"
            seconds < 86400 * 7 -> "${seconds / 86400}d"
            else -> iso.take(10)
        }
    } catch (_: Exception) {
        ""
    }
}

private fun matchesMute(post: Post, rule: MuteRule): Boolean {
    val pattern = rule.pattern.trim()
    if (pattern.isEmpty()) return false
    val handle = pattern.removePrefix("@")
    return if (rule.kind == "user" || pattern.startsWith("@")) post.authorHandle.equals(handle, true)
    else post.text.contains(pattern, true) || post.authorHandle.contains(handle, true)
}

package app.nexly.client.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.lazy.LazyRow as LazyRowAlias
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import app.nexly.client.data.Post
import app.nexly.client.panelHz
import app.nexly.client.isLowRam
import app.nexly.client.theme.NexlyPalette
import app.nexly.client.theme.namedPalette
import app.nexly.client.theme.rememberPalette
import app.nexly.client.theme.themeChoices
import coil.compose.AsyncImage
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val tabs = listOf("home", "search", "trends", "media", "alerts", "saved")
private val icons = mapOf(
    "home" to Icons.Filled.Home,
    "search" to Icons.Filled.Search,
    "trends" to Icons.Filled.Whatshot,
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
    val palette = rememberPalette(model.look.theme, model.look.accent)
    LaunchedEffect(Unit) { model.noteDevice(panelHz(context), isLowRam(context)) }
    LaunchedEffect(model.look.fps) { (context as? Activity)?.let { applyFps(it, model.look.fps) } }
    val session = model.session
    if (session == null) {
        Welcome(model, palette)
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
    var quoteOf by remember { mutableStateOf<Post?>(null) }
    var downloadItem by remember { mutableStateOf<MediaItem?>(null) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(model.toast) {
        val message = model.toast ?: return@LaunchedEffect
        model.consumeToast()
        snackbar.showSnackbar(message)
    }
    val mine = session.account.id
    val openLink: (String) -> Unit = { model.openLink(context, it) }
    LaunchedEffect(tab) {
        model.dismissError()
        when (tab) {
            "alerts" -> if (!model.alertsReady) model.refresh("alerts")
            "saved" -> if (!model.savedReady) model.refresh("saved")
            "home", "media" -> if (model.home.isEmpty() || model.offline) model.refresh("home")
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
    CompositionLocalProvider(
        LocalMotion provides motionFor(model.look),
        LocalDownload provides { downloadItem = it },
        LocalQuote provides { quoteOf = it; replyTo = null; composing = true },
        LocalShare provides { sharePostImage(context, model, it, palette) },
        LocalMuted provides { model.isMuted(it) },
        LocalHaptics provides model.look.haptics,
    ) {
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
            if (model.error != null && (tab == "alerts" || tab == "search")) {
                Text(
                    if (tab == "alerts") "Mentions could not load. X rotated the search endpoint. Saved and Home are unaffected." else (model.error ?: ""),
                    color = if (tab == "alerts") palette.muted else palette.danger,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).bounce { model.dismissError() },
                    fontSize = 13.sp,
                )
            }
            if (!model.usingWeb && model.session != null) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(palette.surface).border(1.dp, palette.line, RoundedCornerShape(24.dp)).padding(16.dp)) {
                    Text("This account is on the official API. Feeds stay empty without credits.", color = palette.text, fontSize = 13.sp)
                    TextButton(onClick = { model.signOut() }) { Text("Sign out and use free web sign-in", color = palette.accent) }
                }
            }
            if (model.offline) {
                Text("Offline · showing your last Home timeline", color = palette.accentInk, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp).clip(RoundedCornerShape(10.dp)).background(palette.accent).padding(horizontal = 10.dp, vertical = 4.dp))
            }
            HorizontalPager(pager, Modifier.weight(1f).fillMaxSize(), userScrollEnabled = !overlay) { page ->
                when (tabs[page]) {
                    "trends" -> TrendsTab(model, palette) { q ->
                        draft = q
                        model.refresh("search", q)
                        scope.launch { pager.animateScrollToPage(tabs.indexOf("search")) }
                    }
                    "search" -> SearchTab(model, palette, draft, { draft = it }, { replyTo = it; composing = true }, { model.openProfile(it) }, { model.openThread(it) }, { viewer = it }, openLink)
                    "media" -> Feed(model.home.filter { it.media.isNotEmpty() }, model.busy, model.homeMore, palette, model.look, mine, model.hidden, { model.refresh("home") }, { model.refresh("home", append = true) }, { replyTo = it; composing = true }, { model.openProfile(it) }, { model.openThread(it) }, { viewer = it }, model::like, model::repost, model::savePost, model::hidePost, model::deletePost, openLink)
                    "alerts" -> Column(Modifier.fillMaxSize()) {
                        Text("Notifications. Mentions, replies, and everything that tags you. Direct messages stay on X.", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("mentions" to "Mentions", "replies" to "Replies", "all" to "All").forEach { (id, label) ->
                                item {
                                    val on = model.alertsKind == id
                                    Text(label, color = if (on) palette.accentInk else palette.text, modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(if (on) palette.accent else palette.raised).bounce { model.pickAlertsKind(id) }.padding(horizontal = 12.dp, vertical = 6.dp))
                                }
                            }
                        }
                        if (model.alerts.isEmpty() && model.alertsReady && !model.busy) {
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text("Nothing here yet. Pull to refresh, or sign in with the free web path.", color = palette.muted)
                            }
                        } else {
                            Feed(model.alerts, model.busy, model.alertsMore, palette, model.look, mine, model.hidden, { model.refresh("alerts") }, { model.refresh("alerts", append = true) }, { replyTo = it; composing = true }, { model.openProfile(it) }, { model.openThread(it) }, { viewer = it }, model::like, model::repost, model::savePost, model::hidePost, model::deletePost, openLink, Modifier.weight(1f))
                        }
                    }
                    "saved" -> Feed(if (model.look.saveTarget == "x") model.saved else (model.localSaves + model.saved).distinctBy { it.id }, model.busy, model.savedMore, palette, model.look, mine, model.hidden, { model.refresh("saved") }, { model.refresh("saved", append = true) }, { replyTo = it; composing = true }, { model.openProfile(it) }, { model.openThread(it) }, { viewer = it }, model::like, model::repost, model::savePost, model::hidePost, model::deletePost, openLink)
                    else -> Column(Modifier.fillMaxSize()) {
                        val feed = model.activeFeed
                        LazyRowAlias(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item { HomeChip("Following", feed == null && !model.forYou, palette) { model.setHomeMode(false) } }
                            item { HomeChip("For You", feed == null && model.forYou, palette) { model.setHomeMode(true) } }
                            items(model.feeds, key = { it.id }) { custom -> HomeChip(custom.name, feed?.id == custom.id, palette) { model.openFeed(custom) } }
                        }
                        if (feed == null && model.forYou && !model.usingWeb) Text("For You needs web sign-in. The official API only gives the Following timeline.", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                        if (feed != null) {
                            Feed(model.feedPosts, model.busy, model.feedMore, palette, model.look, mine, model.hidden, { model.openFeed(feed) }, { model.refresh("feed", feed.query, append = true) }, { replyTo = it; composing = true }, { model.openProfile(it) }, { model.openThread(it) }, { viewer = it }, model::like, model::repost, model::savePost, model::hidePost, model::deletePost, openLink, Modifier.weight(1f))
                        } else {
                        if (!model.look.hideStories) Stories(model.home, palette) { model.openProfile(it) }
                        Feed(model.home, model.busy, model.homeMore, palette, model.look, mine, model.hidden, { model.refresh("home") }, { model.refresh("home", append = true) }, { replyTo = it; composing = true }, { model.openProfile(it) }, { model.openThread(it) }, { viewer = it }, model::like, model::repost, model::savePost, model::hidePost, model::deletePost, openLink, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 92.dp))
        CapsuleNav(tab, model.look, palette, { scope.launch { pager.animateScrollToPage(tabs.indexOf(it)) } }, Modifier.align(Alignment.BottomCenter))
        Sheet(composing, palette) { Composer(model, palette, replyTo, quoteOf) { composing = false; quoteOf = null } }
        Sheet(settings, palette) { Settings(model, palette) { settings = false } }
        Sheet(model.profileId != null, palette) { ProfileSheet(model, palette, { replyTo = it; composing = true }, { model.openThread(it) }, { viewer = it }) }
        Sheet(model.threadId != null, palette) { ThreadSheet(model, palette, { replyTo = it; composing = true }, { model.openProfile(it) }, { viewer = it }) }
        Sheet(model.listId != null, palette) { ListSheet(model, palette, { replyTo = it; composing = true }, { model.openProfile(it) }, { model.openThread(it) }, { viewer = it }) }
        viewer?.let { item ->
            MediaViewer(item, palette, model.look, { downloadItem = item }) { viewer = null }
        }
        downloadItem?.let { item ->
            DownloadSheet(item, palette, model.look.imageFormat, model.look.imageSize, { size, format, variant -> model.download(item, size, format, variant) }) { downloadItem = null }
        }
    }
    }
}

@Composable
private fun HomeChip(label: String, on: Boolean, palette: NexlyPalette, onClick: () -> Unit) {
    Text(
        label,
        color = if (on) palette.accentInk else palette.text,
        fontSize = 13.sp,
        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(if (on) palette.accent else palette.surface).border(1.dp, if (on) palette.accent else palette.line, RoundedCornerShape(999.dp)).bounce(onClick).padding(horizontal = 14.dp, vertical = 7.dp),
    )
}

@Composable
private fun Welcome(model: NexlyViewModel, palette: NexlyPalette) {
    val context = LocalContext.current
    var cookieLogin by remember { mutableStateOf(false) }
    if (cookieLogin) {
        BackHandler { cookieLogin = false }
        CookieLoginScreen(palette, { cookies -> cookieLogin = false; model.webSignIn(cookies) }) { cookieLogin = false }
        return
    }
    val motion = motionFor(model.look)
    val scale = remember { Animatable(0.72f) }
    val fade = remember { Animatable(0f) }
    val lift = remember { Animatable(60f) }
    LaunchedEffect(Unit) {
        launch { scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
        launch { lift.animateTo(0f, motion.spec()) }
        fade.animateTo(1f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow))
    }
    Box(Modifier.fillMaxSize().background(palette.ink)) {
        WaveBackdrop(palette.accent, palette.ink, calm = model.look.lowRam, modifier = Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(28.dp).graphicsLayer { alpha = fade.value; translationY = lift.value },
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.size(84.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value }.clip(RoundedCornerShape(26.dp)).background(palette.surface).border(1.dp, palette.line, RoundedCornerShape(26.dp)),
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
                onClick = { model.dismissError(); cookieLogin = true },
                enabled = !model.busy,
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentInk),
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(27.dp),
            ) { Text(if (model.busy) "Signing in" else "Sign in with X", fontWeight = FontWeight.SemiBold) }
            Text("Signs in on x.com and uses X's free web endpoints. No API credits needed.", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
            TextButton(onClick = { model.signIn { model.openAuth(context, it) } }, enabled = !model.busy, modifier = Modifier.padding(top = 6.dp)) {
                Text("Use the official X API (OAuth) instead", color = palette.text)
            }
            Text("Nexly never sees your password. The web path is unofficial; X may rate-limit or lock accounts that use it.", color = palette.muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun Header(tab: String, handle: String, portrait: String?, palette: NexlyPalette, busy: Boolean, onProfile: () -> Unit, onRefresh: () -> Unit, onSettings: () -> Unit, onCompose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(portrait, handle, 40.dp, palette, Modifier.bounce(onProfile))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(title(tab), color = palette.text, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp)
            Text("@$handle", color = palette.muted, fontSize = 13.sp)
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
    val muted = LocalMuted.current
    val rows = posts.filter { it.id !in hidden && !muted(it) }
    val gap = when (look.density) {
        "compact" -> 4.dp
        "roomy" -> 16.dp
        else -> 10.dp
    }
    PullToRefreshBox(isRefreshing = busy && rows.isNotEmpty(), onRefresh = onRefresh, modifier = modifier.fillMaxWidth()) {
        if (busy && rows.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = palette.accent) }
        } else if (rows.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(bottom = 120.dp, start = 24.dp, end = 24.dp), contentAlignment = Alignment.Center) {
                Column(Modifier.clip(RoundedCornerShape(24.dp)).background(palette.surface).border(1.dp, palette.line, RoundedCornerShape(24.dp)).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (posts.isEmpty()) "Nothing here yet" else "Hidden posts are in Settings", color = palette.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (posts.isEmpty()) "Pull to refresh. Use free web sign-in if this account is on the official API." else "Unhide them from Settings.",
                        color = palette.muted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 6.dp),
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
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .enter(post.id)
                .offset { IntOffset(shift.value.roundToInt(), 0) }
                .clip(RoundedCornerShape(24.dp))
                .background(palette.surface)
                .border(1.dp, palette.line, RoundedCornerShape(24.dp))
                .padding(horizontal = 16.dp, vertical = gap)
                .then(if (look.doubleTapLike) Modifier.pointerInput(post.id, post.liked) { detectTapGestures(onDoubleTap = { if (!post.liked) onLike(post) }) } else Modifier)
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
                Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(24.dp)).border(1.dp, palette.line, RoundedCornerShape(24.dp)).padding(14.dp)) {
                    if (post.quoteHandle.isNotBlank()) Text("@${post.quoteHandle}", color = palette.muted, fontSize = 12.sp)
                    Text(post.quoteText, color = palette.text, fontSize = 14.sp)
                }
            }
            val quote = LocalQuote.current
            val share = LocalShare.current
            val counts = look.actionBar == "full"
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Action(Icons.Filled.Edit, if (counts) post.replies else 0, palette.muted, palette) { onReply(post.id) }
                if (look.actionBar != "minimal") Action(Icons.Filled.Repeat, if (counts) post.reposts else 0, if (post.reposted) palette.accent else palette.muted, palette) { onRepost(post) }
                LikeAction(post.liked, if (counts) post.likes else 0, palette) { onLike(post) }
                if (look.actionBar != "minimal") {
                    Action(Icons.Filled.Bookmark, 0, if (post.saved) palette.accent else palette.muted, palette) { onSave(post) }
                    Action(Icons.Filled.FormatQuote, 0, palette.muted, palette) { quote(post) }
                    Action(Icons.Filled.Share, 0, palette.muted, palette) { share(post) }
                }
                if (post.authorId == mine && mine.isNotBlank()) {
                    Text("Delete", color = palette.danger, fontSize = 12.sp, modifier = Modifier.bounce { onDelete(post) })
                }
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
}

@Composable
private fun LikeAction(liked: Boolean, count: Int, palette: NexlyPalette, onClick: () -> Unit) {
    var pops by remember { mutableIntStateOf(0) }
    val beat by animateFloatAsState(if (pops % 2 == 1) 1.35f else 1f, LocalMotion.current.spec(), label = "like", finishedListener = { if (pops % 2 == 1) pops++ })
    val buzz = LocalHapticFeedback.current
    val haptics = LocalHaptics.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.bounce { if (haptics) buzz.performHapticFeedback(HapticFeedbackType.LongPress); if (!liked) pops++; onClick() }.padding(end = 14.dp)) {
        Icon(Icons.Filled.Favorite, null, tint = if (liked) palette.accent else palette.muted, modifier = Modifier.size(18.dp).graphicsLayer { scaleX = beat; scaleY = beat })
        if (count > 0) Text(compact(count), color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun Action(icon: ImageVector, count: Int, tint: Color, palette: NexlyPalette, onClick: () -> Unit) {
    val buzz = LocalHapticFeedback.current
    val haptics = LocalHaptics.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.bounce { if (haptics) buzz.performHapticFeedback(HapticFeedbackType.LongPress); onClick() }.padding(end = 14.dp)) {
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
    if (look.mediaGrid == "carousel") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(media, key = { it.url }) { item -> Thumb(item, palette, look, Modifier.width(260.dp).height(220.dp), onOpen) }
        }
        return
    }
    if (look.mediaGrid == "stack") {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            media.forEach { item -> Thumb(item, palette, look, Modifier.fillMaxWidth().height(220.dp), onOpen) }
        }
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
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(palette.raised).bounce { onOpen(item) }) {
        if (look.dataSaver || still == null) {
            Text(if (item.type == "photo") "Photo" else "Video", color = palette.muted, modifier = Modifier.align(Alignment.Center))
        } else {
            AsyncImage(still, item.alt.ifBlank { null }, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        if (item.type != "photo") Icon(Icons.Filled.PlayArrow, "Play", tint = Color.White, modifier = Modifier.align(Alignment.Center).size(36.dp))
        val download = LocalDownload.current
        Box(
            Modifier.align(Alignment.TopEnd).padding(8.dp).size(32.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)).bounce { download(item) },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Download, "Download", tint = Color.White, modifier = Modifier.size(18.dp)) }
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
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Latest", "Top", "People", "Media").forEach { filter ->
                item {
                    val on = model.searchFilter == filter
                    Text(filter, color = if (on) palette.accentInk else palette.text, modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(if (on) palette.accent else palette.raised).bounce { model.pickSearchFilter(filter) }.padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
        }
        Feed(model.found, model.busy, model.foundMore, palette, model.look, model.session?.account?.id.orEmpty(), model.hidden, { model.refresh("search") }, { model.refresh("search", append = true) }, onReply, onAuthor, onThread, onMedia, model::like, model::repost, model::savePost, model::hidePost, model::deletePost, onLink, Modifier.weight(1f))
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
private fun Composer(model: NexlyViewModel, palette: NexlyPalette, replyTo: String?, quoteOf: Post?, close: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var draftId by remember { mutableStateOf<String?>(null) }
    var image by remember { mutableStateOf<ByteArray?>(null) }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        image = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    }
    val title = when {
        quoteOf != null -> "Quote post"
        replyTo != null -> "Reply"
        else -> "New post"
    }
    val leave = {
        if (text.isNotBlank()) {
            draftId = model.saveDraft(text, replyTo, quoteOf?.id, draftId)
            model.say("Saved to drafts")
        }
        text = ""
        draftId = null
        close()
    }
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(18.dp).imePadding().navigationBarsPadding()) {
        Text(title, color = palette.text, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, letterSpacing = (-0.4).sp)
        OutlinedTextField(text, { text = it }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), placeholder = { Text(if (quoteOf != null) "Add a comment" else "What’s happening") }, colors = fieldColors(palette), minLines = 3)
        if (image != null) {
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Photo attached", color = palette.accent, fontSize = 13.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { image = null }) { Text("Remove", color = palette.danger) }
            }
        }
        if (quoteOf != null) {
            Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(24.dp)).border(1.dp, palette.line, RoundedCornerShape(24.dp)).padding(14.dp)) {
                Text("${quoteOf.authorName} @${quoteOf.authorHandle}", color = palette.muted, fontSize = 12.sp)
                Text(quoteOf.text, color = palette.text, fontSize = 14.sp, maxLines = 4)
            }
        }
        if (model.error != null) Text(model.error ?: "", color = palette.danger, modifier = Modifier.padding(top = 8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("${text.length}/280", color = if (text.length > 280) palette.danger else palette.muted, fontSize = 12.sp)
            Row {
                TextButton(onClick = { picker.launch("image/*") }) { Text("Photo", color = palette.accent) }
                TextButton(onClick = leave) { Text(if (text.isBlank()) "Close" else "Save draft", color = palette.muted) }
                Button(
                    onClick = {
                        val id = draftId
                        model.publish(text, replyTo, quoteOf?.id, id, image) { text = ""; draftId = null; image = null; close() }
                    },
                    enabled = (text.isNotBlank() || image != null) && !model.busy,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentInk),
                    shape = RoundedCornerShape(16.dp),
                ) { Text("Post") }
            }
        }
        if (model.drafts.isNotEmpty() && text.isBlank()) {
            Text("Drafts", color = palette.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
            model.drafts.take(8).forEach { draft ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(999.dp)).background(palette.raised).bounce { text = draft.text; draftId = draft.id }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(draft.text, color = palette.text, fontSize = 14.sp, maxLines = 2, modifier = Modifier.weight(1f))
                    TextButton(onClick = { model.deleteDraft(draft.id) }) { Text("Delete", color = palette.danger, fontSize = 12.sp) }
                }
            }
        }
    }
}

@Composable
private fun Settings(model: NexlyViewModel, palette: NexlyPalette, close: () -> Unit) {
    val context = LocalContext.current
    val look = model.look
    var backup by remember { mutableStateOf("") }
    var section by remember { mutableStateOf("home") }
    var addWeb by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { model.refreshMe() }
    val title = when (section) {
        "account" -> "Account"
        "look" -> "Appearance"
        "labs" -> "Labs"
        "feeds" -> "Feeds"
        "mutes" -> "Mutes"
        "downloads" -> "Downloads"
        "backup" -> "Backup"
        else -> "Settings"
    }
    Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (section == "home") {
                Text("Settings", color = palette.text, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 8.dp))
                TextButton(onClick = close) { Text("Done", color = palette.accent) }
            } else {
                TextButton(onClick = { section = "home" }) { Text("‹ Settings", color = palette.accent) }
                Text(title, color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (section == "home") {
                SettingsSectionLabel("Account", palette)
                SettingsCard(palette) {
                    SettingsNavRow("Account", model.session?.account?.handle?.let { "@$it" } ?: "Signed in", "◎", palette) { section = "account" }
                }
                SettingsSectionLabel("Look & feel", palette)
                SettingsCard(palette) {
                    SettingsNavRow("Appearance", "Theme, density, motion", "◆", palette) { section = "look" }
                    Spacer(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
                    SettingsNavRow("Labs", "Mods and tweaks", "✦", palette) { section = "labs" }
                }
                SettingsSectionLabel("Content", palette)
                SettingsCard(palette) {
                    SettingsNavRow("Feeds", "Custom home chips", "☰", palette) { section = "feeds" }
                    Spacer(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
                    SettingsNavRow("Mutes", "Words, handles, rules", "⊘", palette) { section = "mutes" }
                    Spacer(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
                    SettingsNavRow("Downloads", "Format and saved media", "↓", palette) { section = "downloads" }
                }
                SettingsSectionLabel("Data", palette)
                SettingsCard(palette) {
                    SettingsNavRow("Backup", "Export and restore", "⧉", palette) { section = "backup" }
                    Spacer(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
                    SettingsNavRow("Check for updates", model.updateNote ?: "Look for a newer build", "↻", palette) { model.checkUpdate() }
                }
                Text("Nexly 1.7.10", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp))
            } else when (section) {
                "account" -> {
                    SettingsCard(palette) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(model.session?.account?.portrait, model.session?.account?.name ?: "", 56.dp, palette)
                            Column(Modifier.padding(start = 14.dp).weight(1f)) {
                                Text(model.session?.account?.name ?: "", color = palette.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                                Text("@${model.session?.account?.handle}", color = palette.muted, fontSize = 14.sp)
                            }
                        }
                        if (!model.session?.account?.bio.isNullOrBlank()) {
                            Text(
                                model.session?.account?.bio ?: "",
                                color = palette.text,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            )
                        }
                    }
                    SettingsSectionLabel("Accounts", palette)
                    SettingsCard(palette) {
                        model.accounts.forEachIndexed { index, account ->
                            val current = account.id == model.session?.account?.id
                            Row(
                                Modifier.fillMaxWidth().bounce { model.switchAccount(account.id) }.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Avatar(account.portrait, account.name, 36.dp, palette)
                                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                                    Text(account.name, color = palette.text, fontWeight = FontWeight.Medium)
                                    Text("@${account.handle}", color = palette.muted, fontSize = 13.sp)
                                }
                                if (current) Text("Current", color = palette.accent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            }
                            if (index < model.accounts.lastIndex) SettingsDivider(palette)
                        }
                    }
                    SettingsSectionLabel("Add", palette)
                    SettingsCard(palette) {
                        SettingsNavRow("Web sign-in", "Free GraphQL path", "+", palette) { addWeb = true }
                        SettingsDivider(palette)
                        SettingsNavRow("Official OAuth", "Needs API credits", "🔑", palette) { model.signIn { model.openAuth(context, it) } }
                    }
                    Text(
                        if (model.usingWeb) "This account uses the free web GraphQL path." else "This account uses the official API. Add web sign-in to avoid API credits.",
                        color = palette.muted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    TextButton(onClick = { model.signOut() }) { Text("Sign out", color = palette.danger) }
                    Text("Direct messages stay on X. This app cannot read them.", color = palette.muted, fontSize = 12.sp)
                }
                "look" -> {
                    Text("The bar stays solid and takes its color from the theme. Expressive reads your wallpaper.", color = palette.muted, fontSize = 13.sp)
                    themeChoices.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { (id, label) ->
                                val preview = namedPalette(id)
                                val on = look.theme == id
                                Column(
                                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(if (on) palette.accent else palette.raised).bounce { model.updateLook(look.copy(theme = id)) }.padding(10.dp),
                                ) {
                                    Box(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(999.dp)).background(preview.ink))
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
                }
                "labs" -> LabsPanel(model, palette)
                "feeds" -> FeedsPanel(model, palette)
                "mutes" -> MutesPanel(model, palette)
                "downloads" -> {
                    Text("Photos and videos save from the media viewer. Defaults apply to the download sheet.", color = palette.muted, fontSize = 13.sp)
                    SettingsSectionLabel("Defaults", palette)
                    SettingsCard(palette) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Photo format", color = palette.muted, fontSize = 12.sp)
                            ChoiceRow(listOf("jpg", "png", "webp"), look.imageFormat, palette) { model.updateLook(look.copy(imageFormat = it)) }
                            Text("Photo size", color = palette.muted, fontSize = 12.sp)
                            ChoiceRow(listOf("upscale", "original", "large", "medium", "small"), look.imageSize, palette) { model.updateLook(look.copy(imageSize = it)) }
                            Text("Video quality", color = palette.muted, fontSize = 12.sp)
                            ChoiceRow(listOf("best", "medium", "low"), look.videoQuality, palette) { model.updateLook(look.copy(videoQuality = it)) }
                        }
                    }
                    SettingsSectionLabel("Recent", palette)
                    if (model.downloads.isEmpty()) {
                        SettingsCard(palette) {
                            Text("Nothing saved yet.", color = palette.muted, fontSize = 14.sp, modifier = Modifier.padding(16.dp))
                        }
                    } else {
                        SettingsCard(palette) {
                            model.downloads.take(12).forEachIndexed { index, job ->
                                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                    Text(job.title, color = palette.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                                    Text("${job.size} · ${job.format.uppercase()} · ${job.status}", color = palette.muted, fontSize = 12.sp)
                                    if (job.status == "saving") {
                                        androidx.compose.material3.LinearProgressIndicator(
                                            progress = { job.progress },
                                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                            color = palette.accent,
                                            trackColor = palette.raised,
                                        )
                                    }
                                    if (job.detail.isNotBlank()) Text(job.detail, color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                                }
                                if (index < model.downloads.take(12).lastIndex) SettingsDivider(palette)
                            }
                        }
                        TextButton(onClick = { model.clearDownloads() }) { Text("Clear history", color = palette.muted) }
                    }
                }
                else -> {
                    Text("Copies themes, Labs, mutes, and custom feeds. Accounts and cookies stay on this phone.", color = palette.muted, fontSize = 13.sp)
                    TextButton(onClick = {
                        val text = model.exportLook()
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Nexly", text))
                        backup = text
                    }) { Text("Copy settings", color = palette.accent) }
                    OutlinedTextField(backup, { backup = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Paste a backup") }, colors = fieldColors(palette))
                    TextButton(onClick = { if (backup.isNotBlank()) model.importLook(backup) }) { Text("Restore", color = palette.text) }
                    Text("Nexly 1.7.10", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 18.dp))
                }
            }
        }
    }
    if (addWeb) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { addWeb = false }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            CookieLoginScreen(palette, { cookies -> addWeb = false; model.webSignIn(cookies); close() }) { addWeb = false }
        }
    }
}

@Composable
private fun ProfileSheet(model: NexlyViewModel, palette: NexlyPalette, onReply: (String) -> Unit, onThread: (String) -> Unit, onMedia: (MediaItem) -> Unit) {
    val account = model.profile
    var tab by remember { mutableStateOf("posts") }
    Column(Modifier.fillMaxSize().statusBarsPadding().background(palette.ink)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            TextButton(onClick = { model.closeProfile() }) { Text("‹ Back", color = palette.accent) }
            Text(account?.name ?: "Profile", color = palette.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        }
        if (account == null && model.busy) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = palette.accent) }
            return
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 48.dp)) {
            item {
                Column(Modifier.fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth().height(168.dp)) {
                        val banner = account?.banner
                        if (!banner.isNullOrBlank()) {
                            AsyncImage(banner, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            Box(Modifier.fillMaxSize().background(palette.accent.copy(alpha = 0.35f)))
                        }
                        Box(
                            Modifier.align(Alignment.BottomStart).offset(x = 16.dp, y = 40.dp)
                                .size(88.dp).clip(CircleShape).border(4.dp, palette.ink, CircleShape),
                        ) {
                            Avatar(account?.portrait, account?.name ?: "", 88.dp, palette)
                        }
                    }
                    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 48.dp)) {
                        Text(account?.name ?: "", color = palette.text, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                        Text("@${account?.handle ?: ""}", color = palette.muted, fontSize = 14.sp)
                        if (!account?.bio.isNullOrBlank()) Text(account?.bio ?: "", color = palette.text, fontSize = 15.sp, modifier = Modifier.padding(top = 10.dp))
                        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            Text("${compact(account?.following ?: 0)} following", color = palette.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.bounce { tab = "following"; model.loadPeople("following") })
                            Text("${compact(account?.followers ?: 0)} followers", color = palette.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.bounce { tab = "followers"; model.loadPeople("followers") })
                        }
                        val mine = account?.id == model.session?.account?.id
                        if (!mine && account != null) {
                            val following = account.youFollow
                            val blocked = account.id in model.blocked
                            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { model.follow(account) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (following) palette.surface else palette.accent,
                                        contentColor = if (following) palette.text else palette.accentInk,
                                    ),
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.height(40.dp),
                                ) { Text(if (following) "Following" else "Follow", fontWeight = FontWeight.SemiBold) }
                                TextButton(onClick = { model.muteProfile(account) }) { Text("Mute", color = palette.muted) }
                                TextButton(onClick = { model.blockProfile(account) }) { Text(if (blocked) "Unblock" else "Block", color = palette.danger) }
                            }
                        }
                        Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("posts" to "Posts", "media" to "Media", "following" to "Following", "followers" to "Followers").forEach { (id, label) ->
                                val on = tab == id
                                Text(
                                    label,
                                    color = if (on) palette.accentInk else palette.text,
                                    fontSize = 13.sp,
                                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(if (on) palette.accent else palette.surface).border(1.dp, if (on) palette.accent else palette.line, RoundedCornerShape(999.dp)).bounce {
                                        tab = id
                                        if (id == "following" || id == "followers") model.loadPeople(id)
                                    }.padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
            when (tab) {
                "posts" -> {
                    val posts = model.profilePosts.filter { !model.isMuted(it) }
                    if (posts.isEmpty()) item { EmptyHint("No posts yet.", palette) }
                    items(posts, key = { it.id }) { post ->
                        PostCard(post, palette, model.look, model.session?.account?.id ?: "", if (model.look.density == "compact") 6.dp else if (model.look.density == "roomy") 16.dp else 10.dp, onReply, { model.openProfile(it) }, onThread, onMedia, model::like, model::repost, model::savePost, model::hidePost, model::deletePost) {}
                    }
                }
                "media" -> {
                    val media = model.profilePosts.filter { it.media.isNotEmpty() && !model.isMuted(it) }
                    if (media.isEmpty()) item { EmptyHint("No media yet.", palette) }
                    items(media, key = { it.id }) { post ->
                        PostCard(post, palette, model.look, model.session?.account?.id ?: "", if (model.look.density == "compact") 6.dp else if (model.look.density == "roomy") 16.dp else 10.dp, onReply, { model.openProfile(it) }, onThread, onMedia, model::like, model::repost, model::savePost, model::hidePost, model::deletePost) {}
                    }
                }
                else -> {
                    val people = if (tab == "following") model.following else model.followers
                    if (people.isEmpty()) item { EmptyHint("No one here yet.", palette) }
                    items(people, key = { it.id }) { person ->
                        Row(Modifier.fillMaxWidth().bounce { model.openProfile(person.id) }.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(person.portrait, person.name, 44.dp, palette)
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
private fun EmptyHint(text: String, palette: NexlyPalette) {
    Column(Modifier.fillMaxWidth().padding(24.dp).clip(RoundedCornerShape(24.dp)).background(palette.surface).border(1.dp, palette.line, RoundedCornerShape(24.dp)).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, color = palette.muted, fontSize = 14.sp)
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
        Feed(model.thread, model.busy, false, palette, model.look, model.session?.account?.id.orEmpty(), model.hidden, { model.threadId?.let { model.refresh("thread", listId = it) } }, {}, onReply, onAuthor, {}, onMedia, model::like, model::repost, model::savePost, model::hidePost, model::deletePost, { model.openLink(context, it) }, Modifier.weight(1f))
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
        Feed(model.listPosts, model.busy, model.listMore, palette, model.look, model.session?.account?.id.orEmpty(), model.hidden, { model.listId?.let { model.refresh("list", listId = it) } }, { model.listId?.let { model.refresh("list", listId = it, append = true) } }, onReply, onAuthor, onThread, onMedia, model::like, model::repost, model::savePost, model::hidePost, model::deletePost, { model.openLink(context, it) }, Modifier.weight(1f))
    }
}

@Composable
private fun MediaViewer(item: MediaItem, palette: NexlyPalette, look: Look, onSave: () -> Unit, close: () -> Unit) {
    val context = LocalContext.current
    val video = item.type == "video" || item.type == "animated_gif"
    var scale by remember { mutableStateOf(0.86f) }
    val shown by animateFloatAsState(scale, springy, label = "viewer")
    var zoom by remember { mutableStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(item.url) { scale = 1f; zoom = 1f; pan = Offset.Zero }
    val shouldPlay = when (look.autoPlay) {
        "never" -> false
        "always" -> true
        else -> onWifi(context)
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.96f)).graphicsLayer { scaleX = shown; scaleY = shown }) {
        if (video) {
            var playing by remember { mutableStateOf(shouldPlay) }
            val view = remember { VideoView(context) }
            DisposableEffect(item.url) {
                view.setVideoURI(Uri.parse(item.url))
                view.setOnPreparedListener { mp ->
                    mp.isLooping = true
                    if (playing) view.start() else view.pause()
                }
                onDispose { view.stopPlayback() }
            }
            Box(
                Modifier.align(Alignment.Center).fillMaxSize().padding(bottom = 96.dp)
                    .graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, offset, change, _ ->
                            zoom = (zoom * change).coerceIn(1f, 5f)
                            pan += offset
                        }
                    },
            ) {
                AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
                Box(
                    Modifier.fillMaxSize().pointerInput(playing) {
                        detectTapGestures {
                            playing = !playing
                            if (playing) view.start() else view.pause()
                        }
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    if (!playing) {
                        Icon(Icons.Filled.PlayArrow, "Play", tint = Color.White.copy(alpha = 0.92f), modifier = Modifier.size(72.dp))
                    } else {
                        Icon(Icons.Filled.Pause, "Pause", tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(48.dp))
                    }
                }
            }
        } else {
            AsyncImage(
                item.url, null,
                Modifier.align(Alignment.Center).fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(18.dp))
                    .graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, offset, change, _ ->
                            zoom = (zoom * change).coerceIn(1f, 5f)
                            pan += offset
                        }
                    },
                contentScale = ContentScale.Fit,
            )
        }
        Row(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)) {
            IconButton(onClick = close) { Icon(Icons.Filled.Close, "Close", tint = Color.White) }
        }
        Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp)) {
            if (item.alt.isNotBlank()) Text(item.alt, color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, maxLines = 3)
            Button(
                onClick = onSave,
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentInk),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth().height(50.dp),
            ) {
                Icon(Icons.Filled.Download, null, modifier = Modifier.size(18.dp))
                Text(if (video) "  Download video" else "  Download photo")
            }
        }
    }
}

@Composable
private fun Sheet(open: Boolean, palette: NexlyPalette, content: @Composable () -> Unit) {
    AnimatedVisibility(open, enter = slideInVertically(slide) { it } + fadeIn(), exit = slideOutVertically(slide) { it } + fadeOut()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))) {
            Box(Modifier.fillMaxSize().padding(top = 48.dp).clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(palette.ink)) { content() }
        }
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
    val motion = LocalMotion.current
    val shift by animateFloatAsState(index.toFloat(), spring(motion.damping, if (look.lowRam) Spring.StiffnessLow else stiffness), label = "lens")
    var width by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val fill = palette.surface
    Box(modifier.navigationBarsPadding().padding(bottom = 14.dp, start = 18.dp, end = 18.dp)) {
        Box(
            Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(32.dp)).background(palette.surface).border(1.dp, palette.line, RoundedCornerShape(32.dp)).onSizeChanged { width = it.width },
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
                    val buzz = LocalHapticFeedback.current
                    val haptics = LocalHaptics.current
                    Box(Modifier.weight(1f).fillMaxSize().graphicsLayer { scaleX = pop; scaleY = pop }.bounce { if (haptics) buzz.performHapticFeedback(HapticFeedbackType.LongPress); onPick(tab) }, contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(icons.getValue(tab), tab, tint = if (on) palette.accentInk else palette.muted, modifier = Modifier.size(22.dp))
                            if (look.navLabels && on) Text(title(tab), color = palette.accentInk, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                        }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChoiceRow(values: List<String>, current: String, palette: NexlyPalette, onPick: (String) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        values.forEach { value ->
            val on = value == current
            Text(
                value.replaceFirstChar { it.uppercase() },
                color = if (on) palette.accentInk else palette.text,
                fontSize = 14.sp,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (on) palette.accent else palette.raised)
                    .bounce { onPick(value) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
internal fun fieldColors(palette: NexlyPalette) = OutlinedTextFieldDefaults.colors(
    focusedTextColor = palette.text,
    unfocusedTextColor = palette.text,
    cursorColor = palette.accent,
    focusedBorderColor = palette.accent,
    unfocusedBorderColor = palette.line,
    focusedPlaceholderColor = palette.muted,
    unfocusedPlaceholderColor = palette.muted,
)

@Composable
internal fun Modifier.bounce(onClick: () -> Unit): Modifier {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.958f else 1f, spring(dampingRatio = 0.57f, stiffness = 730f), label = "press")
    return this.graphicsLayer { scaleX = scale; scaleY = scale }.pointerInput(onClick) {
        detectTapGestures(onPress = {
            pressed = true
            val released = tryAwaitRelease()
            pressed = false
            if (released) onClick()
        })
    }
}

/** NexVibe-style enter: fade, slight scale, slide up. */
@Composable
internal fun Modifier.enter(key: Any? = Unit): Modifier {
    val phase = remember(key) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(key) { phase.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 480f)) }
    return this.graphicsLayer {
        val p = phase.value
        alpha = (0.78f + 0.22f * p).coerceIn(0f, 1f)
        scaleX = 0.985f + 0.015f * p
        scaleY = scaleX
        translationY = (1f - p) * 11f * density
    }
}

private fun title(tab: String) = when (tab) {
    "search" -> "Discover"
    "trends" -> "Trends"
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


private fun onWifi(context: Context): Boolean = runCatching {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = manager.activeNetwork ?: return false
    val caps = manager.getNetworkCapabilities(network) ?: return false
    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
}.getOrDefault(false)

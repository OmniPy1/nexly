package app.nexly.client.ui

import android.app.Activity
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.text.font.FontWeight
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
import app.nexly.client.theme.NexlyPalette
import app.nexly.client.theme.namedPalette
import app.nexly.client.theme.rememberPalette
import app.nexly.client.theme.themeChoices
import coil.compose.AsyncImage
import kotlin.math.roundToInt

private val tabs = listOf("home", "search", "media", "alerts", "inbox")
private val icons = mapOf(
    "home" to Icons.Filled.Home,
    "search" to Icons.Filled.Search,
    "media" to Icons.Filled.PlayArrow,
    "alerts" to Icons.Filled.Notifications,
    "inbox" to Icons.Filled.Email,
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
    if (session == null) {
        Welcome(model, palette)
        return
    }
    var tab by remember { mutableStateOf("home") }
    var composing by remember { mutableStateOf(false) }
    var replyTo by remember { mutableStateOf<String?>(null) }
    var settings by remember { mutableStateOf(false) }
    var viewer by remember { mutableStateOf<MediaItem?>(null) }
    var draft by remember { mutableStateOf("") }
    LaunchedEffect(tab) {
        when (tab) {
            "alerts" -> if (!model.alertsReady) model.refresh("alerts")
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
            Header(tab, session.account.handle, session.account.portrait, palette, model.busy, {
                when (tab) {
                    "search" -> model.refresh("search")
                    "alerts" -> model.refresh("alerts")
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
            AnimatedContent(tab, modifier = Modifier.weight(1f).fillMaxSize(), transitionSpec = { fadeIn(springy) togetherWith fadeOut() }, label = "tab") { current ->
                when (current) {
                    "search" -> SearchTab(model, palette, draft, { draft = it }, { replyTo = it; composing = true }, { model.openProfile(it) }, { model.openThread(it) }, { viewer = it })
                    "media" -> Feed(model.home.filter { it.media.isNotEmpty() }, model.busy, model.homeMore, palette, { model.refresh("home") }, { model.refresh("home", append = true) }, { replyTo = it; composing = true }, { model.openProfile(it) }, { model.openThread(it) }, { viewer = it }, model::like, model::repost, model::savePost)
                    "alerts" -> Feed(model.alerts, model.busy, model.alertsMore, palette, { model.refresh("alerts") }, { model.refresh("alerts", append = true) }, { replyTo = it; composing = true }, { model.openProfile(it) }, { model.openThread(it) }, { viewer = it }, model::like, model::repost, model::savePost)
                    "inbox" -> Inbox(palette)
                    else -> Column(Modifier.fillMaxSize()) {
                        Stories(model.home, palette) { model.openProfile(it) }
                        Feed(model.home, model.busy, model.homeMore, palette, { model.refresh("home") }, { model.refresh("home", append = true) }, { replyTo = it; composing = true }, { model.openProfile(it) }, { model.openThread(it) }, { viewer = it }, model::like, model::repost, model::savePost, Modifier.weight(1f))
                    }
                }
            }
        }
        CapsuleNav(tab, model.look, palette, { tab = it }, Modifier.align(Alignment.BottomCenter))
        Sheet(composing, palette) { Composer(model, palette, replyTo) { composing = false } }
        Sheet(settings, palette) { Settings(model, palette) { settings = false } }
        Sheet(model.profileId != null, palette) { ProfileSheet(model, palette, { replyTo = it; composing = true }, { model.openThread(it) }, { viewer = it }) }
        Sheet(model.threadId != null, palette) { ThreadSheet(model, palette, { replyTo = it; composing = true }, { model.openProfile(it) }, { viewer = it }) }
        Sheet(model.listId != null, palette) { ListSheet(model, palette, { replyTo = it; composing = true }, { model.openProfile(it) }, { model.openThread(it) }, { viewer = it }) }
        viewer?.let { item ->
            MediaViewer(item, palette, { scale ->
                model.download(item.type, item.url, if (item.type == "video" || item.type == "animated_gif") "video" else "image", scale)
            }) { viewer = null }
        }
    }
}

@Composable
private fun Welcome(model: NexlyViewModel, palette: NexlyPalette) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().background(palette.ink).statusBarsPadding().padding(28.dp), verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(72.dp).clip(RoundedCornerShape(22.dp)).background(palette.surface), contentAlignment = Alignment.Center) {
            Text("N", color = palette.text, fontSize = 36.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(18.dp))
        Text("Nexly", color = palette.text, fontSize = 40.sp, fontWeight = FontWeight.SemiBold)
        Text("Social. Personalized. Yours.", color = palette.muted, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(28.dp))
        if (model.error != null) Text(model.error ?: "", color = palette.danger, modifier = Modifier.padding(bottom = 12.dp))
        Button(
            onClick = { model.signIn { model.openAuth(context, it) } },
            enabled = !model.busy,
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentInk),
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(26.dp),
        ) { Text(if (model.busy) "Signing in" else "Sign in with X") }
        Text("Nexly never asks for your password.", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun Header(tab: String, handle: String, portrait: String?, palette: NexlyPalette, busy: Boolean, onRefresh: () -> Unit, onSettings: () -> Unit, onCompose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(portrait, handle, 36.dp, palette)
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
    onRefresh: () -> Unit,
    onMore: () -> Unit,
    onReply: (String) -> Unit,
    onAuthor: (String) -> Unit,
    onThread: (String) -> Unit,
    onMedia: (MediaItem) -> Unit,
    onLike: (Post) -> Unit,
    onRepost: (Post) -> Unit,
    onSave: (Post) -> Unit,
    modifier: Modifier = Modifier.fillMaxSize(),
) {
    PullToRefreshBox(isRefreshing = busy && posts.isNotEmpty(), onRefresh = onRefresh, modifier = modifier.fillMaxWidth()) {
        if (busy && posts.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = palette.accent) }
        } else if (posts.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(bottom = 120.dp), contentAlignment = Alignment.Center) {
                Text("Nothing here yet. Pull to refresh.", color = palette.muted)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 128.dp)) {
                items(posts, key = { it.id }) { post ->
                    PostCard(post, palette, onReply, onAuthor, onThread, onMedia, onLike, onRepost, onSave)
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
    onReply: (String) -> Unit,
    onAuthor: (String) -> Unit,
    onThread: (String) -> Unit,
    onMedia: (MediaItem) -> Unit,
    onLike: (Post) -> Unit,
    onRepost: (Post) -> Unit,
    onSave: (Post) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp).bounce { onThread(post.id) }) {
        if (post.repostedBy.isNotBlank()) Text("Reposted by ${post.repostedBy}", color = palette.muted, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.bounce { onAuthor(post.authorId) }) {
            Avatar(post.authorPortrait, post.authorName, 40.dp, palette)
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                Text(post.authorName.ifBlank { "Post" }, color = palette.text, fontWeight = FontWeight.SemiBold)
                Text("@${post.authorHandle.ifBlank { "x" }}  ${relTime(post.createdAt)}", color = palette.muted, fontSize = 12.sp)
            }
        }
        if (post.text.isNotBlank()) Text(post.text, color = palette.text, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp))
        if (post.media.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            MediaBlock(post.media, palette, onMedia)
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
private fun MediaBlock(media: List<MediaItem>, palette: NexlyPalette, onOpen: (MediaItem) -> Unit) {
    if (media.size == 1) {
        Thumb(media[0], palette, Modifier.fillMaxWidth().height(230.dp), onOpen)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        media.take(4).chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { item -> Thumb(item, palette, Modifier.weight(1f).height(140.dp), onOpen) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Thumb(item: MediaItem, palette: NexlyPalette, modifier: Modifier, onOpen: (MediaItem) -> Unit) {
    val still = item.preview ?: if (item.type == "photo") item.url else null
    Box(modifier.clip(RoundedCornerShape(18.dp)).background(palette.raised).bounce { onOpen(item) }) {
        if (still != null) AsyncImage(still, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (item.type != "photo") Icon(Icons.Filled.PlayArrow, "Play", tint = Color.White, modifier = Modifier.align(Alignment.Center).size(36.dp))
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
        Feed(model.found, model.busy, model.foundMore, palette, { model.refresh("search") }, { model.refresh("search", append = true) }, onReply, onAuthor, onThread, onMedia, model::like, model::repost, model::savePost, Modifier.weight(1f))
    }
}

@Composable
private fun Inbox(palette: NexlyPalette) {
    Box(Modifier.fillMaxSize().padding(bottom = 120.dp), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Filled.Email, null, tint = palette.muted, modifier = Modifier.size(36.dp))
            Text("Messages stay on X", color = palette.text, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
            Text("X does not give third-party apps your DMs. Replies and mentions are in Alerts.", color = palette.muted, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun Composer(model: NexlyViewModel, palette: NexlyPalette, replyTo: String?, close: () -> Unit) {
    var text by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(18.dp).imePadding().navigationBarsPadding()) {
        Text(if (replyTo == null) "New post" else "Reply", color = palette.text, fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
        OutlinedTextField(text, { text = it }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), placeholder = { Text("What’s happening") }, colors = fieldColors(palette), minLines = 3)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("${text.length}", color = if (text.length > 280) palette.danger else palette.muted, fontSize = 12.sp)
            Row {
                TextButton(onClick = close) { Text("Close", color = palette.muted) }
                Button(onClick = { model.publish(text, replyTo, close) }, enabled = text.isNotBlank() && !model.busy, colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentInk)) { Text("Post") }
            }
        }
    }
}

@Composable
private fun Settings(model: NexlyViewModel, palette: NexlyPalette, close: () -> Unit) {
    val look = model.look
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
        TextButton(onClick = { model.signOut() }) { Text("Sign out", color = palette.danger) }
        Section("Themes", palette)
        Text("AMOLED stays pure black. Expressive reads your wallpaper. Gray is a full grey wash.", color = palette.muted, fontSize = 13.sp)
        themeChoices.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (id, label) ->
                    val preview = namedPalette(id)
                    val on = look.theme == id
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(if (on) palette.accent else palette.raised).bounce { model.updateLook(look.copy(theme = id)) }.padding(10.dp),
                    ) {
                        Box(Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(8.dp)).background(preview.ink))
                        Text(label, color = if (on) palette.accentInk else palette.text, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        TextButton(onClick = { model.updateLook(look.copy(glass = !look.glass)) }) {
            Text(if (look.glass) "Bar: glass" else "Bar: solid", color = palette.text)
        }
        if (look.glass) Text("Glass on black can look muddy. Solid is the AMOLED default.", color = palette.muted, fontSize = 12.sp)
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
        Section("Downloads", palette)
        if (model.downloads.isEmpty()) Text("Open a photo or video, then save it. Photos can be 1x, 2x, or 3x.", color = palette.muted, fontSize = 13.sp)
        model.downloads.take(10).forEach { job ->
            Text("${job.title} · ${job.scale}x · ${job.status}", color = palette.text, fontSize = 14.sp)
            if (job.detail.isNotBlank()) Text(job.detail, color = palette.muted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
        }
        Text("Nexly 1.3.0", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 18.dp))
    }
}

@Composable
private fun ProfileSheet(model: NexlyViewModel, palette: NexlyPalette, onReply: (String) -> Unit, onThread: (String) -> Unit, onMedia: (MediaItem) -> Unit) {
    val account = model.profile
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
            if ((account?.followers ?: 0) > 0 || (account?.following ?: 0) > 0) {
                Text("${compact(account?.followers ?: 0)} followers · ${compact(account?.following ?: 0)} following", color = palette.muted, modifier = Modifier.padding(top = 6.dp))
            }
        }
        Feed(model.profilePosts, model.busy, model.profileMore, palette, { model.profileId?.let { model.refresh("profile", listId = it) } }, { model.profileId?.let { model.refresh("profile", listId = it, append = true) } }, onReply, { }, onThread, onMedia, model::like, model::repost, model::savePost, Modifier.weight(1f))
    }
}

@Composable
private fun ThreadSheet(model: NexlyViewModel, palette: NexlyPalette, onReply: (String) -> Unit, onAuthor: (String) -> Unit, onMedia: (MediaItem) -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
            TextButton(onClick = { model.closeThread() }) { Text("Back", color = palette.accent) }
            Text("Thread", color = palette.text, fontWeight = FontWeight.SemiBold)
        }
        Feed(model.thread, model.busy, false, palette, { model.threadId?.let { model.refresh("thread", listId = it) } }, {}, onReply, onAuthor, {}, onMedia, model::like, model::repost, model::savePost, Modifier.weight(1f))
    }
}

@Composable
private fun ListSheet(model: NexlyViewModel, palette: NexlyPalette, onReply: (String) -> Unit, onAuthor: (String) -> Unit, onThread: (String) -> Unit, onMedia: (MediaItem) -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
            TextButton(onClick = { model.closeList() }) { Text("Back", color = palette.accent) }
            Text(model.listTitle, color = palette.text, fontWeight = FontWeight.SemiBold)
        }
        Feed(model.listPosts, model.busy, model.listMore, palette, { model.listId?.let { model.refresh("list", listId = it) } }, { model.listId?.let { model.refresh("list", listId = it, append = true) } }, onReply, onAuthor, onThread, onMedia, model::like, model::repost, model::savePost, Modifier.weight(1f))
    }
}

@Composable
private fun MediaViewer(item: MediaItem, palette: NexlyPalette, onSave: (Int) -> Unit, close: () -> Unit) {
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
            AndroidView(factory = { view }, modifier = Modifier.align(Alignment.Center).fillMaxWidth().height(280.dp))
        } else {
            AsyncImage(item.url, null, Modifier.align(Alignment.Center).fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(18.dp)), contentScale = ContentScale.Fit)
        }
        Row(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)) {
            IconButton(onClick = close) { Icon(Icons.Filled.Close, "Close", tint = Color.White) }
        }
        Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp)) {
            Text(if (video) "Save the original video" else "Scale the photo before it saves", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                listOf(1, 2, 3).forEach { step ->
                    if (!video || step == 1) {
                        Button(onClick = { onSave(step); close() }, colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentInk)) { Text("${step}x") }
                    }
                }
            }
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
    val fill = if (look.glass) palette.surface.copy(alpha = 0.72f) else palette.surface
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
    "inbox" -> "Messages"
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

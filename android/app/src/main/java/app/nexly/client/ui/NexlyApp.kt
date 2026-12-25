package app.nexly.client.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nexly.client.NexlyViewModel
import app.nexly.client.data.Look
import app.nexly.client.data.MediaItem
import app.nexly.client.data.Post
import app.nexly.client.theme.Danger
import app.nexly.client.theme.Ink
import app.nexly.client.theme.Muted
import app.nexly.client.theme.Raised
import app.nexly.client.theme.Surface
import app.nexly.client.theme.Text as InkText
import kotlin.math.roundToInt

private val tabs = listOf("home", "search", "alerts", "saved")
private val icons = mapOf(
    "home" to Icons.Filled.Home,
    "search" to Icons.Filled.Search,
    "alerts" to Icons.Filled.Notifications,
    "saved" to Icons.Filled.Bookmark,
)

private fun palette(name: String) = when (name) {
    "violet" -> Color(0xFF8D6BFF) to Color(0xFF140F22)
    "amber" -> Color(0xFFC6A27A) to Color(0xFF1A140E)
    "ink" -> Color(0xFFF2F2F3) to Color(0xFF121316)
    else -> Color(0xFFC9D0D8) to Color(0xFF121316)
}

@Composable
fun NexlyApp(model: NexlyViewModel) {
    val session = model.session
    val (accent, accentInk) = palette(model.look.accent)
    if (session == null) {
        Welcome(model, accent)
        return
    }
    var tab by remember { mutableStateOf("home") }
    var composing by remember { mutableStateOf(false) }
    var replyTo by remember { mutableStateOf<String?>(null) }
    var settings by remember { mutableStateOf(false) }
    var download by remember { mutableStateOf<MediaItem?>(null) }
    LaunchedEffect(tab) {
        when (tab) {
            "alerts" -> if (model.alerts.isEmpty()) model.refresh("alerts")
            "saved" -> if (model.saved.isEmpty()) model.refresh("saved")
            "home" -> if (model.home.isEmpty()) model.refresh("home")
        }
    }
    val posts = when (tab) {
        "alerts" -> model.alerts
        "saved" -> model.saved
        "search" -> model.found
        else -> model.home
    }
    Box(Modifier.fillMaxSize().background(Ink)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(title(tab), color = InkText, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    Text("@${session.account.handle}", color = Muted, fontSize = 12.sp)
                }
                IconButton(onClick = { model.refresh(if (tab == "search") "home" else tab) }) {
                    Icon(Icons.Filled.Refresh, "Refresh", tint = InkText)
                }
                IconButton(onClick = { settings = true }) { Icon(Icons.Filled.Settings, "Settings", tint = InkText) }
                IconButton(onClick = { replyTo = null; composing = true }) { Icon(Icons.Filled.Edit, "New post", tint = InkText) }
            }
            if (model.error != null) Text(model.error ?: "", color = Danger, modifier = Modifier.padding(horizontal = 16.dp))
            if (tab == "search") {
                SearchTab(model, accent, accentInk, { replyTo = it; composing = true }, { download = it })
            } else if (model.busy && posts.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = accent) }
            } else {
                PostList(posts, accent, { model.like(it) }, { model.repost(it) }, { model.savePost(it) }, { replyTo = it; composing = true }, { download = it })
            }
        }
        CapsuleNav(tab, model.look, accent, accentInk, { tab = it }, Modifier.align(Alignment.BottomCenter))
        if (composing) Composer(model, accent, replyTo) { composing = false }
        if (settings) Settings(model, accent) { settings = false }
        if (download != null) {
            DownloadSheet(download!!, accent, { scale ->
                val item = download!!
                model.download(item.type, item.url, if (item.type == "video") "video" else "image", scale)
                download = null
            }) { download = null }
        }
    }
}

@Composable
private fun Welcome(model: NexlyViewModel, accent: Color) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().background(Ink).padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("N", color = InkText, fontSize = 48.sp, fontWeight = FontWeight.Bold)
        Text("Nexly", color = InkText, fontSize = 36.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Text("Sign in with the X account you already have. Nexly never asks for your password.", color = Muted)
        Spacer(Modifier.height(24.dp))
        if (model.error != null) Text(model.error ?: "", color = Danger)
        Button(onClick = { model.signIn { model.openAuth(context, it) } }, enabled = !model.busy) {
            Text(if (model.busy) "Signing in" else "Sign in with X", color = Color.Black)
        }
    }
}

@Composable
private fun PostList(
    posts: List<Post>,
    accent: Color,
    onLike: (Post) -> Unit,
    onRepost: (Post) -> Unit,
    onSave: (Post) -> Unit,
    onReply: (String) -> Unit,
    onDownload: (MediaItem) -> Unit,
) {
    if (posts.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(bottom = 96.dp), contentAlignment = Alignment.Center) {
            Text("Nothing here yet.", color = Muted)
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize().padding(bottom = 96.dp)) {
        items(posts, key = { it.id }) { post ->
            PostRow(post, accent, onLike, onRepost, onSave, onReply, onDownload)
        }
    }
}

@Composable
private fun PostRow(
    post: Post,
    accent: Color,
    onLike: (Post) -> Unit,
    onRepost: (Post) -> Unit,
    onSave: (Post) -> Unit,
    onReply: (String) -> Unit,
    onDownload: (MediaItem) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        val who = if (post.authorHandle.isBlank()) "Post" else "${post.authorName}  @${post.authorHandle}"
        Text(who, color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(4.dp))
        Text(post.text, color = InkText, fontSize = 16.sp)
        post.media.forEach { item ->
            TextButton(onClick = { onDownload(item) }) {
                Text(if (item.type == "video") "Save video" else "Save image", color = accent)
            }
        }
        Row {
            IconButton(onClick = { onReply(post.id) }) { Icon(Icons.Filled.Edit, "Reply", tint = Muted, modifier = Modifier.size(18.dp)) }
            IconButton(onClick = { onRepost(post) }) { Icon(Icons.Filled.Repeat, "Repost", tint = Muted, modifier = Modifier.size(18.dp)) }
            IconButton(onClick = { onLike(post) }) { Icon(Icons.Filled.Favorite, "Like", tint = if (post.liked) accent else Muted, modifier = Modifier.size(18.dp)) }
            IconButton(onClick = { onSave(post) }) { Icon(Icons.Filled.Bookmark, "Save", tint = if (post.saved) accent else Muted, modifier = Modifier.size(18.dp)) }
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Raised))
}

@Composable
private fun SearchTab(
    model: NexlyViewModel,
    accent: Color,
    accentInk: Color,
    onReply: (String) -> Unit,
    onDownload: (MediaItem) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(bottom = 96.dp)) {
        OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth().padding(16.dp), placeholder = { Text("Search X") })
        Button(onClick = { if (query.isNotBlank()) model.refresh("search", query) }, modifier = Modifier.padding(horizontal = 16.dp)) {
            Text("Search", color = accentInk)
        }
        PostList(model.found, accent, { model.like(it) }, { model.repost(it) }, { model.savePost(it) }, onReply, onDownload)
    }
}

@Composable
private fun Composer(model: NexlyViewModel, accent: Color, replyTo: String?, close: () -> Unit) {
    var text by remember { mutableStateOf("") }
    Box(Modifier.fillMaxSize().background(Ink.copy(alpha = 0.96f))) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Surface)
                .clickable(enabled = false) {}
                .padding(16.dp)
                .navigationBarsPadding(),
        ) {
            Text(if (replyTo == null) "New post" else "Reply", color = InkText, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(text, { text = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("What’s happening") })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = close) { Text("Close", color = Muted) }
                Button(onClick = { if (text.isNotBlank()) model.publish(text, replyTo, close) }, enabled = !model.busy) { Text("Post") }
            }
        }
    }
}

@Composable
private fun Settings(model: NexlyViewModel, accent: Color, close: () -> Unit) {
    val look = model.look
    var listsOpen by remember { mutableStateOf(false) }
    LaunchedEffect(listsOpen) { if (listsOpen && model.lists.isEmpty()) model.refresh("lists") }
    Column(Modifier.fillMaxSize().background(Ink).verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Settings", color = InkText, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton(onClick = close) { Text("Done", color = accent) }
        }
        Section("Account")
        Text("Signed in as @${model.session?.account?.handle}", color = Muted)
        TextButton(onClick = { model.signOut() }) { Text("Sign out", color = Danger) }
        Section("Theme")
        Text("AMOLED black. The bar stays solid unless you turn glass on.", color = Muted, fontSize = 13.sp)
        ChoiceRow(listOf("ice", "ink", "amber", "violet"), look.accent) { model.updateLook(look.copy(accent = it)) }
        TextButton(onClick = { model.updateLook(look.copy(glass = !look.glass)) }) {
            Text(if (look.glass) "Bar material: glass" else "Bar material: solid", color = InkText)
        }
        Section("This phone")
        Text("Panel ${look.panelHz} Hz. App target ${look.fps} fps.", color = Muted, fontSize = 13.sp)
        ChoiceRow(listOf("30", "60", "90", "120"), look.fps.toString()) { model.updateLook(look.copy(fps = it.toInt())) }
        ChoiceRow(listOf("calm", "balanced", "fluid"), look.smoothness) { model.updateLook(look.copy(smoothness = it)) }
        TextButton(onClick = { model.updateLook(look.copy(fps = nearest(look.panelHz), smoothness = if (look.panelHz >= 90) "fluid" else "balanced")) }) {
            Text("Match this phone", color = accent)
        }
        Section("Lists")
        TextButton(onClick = { listsOpen = !listsOpen }) { Text(if (listsOpen) "Hide lists" else "Your lists", color = InkText) }
        if (listsOpen) {
            if (model.lists.isEmpty()) Text("No lists yet, or sign in again so Nexly can read them.", color = Muted, fontSize = 13.sp)
            model.lists.forEach { list ->
                TextButton(onClick = { model.refresh("list", listId = list.id) }) { Text(list.name, color = InkText) }
            }
            model.listPosts.take(8).forEach { post ->
                Text(post.text, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
            }
        }
        Section("Downloads")
        if (model.downloads.isEmpty()) Text("Save an image or video from a post. Images can be scaled before they save.", color = Muted, fontSize = 13.sp)
        model.downloads.take(12).forEach { job ->
            Text("${job.title} · ${job.scale}x · ${job.status}", color = InkText, fontSize = 14.sp)
            if (job.detail.isNotBlank()) Text(job.detail, color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DownloadSheet(item: MediaItem, accent: Color, onSave: (Int) -> Unit, close: () -> Unit) {
    val video = item.type == "video"
    Column(
        Modifier
            .fillMaxSize()
            .background(Ink.copy(alpha = 0.96f))
            .padding(20.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        Text(if (video) "Save video" else "Save image", color = InkText, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        Text(
            if (video) "Videos save at the original file. Nexly does not pretend to upscale video." else "Scale the image before it is saved.",
            color = Muted,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 2, 3).forEach { scale ->
                if (!video || scale == 1) {
                    Button(onClick = { onSave(scale) }) { Text("${scale}x") }
                }
            }
        }
        TextButton(onClick = close) { Text("Close", color = accent) }
    }
}

@Composable
private fun Section(title: String) {
    Text(title, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 22.dp, bottom = 6.dp))
}

@Composable
private fun ChoiceRow(values: List<String>, current: String, onPick: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { value ->
            val on = value == current
            Text(
                value,
                color = if (on) Color.Black else InkText,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (on) Color(0xFFF2F2F3) else Raised)
                    .clickable { onPick(value) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun CapsuleNav(current: String, look: Look, accent: Color, accentInk: Color, onPick: (String) -> Unit, modifier: Modifier) {
    val index = tabs.indexOf(current).coerceAtLeast(0)
    val stiffness = when (look.smoothness) {
        "calm" -> Spring.StiffnessLow
        "fluid" -> Spring.StiffnessMedium
        else -> Spring.StiffnessMediumLow
    }
    val shift by animateFloatAsState(index.toFloat(), spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = stiffness), label = "lens")
    var width by remember { mutableIntStateOf(0) }
    val fill = if (look.glass) Surface.copy(alpha = 0.72f) else Surface
    Box(modifier.navigationBarsPadding().padding(bottom = 16.dp, start = 24.dp, end = 24.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(fill)
                .border(1.dp, Raised, RoundedCornerShape(32.dp))
                .onSizeChanged { width = it.width },
        ) {
            Box(
                Modifier
                    .padding(4.dp)
                    .fillMaxWidth(1f / tabs.size)
                    .height(56.dp)
                    .offset { IntOffset((shift * (width - 8) / tabs.size).roundToInt(), 0) }
                    .clip(RoundedCornerShape(28.dp))
                    .background(accent),
            )
            Row(Modifier.fillMaxSize()) {
                tabs.forEach { tab ->
                    val icon: ImageVector = icons.getValue(tab)
                    val on = tab == current
                    Box(Modifier.weight(1f).fillMaxSize().clickable { onPick(tab) }, contentAlignment = Alignment.Center) {
                        Icon(icon, tab, tint = if (on) accentInk else Muted, modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
    }
}

private fun title(tab: String) = when (tab) {
    "search" -> "Search"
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

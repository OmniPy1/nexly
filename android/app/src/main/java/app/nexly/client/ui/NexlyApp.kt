package app.nexly.client.ui

import android.os.Build
import android.view.WindowManager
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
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
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nexly.client.NexlyViewModel
import app.nexly.client.data.Post
import app.nexly.client.theme.Accent
import app.nexly.client.theme.AccentInk
import app.nexly.client.theme.Ink
import app.nexly.client.theme.Muted
import app.nexly.client.theme.Raised
import app.nexly.client.theme.Surface
import app.nexly.client.theme.Text as InkText

private val tabs = listOf("home", "search", "alerts", "saved")
private val icons = mapOf(
    "home" to Icons.Filled.Home,
    "search" to Icons.Filled.Search,
    "alerts" to Icons.Filled.Notifications,
    "saved" to Icons.Filled.Bookmark,
)

@Composable
fun NexlyApp(model: NexlyViewModel) {
    val session = model.session
    if (session == null) {
        Welcome(model)
        return
    }
    var tab by remember { mutableStateOf("home") }
    var composing by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    LaunchedEffect(tab) {
        when (tab) {
            "alerts" -> model.load("mentions")
            "saved" -> model.load("bookmarks")
            "home" -> model.refresh()
        }
    }
    Box(Modifier.fillMaxSize().background(Ink)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(title(tab), color = InkText, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    Text("@${session.account.handle}", color = Muted, fontSize = 12.sp)
                }
                IconButton(onClick = { settings = true }) { Icon(Icons.Filled.Settings, "Settings", tint = InkText) }
                IconButton(onClick = { composing = true }) { Icon(Icons.Filled.Edit, "New post", tint = InkText) }
            }
            if (model.error != null) Text(model.error ?: "", color = app.nexly.client.theme.Danger, modifier = Modifier.padding(horizontal = 16.dp))
            if (model.busy && model.posts.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) }
            } else if (tab == "search") {
                SearchTab(model)
            } else {
                PostList(model.posts)
            }
        }
        CapsuleNav(tab, { tab = it }, Modifier.align(Alignment.BottomCenter))
        if (composing) Composer(model) { composing = false }
        if (settings) Settings(model, { settings = false })
    }
}

@Composable
private fun Welcome(model: NexlyViewModel) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().background(Ink).padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("N", color = InkText, fontSize = 48.sp, fontWeight = FontWeight.Bold)
        Text("Nexly", color = InkText, fontSize = 36.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Text("A real Android app. Sign in with the X account you already have.", color = Muted)
        Spacer(Modifier.height(24.dp))
        if (model.error != null) Text(model.error ?: "", color = app.nexly.client.theme.Danger)
        Button(onClick = { model.signIn { model.openAuth(context, it) } }, enabled = !model.busy) {
            Text(if (model.busy) "Signing in" else "Sign in with X")
        }
    }
}

@Composable
private fun PostList(posts: List<Post>) {
    if (posts.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(bottom = 96.dp), contentAlignment = Alignment.Center) {
            Text("Nothing here yet.", color = Muted)
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize().padding(bottom = 96.dp)) {
        items(posts, key = { it.id }) { post ->
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(post.text, color = InkText, fontSize = 16.sp)
                if (post.createdAt.isNotBlank()) Text(post.createdAt, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Raised))
        }
    }
}

@Composable
private fun SearchTab(model: NexlyViewModel) {
    var query by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(bottom = 96.dp)) {
        OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth().padding(16.dp), placeholder = { Text("Search X") })
        Button(onClick = { if (query.isNotBlank()) model.load("search", query) }, modifier = Modifier.padding(horizontal = 16.dp)) { Text("Search") }
        PostList(model.posts)
    }
}

@Composable
private fun Composer(model: NexlyViewModel, close: () -> Unit) {
    var text by remember { mutableStateOf("") }
    Box(Modifier.fillMaxSize().background(Ink.copy(alpha = 0.96f)).clickable { close() }) {
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Surface).padding(16.dp).navigationBarsPadding()) {
            OutlinedTextField(text, { text = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Post") })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = close) { Text("Close") }
                Button(onClick = { if (text.isNotBlank()) model.publish(text, close) }, enabled = !model.busy) { Text("Post") }
            }
        }
    }
}

@Composable
private fun Settings(model: NexlyViewModel, close: () -> Unit) {
    val context = LocalContext.current
    val hz = remember {
        val display = if (Build.VERSION.SDK_INT >= 30) context.display else (context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager).defaultDisplay
        display?.refreshRate?.toInt() ?: 60
    }
    Box(Modifier.fillMaxSize().background(Ink).clickable { close() }) {
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            Text("Settings", color = InkText, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(16.dp))
            Text("Signed in as @${model.session?.account?.handle}", color = Muted)
            Spacer(Modifier.height(8.dp))
            Text("This phone refreshes at $hz Hz. Nexly matches that panel.", color = Muted)
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = { model.signOut(); close() }) { Text("Sign out", color = app.nexly.client.theme.Danger) }
        }
    }
}

@Composable
private fun CapsuleNav(current: String, onPick: (String) -> Unit, modifier: Modifier) {
    val index = tabs.indexOf(current).coerceAtLeast(0)
    val shift by animateFloatAsState(index.toFloat(), spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow), label = "lens")
    var width by remember { mutableIntStateOf(0) }
    Box(modifier.navigationBarsPadding().padding(bottom = 16.dp, start = 24.dp, end = 24.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(Surface)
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
                    .background(Accent),
            )
            Row(Modifier.fillMaxSize()) {
                tabs.forEach { tab ->
                    val icon: ImageVector = icons.getValue(tab)
                    val on = tab == current
                    Box(Modifier.weight(1f).fillMaxSize().clickable { onPick(tab) }, contentAlignment = Alignment.Center) {
                        Icon(icon, tab, tint = if (on) AccentInk else Muted, modifier = Modifier.size(24.dp))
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

package app.nexly.client.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nexly.client.NexlyViewModel
import app.nexly.client.data.Account
import app.nexly.client.data.MediaItem
import app.nexly.client.data.Post
import app.nexly.client.theme.NexlyPalette
import app.nexly.client.theme.NexlyTokens
import coil.compose.AsyncImage
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal fun creatorGallery(posts: List<Post>, filter: String): List<MediaItem> =
    posts.asSequence().flatMap { it.media.asSequence() }.distinctBy { it.url }
        .filter { when (filter) { "Photos" -> !it.isVideo; "Videos" -> it.isVideo; else -> true } }
        .toList()

internal fun creatorRows(posts: List<Post>, tab: String, creator: String, featured: Post?): List<Post> =
    when (tab) {
        "Highlights" -> posts.filter { it.authorId == creator && !it.isReply }
            .sortedByDescending { it.likes.toLong() + it.reposts + it.replies }.take(8)
        "Replies" -> posts.filter { it.isReply }
        "Posts" -> listOfNotNull(featured) + posts.filterNot { it.id == featured?.id || it.isReply }
        else -> emptyList()
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProfileSheet(
    model: NexlyViewModel, palette: NexlyPalette, onReply: (String) -> Unit,
    onThread: (String) -> Unit, onMedia: (MediaItem) -> Unit,
) {
    val id = model.profileId ?: return
    key(id) {
        val account = model.profile
        val look = model.look
        val mine = model.session?.account?.id.orEmpty()
        val context = LocalContext.current
        var tab by rememberSaveable { mutableStateOf("Posts") }
        var filter by rememberSaveable { mutableStateOf("All") }
        val list = rememberLazyListState()
        val peopleTab = tab == "Following" || tab == "Followers"
        val allPosts = model.profilePosts
        val posts by remember(allPosts, model.hidden) {
            derivedStateOf {
                allPosts.filter { it.id !in model.hidden && !model.isMuted(it) }.distinctBy { it.id }
            }
        }
        val featured = posts.firstOrNull { it.id == account?.pinnedPostId }
        val gallery = remember(posts, filter, tab) {
            if (tab == "Media") creatorGallery(posts, filter) else emptyList()
        }
        val rows = remember(posts, tab, featured) { creatorRows(posts, tab, id, featured) }
        val showGallery = LocalOpenGallery.current
        val refresh = {
            if (peopleTab) model.loadPeople(tab.lowercase()) else model.refresh("profile", listId = id)
        }
        BackHandler(enabled = peopleTab) { tab = "Posts" }
        BoxWithConstraints(Modifier.fillMaxSize().background(palette.ink)) {
            val columns = when { maxWidth >= 840.dp -> 4; maxWidth >= 560.dp -> 3; else -> 2 }
            PullToRefreshBox(isRefreshing = model.busy && account != null, onRefresh = refresh) {
                LazyColumn(
                    state = list, modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                    contentPadding = PaddingValues(bottom = 54.dp),
                ) {
                    if (account == null) {
                        item {
                            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 96.dp),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                if (model.busy) CircularProgressIndicator(color = palette.text, strokeWidth = 2.dp)
                                else {
                                    EmptyHint(model.error ?: "This profile is unavailable.", palette)
                                    TextButton(onClick = refresh) { Text("Retry", color = palette.text) }
                                }
                            }
                        }
                    } else {
                        item("creator") {
                            CreatorHeader(account, model, palette, posts, onMedia) { selected ->
                                tab = selected
                                if (selected == "Following" || selected == "Followers") model.loadPeople(selected.lowercase())
                            }
                        }
                        if (model.error != null) item("error") { SocialError(model, palette) }
                        item("sections") {
                            SectionTabs(listOf("Posts", "Media", "Highlights", "About", "Replies"), tab, palette) { tab = it }
                        }
                        when (tab) {
                            "Media" -> {
                                item("filters") {
                                    SectionTabs(listOf("All", "Photos", "Videos"), filter, palette, compact = true) { filter = it }
                                }
                                if (gallery.isEmpty() && !model.busy) item { EmptyHint("No matching media in the posts loaded so far.", palette) }
                                items(gallery.chunked(columns), key = { "gallery-${it.first().url}" }) { group ->
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        group.forEach { photo ->
                                            Thumb(photo, palette, look, Modifier.weight(1f).aspectRatio(1.24f)) {
                                                showGallery?.invoke(gallery, it) ?: onMedia(it)
                                            }
                                        }
                                        repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                            "Following", "Followers" -> {
                                val people = if (tab == "Following") model.following else model.followers
                                item { Text(tab, fontWeight = FontWeight.Bold, color = palette.text, modifier = Modifier.padding(16.dp)) }
                                if (people.isEmpty() && !model.busy) item { EmptyHint(model.error ?: "No accounts to display.", palette) }
                                items(people.distinctBy { it.id }, key = { "person-${it.id}" }) { person ->
                                    Row(Modifier.fillMaxWidth().clickable { model.openProfile(person.id) }
                                        .padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Avatar(person.portrait, person.name, 44.dp, palette)
                                        Column(Modifier.padding(start = 12.dp).weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(person.name, color = palette.text, fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                                                if (person.verified) VerifiedBadge(palette)
                                            }
                                            Text("@${person.handle}", color = palette.muted, fontSize = 13.sp)
                                        }
                                        Icon(Icons.Outlined.ChevronRight, null, tint = palette.muted)
                                    }
                                }
                            }
                            "About" -> item {
                                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
                                    .clip(NexlyTokens.cardShape).background(palette.surface)
                                    .border(1.dp, palette.line, NexlyTokens.cardShape).padding(18.dp)) {
                                    Text("About @${account.handle}", color = palette.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                    if (account.bio.isNotBlank()) {
                                        PostBody(account.bio, palette, 15.sp, Modifier.padding(vertical = 10.dp)) { model.openLink(context, it) }
                                    }
                                    if (account.location.isNotBlank()) DetailLine(Icons.Outlined.LocationOn, account.location, palette)
                                    if (account.joined.isNotBlank()) {
                                        val date = runCatching {
                                            LocalDate.parse(account.joined.take(10)).format(DateTimeFormatter.ofPattern("MMMM yyyy"))
                                        }.getOrDefault(account.joined.take(10))
                                        DetailLine(Icons.Outlined.CalendarToday, "Joined $date", palette)
                                    }
                                    if (account.url.startsWith("https://")) DetailLine(Icons.Outlined.Link, account.url, palette) {
                                        model.openLink(context, account.url)
                                    }
                                    if (model.session?.isLocal == false) DetailLine(Icons.Outlined.OpenInNew, "Open profile on Reddit", palette) {
                                        model.openLink(context, "https://www.reddit.com/user/${account.handle}")
                                    } else DetailLine(Icons.Outlined.PhoneAndroid, "Local profile on this device", palette)
                                }
                            }
                            else -> {
                                if (tab == "Highlights") item {
                                    Text("Most interactions among loaded posts", color = palette.muted, fontSize = 13.sp,
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp))
                                }
                                if (rows.isEmpty() && !model.busy) item { EmptyHint("Nothing in this section yet.", palette) }
                                items(rows, key = { "post-${it.id}" }) { post ->
                                    if (post.id == featured?.id) Row(Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Outlined.PushPin, null, tint = palette.muted, modifier = Modifier.size(15.dp))
                                        Text("Pinned", color = palette.muted, fontSize = 13.sp, modifier = Modifier.padding(start = 5.dp))
                                    }
                                    PostCard(post, palette, look, mine, look.postGap, onReply,
                                        { if (it != id) model.openProfile(it) else list.requestScrollToItem(0) },
                                        onThread, onMedia, model::like, model::repost, model::savePost,
                                        model::hidePost, model::deletePost) { model.openLink(context, it) }
                                }
                            }
                        }
                        if (model.profileMore && !peopleTab && tab != "About") item {
                            TextButton(enabled = !model.busy, modifier = Modifier.fillMaxWidth(),
                                onClick = { model.refresh("profile", listId = id, append = true) }) { Text("Load more posts", color = palette.text) }
                        }
                    }
                }
            }
            val scrolled by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 200 } }
            if (scrolled || account == null) {
                SheetHeading(account?.name ?: "Profile", palette, model::closeProfile)
            } else {
                IconButton(onClick = model::closeProfile, modifier = Modifier.statusBarsPadding().padding(8.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back from profile", tint = Color.White,
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(Color.Black.copy(alpha = .53f)).padding(8.dp))
                }
            }
        }
    }
}

@Composable
private fun CreatorHeader(
    account: Account, model: NexlyViewModel, palette: NexlyPalette, posts: List<Post>,
    onMedia: (MediaItem) -> Unit, onTab: (String) -> Unit,
) {
    val mine = model.session?.account?.id == account.id
    val blocked = account.id in model.blocked
    val watched = account.id in model.watched
    val context = LocalContext.current
    val cover = account.banner?.takeIf { it.isNotBlank() } ?: posts.firstOrNull()?.media?.firstOrNull()?.preview ?: posts.asSequence().filter { it.authorId == account.id }
        .flatMap { it.media.asSequence() }.firstOrNull { !it.isVideo }?.url
    val useArtwork = model.look.profileCover == "artwork" && !cover.isNullOrBlank() &&
        (!model.look.dataSaver || !cover.startsWith("https://"))
    var options by remember { mutableStateOf(false) }
    var prompt by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().padding(bottom = 58.dp).heightIn(min = 220.dp, max = 360.dp).aspectRatio(1.5f).clip(androidx.compose.ui.graphics.RectangleShape)
                .background(Brush.linearGradient(listOf(palette.raised, palette.accent, palette.surface)))) {
                // The fallback remains personal and renders immediately, including offline and Data Saver.
                Canvas(Modifier.fillMaxSize()) {
                    val drift = ((account.id.hashCode() and 255) / 255f - .5f) * .42f
                    val w = size.width
                    val h = size.height
                    repeat(22) { n ->
                        val u = n / 21f
                        val curve = Path().apply {
                            moveTo(-.1f * w, h * (.48f + u * .65f))
                            cubicTo(.25f * w, h * (drift + u * .38f), .54f * w, h * (1.38f - u * .42f), 1.1f * w, h * (drift + .4f * u))
                        }
                        drawPath(curve, palette.text.copy(alpha = .06f + u * .17f), style = Stroke(width = 1.3.dp.toPx()))
                    }
                    drawCircle(palette.surface.copy(alpha = .5f), h * .15f, Offset(w * (.66f + drift), h * .31f))
                }
                if (useArtwork && cover != null) {
                    AsyncImage(mediaRequest(cover), "Cover by @${account.handle}", Modifier.fillMaxSize().clickable(onClickLabel = "View cover") {
                        onMedia(MediaItem("photo", cover, alt = "Cover for @${account.handle}"))
                    }, contentScale = ContentScale.Crop)
                }
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(.45f), Color.Transparent,
                    Color.Transparent, Color.Black.copy(.55f)))))
                Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)) {
                    IconButton(onClick = { options = true }) {
                        Icon(Icons.Outlined.MoreVert, "Profile options", tint = Color.White,
                            modifier = Modifier.size(38.dp).clip(CircleShape).background(Color.Black.copy(.53f)).padding(8.dp))
                    }
                    DropdownMenu(expanded = options, onDismissRequest = { options = false }, containerColor = palette.surface) {
                        DropdownMenuItem(text = { Text("Refresh profile") }, onClick = {
                            options = false; model.refresh("profile", listId = account.id)
                        })
                        if (model.session?.isLocal == false) DropdownMenuItem(text = { Text("Open on Reddit") }, onClick = {
                            options = false; model.openLink(context, "https://www.reddit.com/user/${account.handle}")
                        })
                        if (!mine) {
                            val muted = model.mutes.filter { it.active && it.kind in listOf("user", "handle") &&
                                it.pattern.removePrefix("@").equals(account.handle, ignoreCase = true) }
                            DropdownMenuItem(text = { Text(if (muted.isEmpty()) "Mute in Nexly" else "Unmute in Nexly") }, onClick = {
                                options = false
                                if (muted.isEmpty()) model.muteProfile(account) else muted.forEach { model.toggleMute(it.id) }
                            })
                            DropdownMenuItem(text = { Text("Tag user") }, onClick = {
                                options = false
                                model.setTag(account.handle, "Friend")
                            })
                            if (account.handle.startsWith("r/")) DropdownMenuItem(text = { Text("NSFW: " + if (model.nsfwFor(account.handle)) "on" else "off") }, onClick = {
                                options = false
                                val current = model.nsfwFor(account.handle)
                                model.setNsfwOverride(account.handle, !current)
                            })
                            if (account.handle.startsWith("r/")) DropdownMenuItem(text = { Text("Sort: " + model.subSort(account.handle)) }, onClick = {
                                options = false
                                val next = when (model.subSort(account.handle)) { "hot" -> "new"; "new" -> "top"; else -> "hot" }
                                model.setSubSort(account.handle, next)
                                model.refresh("profile", listId = account.id)
                            })
                            DropdownMenuItem(text = { Text(if (blocked) "Unblock" else "Block", color = palette.danger) }, onClick = {
                                options = false; prompt = if (blocked) "Unblock" else "Block"
                            })
                        }
                    }
                }
            }
            Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.Bottom) {
                Box(Modifier.width(110.dp)) {
                    val portrait = account.portrait
                    Box(Modifier.size(106.dp).clip(CircleShape).background(palette.ink).border(1.5.dp, palette.text.copy(.76f), CircleShape)
                        .then(if (portrait.isNullOrBlank()) Modifier else Modifier.clickable(onClickLabel = "View portrait") {
                            onMedia(MediaItem("photo", portrait, alt = account.name))
                        }).padding(3.dp)) {
                        Avatar(account.portrait, account.name, 100.dp, palette)
                    }
                }
                Spacer(Modifier.weight(1f))
                if (!mine && !blocked) {
                    IconButton(onClick = { prompt = if (watched) "Stop watching" else "Watch" }) {
                        Icon(if (watched) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                            if (watched) "Stop watching on this device" else "Watch on this device",
                            tint = palette.text, modifier = Modifier.size(38.dp).clip(CircleShape).background(palette.raised).padding(9.dp))
                    }
                    Button(
                        onClick = { if (account.youFollow) prompt = "Unfollow" else model.follow(account) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (account.youFollow) palette.raised else palette.accent,
                            contentColor = if (account.youFollow) palette.text else palette.accentInk,
                        ),
                        shape = CircleShape, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
                    ) { Text(if (account.youFollow) "Following" else "Follow", fontWeight = FontWeight.Bold) }
                } else if (blocked) {
                    TextButton(onClick = { prompt = "Unblock" }) { Text("Unblock", color = palette.danger) }
                } else {
                    Text("Your profile", color = palette.muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 14.dp))
                }
            }
        }
        Column(Modifier.padding(horizontal = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(account.name, color = palette.text, fontSize = 25.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f, false))
                if (account.verified) VerifiedBadge(palette)
            }
            Text("@${account.handle}", color = palette.muted, fontSize = 14.sp)
            if (account.bio.isNotBlank()) {
                PostBody(account.bio, palette, 15.sp, Modifier.padding(top = 10.dp)) { model.openLink(context, it) }
            }
            if (account.location.isNotBlank() || account.url.startsWith("https://")) {
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (account.location.isNotBlank()) {
                        Icon(Icons.Outlined.LocationOn, null, tint = palette.muted, modifier = Modifier.size(15.dp))
                        Text(account.location, color = palette.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, false).padding(start = 4.dp, end = 10.dp))
                    }
                    if (account.url.startsWith("https://")) {
                        Icon(Icons.Outlined.Link, null, tint = palette.muted, modifier = Modifier.size(15.dp))
                        Text(account.url.removePrefix("https://"), color = palette.text, fontSize = 13.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false).clickable { model.openLink(context, account.url) }.padding(4.dp))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                listOf("Following" to account.following, "Followers" to account.followers).forEach { (label, count) ->
                    Row(Modifier.weight(1f, false).heightIn(min = 48.dp).clickable { onTab(label) }, verticalAlignment = Alignment.CenterVertically) {
                        Text(compact(count), color = palette.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(if (label == "Followers" && count == 1) "  Follower" else "  $label", color = palette.muted, fontSize = 13.sp)
                    }
                }
            }
        }
    }
    if (prompt.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { prompt = "" },
            title = { Text("$prompt @${account.handle}?") },
            text = {
                Text(when (prompt) {
                    "Watch", "Stop watching" -> "The watch list in Notifications filters posts that have loaded on Home. This only affects Nexly on this device. It sends no push notifications."
                    else -> if (model.session?.isLocal == true) "This only affects your local workspace."
                        else "This changes your Reddit account u/${model.session?.account?.handle.orEmpty()}."
                })
            },
            confirmButton = {
                TextButton(onClick = {
                    when (prompt) {
                        "Watch", "Stop watching" -> model.toggleWatch(account.id)
                        "Block", "Unblock" -> model.blockProfile(account)
                        "Unfollow" -> if (account.youFollow) model.follow(account)
                    }
                    prompt = ""
                }) { Text(prompt, color = palette.text) }
            },
            dismissButton = { TextButton(onClick = { prompt = "" }) { Text("Cancel", color = palette.text) } },
        )
    }
}

@Composable
private fun DetailLine(icon: ImageVector, label: String, palette: NexlyPalette, open: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().then(if (open != null) Modifier.clickable(onClick = open) else Modifier)
        .heightIn(min = if (open != null) 48.dp else 36.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = palette.muted, modifier = Modifier.size(18.dp))
        Text(label, color = if (open != null) palette.text else palette.muted,
            modifier = Modifier.padding(start = 10.dp), fontSize = 14.sp)
    }
}

@Composable
private fun SectionTabs(labels: List<String>, tab: String, palette: NexlyPalette, compact: Boolean = false, onPick: (String) -> Unit) {
    LazyRow(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 4.dp)) {
        items(labels, key = { it }) { label ->
            val selected = tab == label
            Box(
                Modifier.heightIn(min = 48.dp).clip(CircleShape)
                    .selectable(selected, role = Role.Tab) { onPick(label) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (selected) palette.accentInk else palette.text,
                    fontSize = if (compact) 12.sp else 14.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.clip(CircleShape)
                        .background(if (selected) palette.accent else if (compact) palette.raised else Color.Transparent)
                        .padding(horizontal = 13.dp, vertical = 9.dp))
            }
        }
    }
}

@Composable
private fun EmptyHint(text: String, palette: NexlyPalette) {
    Text(text, color = palette.muted, fontSize = 14.sp, modifier = Modifier.fillMaxWidth().padding(16.dp)
        .clip(NexlyTokens.cardShape).background(palette.surface).border(1.dp, palette.line, NexlyTokens.cardShape).padding(20.dp))
}

@Composable
private fun SheetHeading(title: String, palette: NexlyPalette, close: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(palette.ink.copy(alpha = .96f)).statusBarsPadding()
        .padding(horizontal = 6.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = close) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = palette.text) }
        Text(title, color = palette.text, fontSize = 19.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SocialError(model: NexlyViewModel, palette: NexlyPalette) {
    model.error?.let { message ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(NexlyTokens.buttonShape)
            .background(palette.surface).padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(message, color = palette.danger, modifier = Modifier.weight(1f), fontSize = 13.sp)
            IconButton(onClick = model::dismissError) {
                Icon(Icons.Outlined.Close, "Dismiss", tint = palette.text, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
internal fun ThreadSheet(
    model: NexlyViewModel, palette: NexlyPalette, onReply: (String) -> Unit,
    onAuthor: (String) -> Unit, onMedia: (MediaItem) -> Unit,
) {
    val context = LocalContext.current
    val id = model.threadId ?: return
    Column(Modifier.fillMaxSize().background(palette.ink)) {
        SheetHeading("Conversation", palette, model::closeThread)
        var sort by remember { mutableStateOf("best") }
        var collapsed by remember { mutableStateOf(setOf<String>()) }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("best", "top", "new", "controversial").forEach { s ->
                FilterChip(sort == s, { sort = s }, label = { Text(s.replaceFirstChar { it.uppercase() }) })
            }
            FilterChip(false, { collapsed = emptySet() }, label = { Text("Expand all") })
        }
        SocialError(model, palette)
        val visible = model.thread.filter { it.id !in collapsed }
        key(id, sort, collapsed) {
            Feed(visible, model.busy, false, palette, model.look, model.session?.account?.id.orEmpty(), model.hidden,
                { model.refresh("thread", listId = id) }, {}, onReply, onAuthor,
                { target -> if (target != id) model.openThread(target) }, onMedia,
                model::like, model::repost, model::savePost, model::hidePost, model::deletePost,
                { model.openLink(context, it) }, Modifier.weight(1f))
        }
    }
}

@Composable
internal fun ListSheet(
    model: NexlyViewModel, palette: NexlyPalette, onReply: (String) -> Unit, onAuthor: (String) -> Unit,
    onThread: (String) -> Unit, onMedia: (MediaItem) -> Unit,
) {
    val context = LocalContext.current
    val id = model.listId ?: return
    Column(Modifier.fillMaxSize().background(palette.ink)) {
        SheetHeading(model.listTitle, palette, model::closeList)
        SocialError(model, palette)
        key(id) {
            Feed(model.listPosts, model.busy, model.listMore, palette, model.look,
                model.session?.account?.id.orEmpty(), model.hidden,
                { model.refresh("list", listId = id) }, { model.refresh("list", listId = id, append = true) },
                onReply, onAuthor, onThread, onMedia,
                model::like, model::repost, model::savePost, model::hidePost, model::deletePost,
                { model.openLink(context, it) }, Modifier.weight(1f))
        }
    }
}

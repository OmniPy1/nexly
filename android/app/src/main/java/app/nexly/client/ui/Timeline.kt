package app.nexly.client.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nexly.client.NexlyViewModel
import app.nexly.client.data.Account
import app.nexly.client.data.MediaItem
import app.nexly.client.data.Post
import app.nexly.client.data.Session
import app.nexly.client.theme.NexlyPalette

@Composable
internal fun TopBar(me: Account, local: Boolean, tab: String, p: NexlyPalette,
                    pick: (String) -> Unit, profile: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(start = 17.dp, end = 9.dp, top = 6.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (tab == "home") {
            NexlyMark(p, Modifier.size(29.dp))
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(if (tab == "home") "Nexly" else title(tab), color = p.text, fontSize = 25.sp,
                fontWeight = FontWeight.Bold, letterSpacing = (-.9).sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            Text(if (local) "Local · ${me.name}" else "@${me.handle}", fontSize = 11.sp, lineHeight = 14.sp, color = p.muted,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = { pick(if (tab == "search") "home" else "search") }) {
            Icon(if (tab == "search") Icons.Outlined.Home else Icons.Outlined.Search,
                if (tab == "search") "Return home" else "Search posts", tint = p.text)
        }
        IconButton(onClick = { pick("labs") }) { Icon(Icons.Outlined.Layers, "Nexly Labs", tint = p.text) }
        Box {
            IconButton(onClick = { menu = true }, modifier = Modifier.semantics { contentDescription = "Account and shortcuts" }) {
                Avatar(me.portrait, me.name, 34.dp, p)
            }
            DropdownMenu(menu, onDismissRequest = { menu = false }, containerColor = p.surface,
                shape = RoundedCornerShape(21.dp)) {
                DropdownMenuItem(text = { Text(me.name, fontWeight = FontWeight.Bold) },
                    leadingIcon = { Avatar(me.portrait, me.name, 26.dp, p) }, onClick = { menu = false; profile() })
                HorizontalDivider(color = p.line)
                listOf("saved" to Icons.Outlined.BookmarkBorder, "lists" to Icons.Outlined.List,
                    "trends" to Icons.Outlined.Whatshot, "messages" to Icons.Outlined.MailOutline, // badge: model.unreadCount
                    "labs" to Icons.Outlined.Tune).forEach { (id, icon) ->
                    DropdownMenuItem(text = { Text(if (id == "labs") "Accounts & Labs" else title(id)) },
                        leadingIcon = { Icon(icon, null, tint = p.text) }, onClick = { menu = false; pick(id) })
                }
            }
        }
    }
}

@Composable
internal fun Sidebar(me: Account, local: Boolean, tab: String, p: NexlyPalette, pick: (String) -> Unit, profile: () -> Unit) {
    Column(Modifier.width(214.dp).navigationBarsPadding().padding(14.dp)
        .verticalScroll(rememberScrollState()).clip(RoundedCornerShape(26.dp)).background(p.surface).padding(12.dp)) {
        Column(Modifier.fillMaxWidth().clickable(onClick = profile).padding(10.dp)) {
            Avatar(me.portrait, me.name, 44.dp, p)
            Text(me.name, color = p.text, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            Text(if (local) "On device" else "@${me.handle}", color = p.muted, fontSize = 13.sp)
        }
        HorizontalDivider(color = p.line)
        listOf("home", "search", "media", "trends", "alerts", "messages", "lists", "saved", "labs").forEach {
            Text(title(it), color = if (tab == it) p.accent else p.text,
                fontWeight = if (it == tab) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.fillMaxWidth().bounce { pick(it) }.padding(12.dp))
        }
    }
}

@Composable
private fun Stories(model: NexlyViewModel, session: Session, p: NexlyPalette, open: (String) -> Unit) {
    val fromHome = model.home.asSequence().filter { it.authorId.isNotBlank() && it.authorId != session.account.id &&
        it.id !in model.hidden && !model.isMuted(it) }.distinctBy { it.authorId }.take(18).toList()
    val users = if (model.following.isNotEmpty()) model.following.take(18).map { 
        Post(id = it.id, authorId = it.handle, authorName = it.name, authorHandle = it.handle, authorPortrait = it.portrait, text = "")
    } else fromHome
    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        item {
            Portrait(session.account.portrait, "You", p, true) { open(session.account.id) }
        }
        items(users, key = { it.authorId }) { post ->
            Portrait(post.authorPortrait, post.authorName.ifBlank { post.authorHandle }.substringBefore(" "), p, false) {
                open(post.authorId)
            }
        }
    }
}

@Composable
private fun Portrait(url: String?, name: String, p: NexlyPalette, self: Boolean, click: () -> Unit) {
    Column(Modifier.width(67.dp).clip(RoundedCornerShape(17.dp)).bounce(click),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(56.dp).clip(CircleShape).padding(2.dp)) {
            if (self && url.isNullOrBlank()) Box(
                Modifier.size(52.dp).clip(CircleShape).background(p.raised), contentAlignment = Alignment.Center
            ) { Icon(Icons.Outlined.PersonOutline, null, tint = p.text, modifier = Modifier.size(27.dp)) }
            else Avatar(url, name, 52.dp, p)
        }
        Text(name, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = p.text, modifier = Modifier.padding(top = 5.dp))
    }
}

@Composable
private fun Filters(choices: List<Pair<String, String>>, selectedId: String, p: NexlyPalette, select: (String) -> Unit) {
    LazyRow(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(choices, key = { it.first }) { (id, label) ->
            val on = selectedId == id
            Box(Modifier.clip(CircleShape)
                .background(if (on) p.accent.copy(if (p.dark) .22f else .15f) else p.ink.copy(.12f))
                .border(1.dp, if (on) p.accent.copy(.4f) else p.line.copy(.34f), CircleShape)
                .semantics { selected = on }.bounce { select(id) }
                .padding(horizontal = 16.dp, vertical = 15.dp)) {
                Text(label, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    color = if (on) p.text else p.muted, fontSize = 14.sp, lineHeight = 18.sp)
            }
        }
    }
}

@Composable
internal fun Timeline(
    model: NexlyViewModel, session: Session, tab: String, p: NexlyPalette,
    search: String, editSearch: (String) -> Unit, submit: (String) -> Unit, pick: (String) -> Unit,
    onReply: (String) -> Unit, onAuthor: (String) -> Unit, onMedia: (MediaItem) -> Unit,
) {
    val context = LocalContext.current
    val look = model.look
    val feed = model.activeFeed
    var collection by rememberSaveable { mutableStateOf("All") }
    var watched by rememberSaveable { mutableStateOf(false) }
    val local = session.isLocal
    val bottom = (look.navLift + look.navHeight + 78).dp
    val refresh: (Boolean) -> Unit = { append ->
        when {
            tab == "home" && feed != null -> model.refresh("feed", feed.query, append = append)
            tab == "media" || tab == "alerts" && watched -> model.refresh("home", append = append)
            else -> model.refresh(tab, append = append)
        }
    }
    val emptySearch = model.searchQuery.isBlank() || search.isBlank()
    Column(Modifier.fillMaxSize().enter(tab)) {
        when (tab) {
            "messages" -> {
                LaunchedEffect(Unit) { if (!local) model.refresh("alerts") }
                if (local || model.alerts.isEmpty()) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(26.dp).padding(bottom = bottom),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.MailOutline, null, tint = p.accent, modifier = Modifier.size(52.dp))
                        Text("Messages", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = p.text,
                            modifier = Modifier.padding(vertical = 12.dp))
                        Text(if (local) "Local profiles stay on this device."
                            else if (model.busy) "Loading your Reddit inbox…"
                            else "No messages yet. Open Reddit for the full inbox.",
                            textAlign = TextAlign.Center, color = p.muted)
                        if (!local) Button(onClick = { model.openLink(context, "https://www.reddit.com/message/inbox") }, modifier = Modifier.padding(top = 18.dp)) {
                            Text("Open on Reddit")
                        }
                    }
                    return@Column
                }
            }
            "lists" -> {
                LazyColumn(contentPadding = PaddingValues(16.dp, 10.dp, 16.dp, bottom), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        TextButton(onClick = { model.refresh("lists") }) { Text("Refresh communities") }
                        if (model.lists.isEmpty()) Text(if (model.busy) "Loading communities…" else "No communities yet. Join some on Reddit.", color = p.muted)
                    }
                    items(model.lists, key = { it.id }) { list ->
                        SettingsCard(p) { SettingsNavRow(list.name, list.description, Icons.Outlined.List, p) { model.openList(list) } }
                    }
                }
                return@Column
            }
            "trends" -> { TrendsTab(model, p, submit); return@Column }
            "search" -> {
                OutlinedTextField(search, { editSearch(it.take(512)) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    colors = fieldColors(p), shape = CircleShape,
                    placeholder = { Text(if (local) "Search on this device" else "Search Reddit") },
                    leadingIcon = { IconButton(onClick = { if (search.isNotBlank()) submit(search.trim()) }) {
                        Icon(Icons.Outlined.Search, "Run search")
                    } },
                    trailingIcon = { if (search.isNotEmpty()) IconButton(onClick = { editSearch("") }) {
                        Icon(Icons.Outlined.Close, "Clear query")
                    } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { if (search.isNotBlank()) submit(search.trim()) }))
                if (emptySearch) {
                    if (model.searchHistory.isNotEmpty()) {
                        LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(model.searchHistory) { q ->
                                InputChip(false, onClick = { submit(q) }, label = { Text(q.take(36)) })
                            }
                        }
                    }
                    TrendsTab(model, p, submit)
                    return@Column
                }
                Filters(listOf("Latest","Top","People","Media").map { it to it }, model.searchFilter, p, model::pickSearchFilter)
                if (model.searchFilter == "People") {
                    LazyColumn(contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, bottom)) {
                        if (model.foundPeople.isEmpty()) item { Text(if (model.busy) "Searching…" else "No matching creators", color = p.muted) }
                        items(model.foundPeople, key = { it.id }) { a ->
                            Row(Modifier.fillMaxWidth().bounce { onAuthor(a.id) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Avatar(a.portrait, a.name, 48.dp, p)
                                Column(Modifier.padding(start = 12.dp)) {
                                    Text(a.name, color = p.text, fontWeight = FontWeight.Bold)
                                    Text("@${a.handle}", color = p.muted, fontSize = 13.sp)
                                }
                            }
                        }
                        if (model.foundMore) item { TextButton(onClick = { refresh(true) }) { Text("Load more") } }
                    }
                    return@Column
                }
            }
            "saved" -> if (look.smartCollections) {
                Filters(listOf("All", "Photos", "Videos", "Links").map { it to it }, collection, p) { collection = it }
            }
            "alerts" -> {
                Filters(listOf("mentions" to "Mentions", "replies" to "Replies", "watch" to "Watching"),
                    if (watched) "watch" else model.alertsKind, p) {
                    watched = it == "watch"
                    if (!watched) model.pickAlertsKind(it)
                }
                Text(if (watched) "Posts in your timeline from creators you marked with the bell."
                    else if (local) "Mentions of @${session.account.handle} on this device."
                    else "Mentions and replies from Reddit.",
                    color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp))
            }
        }
        val raw = when (tab) {
            "search" -> model.found to model.foundMore
            "media" -> model.home.filter { it.media.isNotEmpty() } to model.homeMore
            "alerts", "messages" -> if (watched) model.home.filter { it.authorId in model.watched } to model.homeMore
                else model.alerts to model.alertsMore
            "saved" -> {
                val rows = when (look.saveTarget) {
                    "local" -> model.localSaves
                    "both" -> (model.saved + model.localSaves).distinctBy { it.id }
                    else -> model.saved
                }
                rows.filter { post -> when (if (look.smartCollections) collection else "All") {
                    "Photos" -> post.media.any { !it.isVideo }
                    "Videos" -> post.media.any { it.isVideo }
                    "Links" -> post.text.contains("https://")
                    else -> true
                } } to model.savedMore
            }
            else -> if (feed != null) model.feedPosts to model.feedMore else model.home to model.homeMore
        }
        val (posts, more) = raw.first.filter { model.passesFilters(it) } to raw.second
        val header: (@Composable () -> Unit)? = if (tab != "home") null else {
            {
                if (!look.hideStories) Stories(model, session, p, onAuthor)
                val choices = listOf("home" to "Following", "trends" to "Trending", "lists" to "Lists") +
                    model.feeds.map { it.id to it.name }
                Filters(choices, feed?.id ?: "home", p) { action ->
                    when (action) {
                        "trends", "lists" -> pick(action)
                        "home" -> model.openFeed(null)
                        else -> model.openFeed(model.feeds.firstOrNull { it.id == action })
                    }
                }
                HorizontalDivider(color = p.line.copy(.6f))
            }
        }
        key(if (tab == "home") feed?.id else if (tab == "search") model.searchQuery else tab) {
            Feed(posts, model.busy, more, p, look, session.account.id, model.hidden,
                { refresh(false) }, { refresh(true) }, onReply, onAuthor, model::openThread, onMedia,
                model::like, model::repost, model::savePost, model::hidePost, model::deletePost,
                { model.openLink(context, it) }, Modifier.weight(1f), header)
        }
    }
}

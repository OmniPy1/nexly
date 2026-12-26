package app.nexly.client.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nexly.client.NexlyViewModel
import app.nexly.client.theme.NexlyPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun SmartStudio(model: NexlyViewModel, p: NexlyPalette, onSaved: () -> Unit, close: () -> Unit) {
    val look = model.look
    val posts = remember(model.localSaves, model.saved, model.mutes, model.hidden, model.blocked, look.saveTarget) {
        val source = when (look.saveTarget) {
            "local" -> model.localSaves
            "x" -> model.saved
            else -> model.localSaves + model.saved
        }
        source.asSequence().distinctBy { it.id }.filter {
            it.id !in model.hidden && !model.isMuted(it) && !it.isProtected && it.authorId !in model.blocked
        }.take(100).associateBy { it.id }
    }
    val scope = rememberCoroutineScope()
    var topics by remember(posts) { mutableStateOf<List<SavedTopic>?>(null) }
    var working by remember(posts) { mutableStateOf(false) }
    StudioGroup("Collections", p) {
        SettingsSwitchRow("Smart collections", "Filter Saved by photos, videos and links.", look.smartCollections, p) {
            model.updateLook(look.copy(smartCollections = it))
        }
        StudioButton("Open Saved", p, click = onSaved)
    }
    StudioGroup("On-device topics", p) {
        StudioNote("Group up to 100 loaded saves by words they share. The analysis stays on this device. The groups disappear when you leave this page.", p)
        if (posts.size < 2) StudioNote("Open Saved to load bookmarks. At least two visible posts with related text are needed.", p)
        else {
            StudioButton(if (working) "Grouping…" else "Find topics in ${posts.size} saves", p, !working) {
                working = true
                scope.launch {
                    topics = withContext(Dispatchers.Default) { SavedTopics.group(posts.values.map { it.id to it.text }) }
                    working = false
                }
            }
        }
        topics?.let { results ->
            if (results.isEmpty()) StudioNote("No recurring topics found in these posts.", p)
            results.forEach { group ->
                var expanded by remember(group) { mutableStateOf(false) }
                TextButton(onClick = { expanded = !expanded }) {
                    Text(group.words.joinToString(" · ") + "  (${group.ids.size})", color = p.text, fontWeight = FontWeight.SemiBold)
                }
                if (expanded) group.ids.mapNotNull { posts[it] }.forEach { post ->
                    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Open conversation") {
                        close()
                        model.openThread(post.id)
                    }.padding(vertical = 9.dp)) {
                        StudioNote("@${post.authorHandle}", p)
                        Text(post.text, maxLines = 3, overflow = TextOverflow.Ellipsis, color = p.text, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun OrganizationStudio(
    model: NexlyViewModel, p: NexlyPalette, onSaved: () -> Unit, onDrafts: () -> Unit,
) {
    val look = model.look
    SettingsCard(p) {
        SettingsNavRow("Saved", "Open bookmarks and collections", Icons.Outlined.BookmarkBorder, p, onSaved)
        SettingsDivider(p)
        SettingsNavRow("Drafts", "${model.drafts.size} on this device · Open composer", Icons.Outlined.Edit, p, onDrafts)
    }
    if (model.session?.isLocal == false) StudioGroup("Bookmarks", p) {
        StudioChoice("Save destination", look.saveTarget, p, listOf("x", "local", "both")) {
            model.updateLook(look.copy(saveTarget = it))
        }
        StudioNote("Protected posts can only be bookmarked on X. Changing this setting keeps existing saves in place.", p)
    }
    StudioGroup("Saved searches", p) { FeedsPanel(model, p) }
    if (model.searchHistory.isNotEmpty()) StudioGroup("Search history", p) {
        StudioNote("Add a recent search to your Home shortcuts.", p)
        model.searchHistory.forEach { query ->
            val saved = model.feeds.any { it.query == query && !it.mediaOnly }
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(query, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis, color = p.text)
                if (saved) StudioNote("Saved", p)
                else TextButton(onClick = { model.addFeed(query.take(40), query, false) }) { Text("Add", color = p.text) }
            }
        }
        TextButton(onClick = model::clearSearchHistory) { Text("Clear history", color = p.danger) }
    }
}

package app.nexly.client.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import app.nexly.client.ui.Avatar
import app.nexly.client.ui.fieldColors
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nexly.client.NexlyViewModel
import app.nexly.client.data.Post
import app.nexly.client.theme.NexlyPalette
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@Composable
internal fun Composer(model: NexlyViewModel, p: NexlyPalette, initialReply: String?, initialQuote: String?, quote: Post?, close: () -> Unit) {
    val session = model.session ?: return
    val me = session.account
    var subreddit by rememberSaveable { mutableStateOf("test") }
    var text by rememberSaveable { mutableStateOf("") }
    var draftId by rememberSaveable { mutableStateOf<String?>(null) }
    var reply by rememberSaveable { mutableStateOf(initialReply) }
    var quoteId by rememberSaveable { mutableStateOf(initialQuote) }
    var image by remember { mutableStateOf<ByteArray?>(null) }
    var clip by remember { mutableStateOf<android.net.Uri?>(null) }
    val attached = image != null || clip != null
    var mime by remember { mutableStateOf("image/jpeg") }
    var alt by remember { mutableStateOf("") }
    val clipPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { selected ->
        if (session.isLocal && selected?.scheme == "content") {
            clip = selected
            image = null
            alt = ""
        }
    }
    var picking by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var askClose by remember { mutableStateOf(false) }
    val busy = picking || model.publishing
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        picking = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                        val out = ByteArrayOutputStream()
                        val buffer = ByteArray(16384)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            require(out.size() + n <= 5_000_000)
                            out.write(buffer, 0, n)
                        }
                        out.toByteArray()
                    }
                    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                    val type = requireNotNull(options.outMimeType)
                    require(options.outWidth > 0 && options.outHeight > 0 && type in setOf("image/png", "image/jpeg", "image/webp"))
                    bytes to type
                }
            }
            result.onSuccess { clip = null; image = it.first; mime = it.second; alt = "" }
                .onFailure { model.say("Choose a JPEG, PNG or WebP photo under 5 MB.") }
            picking = false
        }
    }
    val leave: () -> Unit = {
        if (text.isNotBlank()) {
            model.saveDraft(text, reply, quoteId, draftId, me.id)
            model.say("Text saved to drafts")
        }
        close()
    }
    val back: () -> Unit = { if (!busy) { if (attached) askClose = true else leave() } }
    BackHandler(onBack = back)
    val send: () -> Unit = {
        val body = if (session.isLocal || reply != null) text else "r/${subreddit.trim().removePrefix("r/")}\n$text"
        model.publish(body, reply, quoteId, draftId, image, mime, alt, me.id, clip = clip, done = close)
    }
    val count = text.codePointCount(0, text.length)
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberScrollState())
        .padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back, enabled = !busy) { Icon(Icons.Outlined.Close, "Close composer") }
            Text(when { reply != null -> "Reply"; quoteId != null -> "Quote post"; else -> "New post" },
                color = p.text, fontWeight = FontWeight.Bold, fontSize = 21.sp, modifier = Modifier.weight(1f))
            Button(enabled = !busy && count <= 280 && (text.isNotBlank() || attached),
                onClick = { if (session.isLocal) send() else confirm = true }) { Text(if (session.isLocal) "Post locally" else "Post") }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Avatar(me.portrait, me.name, 40.dp, p)
            Column {
                Text(me.name, color = p.text, fontWeight = FontWeight.Bold)
                Text(if (session.isLocal) "Only on this device" else "u/${me.handle} on Reddit", color = p.muted, fontSize = 13.sp)
            }
        }
        if (reply != null || quoteId != null) {
            Text(when {
                reply != null -> "Replying to post $reply"
                quote != null && quote.id == quoteId -> "@${quote.authorHandle} · ${quote.text}"
                else -> "Quoting post $quoteId"
            }, color = p.muted, maxLines = 4, fontSize = 14.sp)
        }
        if (!session.isLocal && reply == null) OutlinedTextField(subreddit, { subreddit = it.take(40) },
            enabled = !busy, singleLine = true, modifier = Modifier.fillMaxWidth(),
            label = { Text("Subreddit") }, placeholder = { Text("r/test") }, colors = fieldColors(p),
            shape = RoundedCornerShape(22.dp))
        OutlinedTextField(text, { text = it.take(2048) }, enabled = !busy, modifier = Modifier.fillMaxWidth(),
            minLines = 4, maxLines = 10, placeholder = { Text(if (session.isLocal) "What\'s on your mind?" else "Title") }, colors = fieldColors(p),
            shape = RoundedCornerShape(22.dp))
        image?.let {
            AsyncImage(it, alt.ifBlank { "Selected photo" }, Modifier.fillMaxWidth().heightIn(max = 240.dp).clip(RoundedCornerShape(18.dp)))
            OutlinedTextField(alt, { alt = it.take(1000) }, enabled = !busy, label = { Text("Describe the photo") },
                modifier = Modifier.fillMaxWidth(), colors = fieldColors(p))
        }
        clip?.let {
            Text("MP4 selected · saved privately when posted", color = p.muted, fontSize = 14.sp)
            OutlinedTextField(alt, { alt = it.take(1000) }, enabled = !busy, label = { Text("Describe the video") },
                modifier = Modifier.fillMaxWidth(), colors = fieldColors(p))
        }
        if (!attached) {
            Row {
                TextButton(enabled = !busy, onClick = { picker.launch("image/*") }) { Text("Add photo") }
                TextButton(enabled = !busy, onClick = { clipPicker.launch("video/mp4") }) { Text("Add video") }
                TextButton(enabled = !busy, onClick = { picker.launch("image/gif") }) { Text("GIF") }
                TextButton(enabled = !busy, onClick = {
                    val clip = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                    val item = clip?.primaryClip?.getItemAt(0)
                    val uri = item?.uri
                    if (uri != null && uri.toString().contains("gif", true)) picker.launch("image/gif")
                    else model.say("Copy a GIF from your keyboard first, then tap here.")
                }) { Text("Paste GIF") }
            }
            RecentMediaStrip { uri -> picker.launch("image/*") }
            Text("One photo up to 5 MB, one MP4 up to 128 MB, or pick a GIF.", color = p.muted, fontSize = 13.sp)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (clip != null) TextButton(enabled = !busy, onClick = { clip = null; alt = "" }) {
                Text("Remove video")
            } else if (!session.isLocal || attached) TextButton(onClick = { if (image == null) picker.launch("image/*") else { image = null; alt = "" } }, enabled = !busy) {
                Text(if (image == null) "Add photo" else "Remove photo")
            }
            TextButton(onClick = back, enabled = !busy && text.isNotBlank()) { Text("Save draft") }
            Spacer(Modifier.weight(1f))
            Text("$count/280", color = if (count > 280) p.danger else p.muted)
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (!session.isLocal) Text("Count is approximate for links and emoji. Pick a subreddit, then a title. The first line starting with r/ sets the community.", color = p.muted, fontSize = 13.sp)
        model.error?.let { Text(it, color = p.danger) }
        if (model.drafts.isNotEmpty() && text.isBlank() && !attached && reply == null && quoteId == null && !busy) {
            Text("Drafts", color = p.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            model.drafts.forEach { draft ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.surface).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(draft.text, maxLines = 3, color = p.text, modifier = Modifier.weight(1f).clickable {
                        text = draft.text
                        draftId = draft.id
                        reply = draft.replyTo
                        quoteId = draft.quoteOf
                    }.padding(8.dp))
                    TextButton(onClick = { model.deleteDraft(draft.id) }) { Text("Delete", color = p.danger) }
                }
            }
        }
    }
    if (confirm) ConfirmStudio("Post as @${me.handle}?", "This sends the post and any attached photo to X.", "Post to X",
        { confirm = false }) { confirm = false; send() }
    if (askClose) ConfirmStudio("Remove the attachment?", "Drafts keep the text only. The original stays on your device.",
        "Close", { askClose = false }) { askClose = false; leave() }
}


@Composable
private fun RecentMediaStrip(onPick: (android.net.Uri) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val recent = remember {
        runCatching {
            val proj = arrayOf(android.provider.MediaStore.Images.Media._ID)
            context.contentResolver.query(
                android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                proj, null, null, "${android.provider.MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { c ->
                val out = mutableListOf<android.net.Uri>()
                val id = c.getColumnIndexOrThrow(android.provider.MediaStore.Images.Media._ID)
                var n = 0
                while (c.moveToNext() && n < 12) {
                    out.add(android.content.ContentUris.withAppendedId(
                        android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(id)))
                    n++
                }
                out
            } ?: emptyList()
        }.getOrDefault(emptyList())
    }
    if (recent.isEmpty()) return
    androidx.compose.foundation.lazy.LazyRow(
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
    ) {
        items(recent.size) { i ->
            coil.compose.AsyncImage(
                recent[i], null,
                Modifier.size(64.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                    .clickable { onPick(recent[i]) }
            )
        }
    }
}

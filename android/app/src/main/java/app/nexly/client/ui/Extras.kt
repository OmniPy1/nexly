package app.nexly.client.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import app.nexly.client.NexlyViewModel
import app.nexly.client.data.Look
import app.nexly.client.data.MediaItem
import app.nexly.client.data.Post
import app.nexly.client.theme.NexlyPalette

/** Per-device motion: springy and bouncy on capable phones, calmer on low-RAM ones. */
data class Motion(val stiffness: Float, val damping: Float) {
    fun <T> spec() = spring<T>(dampingRatio = damping, stiffness = stiffness)
}

fun motionFor(look: Look): Motion = when {
    look.reduceMotion -> Motion(Spring.StiffnessHigh, Spring.DampingRatioNoBouncy)
    look.lowRam || look.smoothness == "calm" -> Motion(460f, Spring.DampingRatioNoBouncy)
    look.smoothness == "fluid" -> Motion(510f, 0.67f)
    else -> Motion(355f, 0.83f)
}

val LocalMotion = staticCompositionLocalOf { Motion(Spring.StiffnessMediumLow, Spring.DampingRatioMediumBouncy) }
/** Opens the DownloadSheet for any media item, from anywhere in the tree. */
val LocalDownload = staticCompositionLocalOf<(MediaItem) -> Unit> { {} }
/** Post-level extras: quote and share-as-image. */
val LocalQuote = staticCompositionLocalOf<(Post) -> Unit> { {} }
val LocalShare = staticCompositionLocalOf<(Post) -> Unit> { {} }
val LocalUserTags = staticCompositionLocalOf<List<app.nexly.client.data.UserTag>> { emptyList() }
val LocalMuted = staticCompositionLocalOf<(Post) -> Boolean> { { false } }
/** True when the user wants tap feedback. */
val LocalHaptics = staticCompositionLocalOf { true }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrendsTab(model: NexlyViewModel, palette: NexlyPalette, onSearch: (String) -> Unit) {
    LaunchedEffect(Unit) { model.loadTrends() }
    PullToRefreshBox(isRefreshing = model.busy && model.trendsReady, onRefresh = { model.loadTrends(force = true) }, modifier = Modifier.fillMaxSize()) {
        if (!model.trendsReady) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = palette.accent) }
        } else {
            LazyColumn(Modifier.navigationBarsPadding(), contentPadding = PaddingValues(bottom = (model.look.navHeight + model.look.navLift + 60).dp)) {
                item {
                    Text(
                        when {
                            model.trends.isEmpty() -> "No trends available"
                            model.trendsLive -> "Trending on Reddit"
                            model.session?.isLocal == true -> "Trending on this device"
                            else -> "Search suggestions"
                        },
                        color = palette.muted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }
                itemsIndexed(model.trends, key = { i, t -> "$i:${t.name}" }) { index, trend ->
                    var shown by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { shown = true }
                    val rise by animateFloatAsState(if (shown || model.look.reduceMotion) 0f else 40f, LocalMotion.current.spec(), label = "rise")
                    Row(
                        Modifier.fillMaxWidth().graphicsLayer { translationY = rise; alpha = (1f - rise / 40f).coerceIn(0f, 1f) }
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(20.dp)).background(palette.surface)
                            .bounce { onSearch(trend.query) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${index + 1}", color = palette.accent, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 14.dp))
                        Column(Modifier.weight(1f)) {
                            if (trend.context.isNotBlank()) Text(trend.context, color = palette.muted, fontSize = 12.sp)
                            Text(trend.name, color = palette.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            if (trend.postCount.isNotBlank()) Text(trend.postCount, color = palette.muted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MutesPanel(model: NexlyViewModel, palette: NexlyPalette) {
    var pattern by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("word") }
    Text("Posts that match are hidden everywhere, on this phone only.", color = palette.muted, fontSize = 13.sp)
    OutlinedTextField(pattern, { pattern = it.take(120) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp), placeholder = { Text("Word, @handle or regex") }, singleLine = true, colors = fieldColors(palette))
    Row(verticalAlignment = Alignment.CenterVertically) {
        ChoiceRow(listOf("word", "user", "regex"), kind, palette) { kind = it }
    }
    TextButton(enabled = pattern.isNotBlank(), onClick = { val count = model.mutes.size; model.addMute(pattern, kind); if (model.mutes.size > count) pattern = "" }) { Text("Add mute rule", color = palette.accent) }
    model.mutes.forEach { rule ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${rule.kind}: ${rule.pattern}", color = if (rule.active) palette.text else palette.muted, modifier = Modifier.weight(1f))
            Switch(rule.active, { model.toggleMute(rule.id) }, colors = switchColors(palette))
            TextButton(onClick = { model.removeMute(rule.id) }) { Text("Remove", color = palette.danger) }
        }
    }
}

@Composable
fun FeedsPanel(model: NexlyViewModel, palette: NexlyPalette) {
    var name by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var mediaOnly by remember { mutableStateOf(false) }
    Text("A custom feed is a saved search that gets its own chip on Home.", color = palette.muted, fontSize = 13.sp)
    OutlinedTextField(name, { name = it.take(48) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp), placeholder = { Text("Name, e.g. Android dev") }, singleLine = true, colors = fieldColors(palette))
    OutlinedTextField(query, { query = it.take(500) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp), placeholder = { Text("Search, e.g. #AndroidDev") }, singleLine = true, colors = fieldColors(palette))
    LabToggle("Only posts with media", mediaOnly, palette) { mediaOnly = it }
    TextButton(enabled = name.isNotBlank() && query.isNotBlank(), onClick = { val count = model.feeds.size; model.addFeed(name.trim(), query.trim(), mediaOnly); if (model.feeds.size > count) { name = ""; query = "" } }) { Text("Add feed", color = palette.accent) }
    model.feeds.forEach { feed ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(feed.name, color = palette.text)
                Text(feed.query + if (feed.mediaOnly) " · media" else "", color = palette.muted, fontSize = 12.sp)
            }
            TextButton(onClick = { model.removeFeed(feed.id) }) { Text("Remove", color = palette.danger) }
        }
    }
}

@Composable
fun LabToggle(label: String, on: Boolean, palette: NexlyPalette, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = palette.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(on, onChange, colors = switchColors(palette))
    }
}

@Composable
private fun switchColors(palette: NexlyPalette) = SwitchDefaults.colors(
    checkedThumbColor = palette.accentInk,
    checkedTrackColor = palette.accent,
    uncheckedThumbColor = palette.muted,
    uncheckedTrackColor = palette.raised,
    uncheckedBorderColor = palette.line,
)

/** Renders a post as a themed card PNG and opens the share sheet. */
fun sharePostImage(context: Context, model: NexlyViewModel, post: Post, palette: NexlyPalette) {
    try {
        val width = 1080
        val pad = 72f
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.text.toArgb(); textSize = 46f }
        val layout = StaticLayout.Builder.obtain(post.text, 0, post.text.length, textPaint, (width - pad * 2).toInt())
            .setMaxLines(46).setEllipsize(android.text.TextUtils.TruncateAt.END)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(10f, 1f).build()
        val height = (pad * 2 + 170 + layout.height + 110).toInt()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(palette.ink.toArgb())
        val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.surface.toArgb() }
        canvas.drawRoundRect(RectF(24f, 24f, width - 24f, height - 24f), 56f, 56f, card)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accent.toArgb() }
        canvas.drawCircle(pad + 40f, pad + 52f, 40f, dot)
        val initial = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accentInk.toArgb(); textSize = 40f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
        canvas.drawText(post.authorName.take(1).uppercase().ifBlank { "N" }, pad + 40f, pad + 66f, initial)
        val name = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.text.toArgb(); textSize = 44f; typeface = Typeface.DEFAULT_BOLD }
        canvas.drawText(post.authorName.ifBlank { "Post" }, pad + 104f, pad + 44f, name)
        val handle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.muted.toArgb(); textSize = 34f }
        canvas.drawText("@${post.authorHandle}", pad + 104f, pad + 92f, handle)
        canvas.save()
        canvas.translate(pad, pad + 170f)
        layout.draw(canvas)
        canvas.restore()
        canvas.drawText("\u2665 ${post.likes}   \u21BB ${post.reposts}   · shared with Nexly", pad, height - pad, handle)
        val file = model.saver.cachePng(bitmap, "nexly-post-${java.util.UUID.randomUUID()}.png")
        val uri = FileProvider.getUriForFile(context, context.packageName + ".share", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = android.content.ClipData.newRawUri("", uri)
            if (model.session?.isLocal == false && post.id.all(Char::isDigit)) {
                putExtra(Intent.EXTRA_TEXT, "https://www.reddit.com/user/${post.authorHandle}")
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "Share post").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
        // Delay recycle so the share sheet can read the bitmap
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ bitmap.recycle() }, 2000)
    } catch (caught: Exception) {
        model.say("Could not make the image: ${caught.message}")
    }
}

@Composable
fun CircleDot(palette: NexlyPalette) {
    Box(Modifier.size(6.dp).clip(CircleShape).background(palette.accent))
}

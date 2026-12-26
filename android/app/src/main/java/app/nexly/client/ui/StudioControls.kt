package app.nexly.client.ui

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings as SystemSettings
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nexly.client.NexlyViewModel
import app.nexly.client.theme.NexlyPalette
import coil.imageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

@Composable
internal fun FeedStudio(model: NexlyViewModel, p: NexlyPalette) {
    val look = model.look
    StudioGroup("Posts", p) {
        StudioChoice("Layout", look.feedStyle, p, listOf("flat", "cards")) { model.updateLook(look.copy(feedStyle = it)) }
        StudioChoice("View", look.viewMode, p, listOf("cards", "compact", "poster", "grid")) { model.updateLook(look.copy(viewMode = it)) }
        StudioChoice("Spacing", look.density, p, listOf("compact", "regular", "roomy")) { model.updateLook(look.copy(density = it)) }
        StudioChoice("Actions", look.actionBar, p, listOf("full", "compact", "minimal")) { model.updateLook(look.copy(actionBar = it)) }
        SettingsDivider(p)
        SettingsSwitchRow("Creator strip", "Show profiles from your feed.", !look.hideStories, p) { model.updateLook(look.copy(hideStories = !it)) }
        SettingsSwitchRow("Media first", "Place media above the post text.", look.mediaFirst, p) { model.updateLook(look.copy(mediaFirst = it)) }
        SettingsSwitchRow("Captions", "Show media descriptions when available.", look.captions, p) { model.updateLook(look.copy(captions = it)) }
    }
    if (model.hidden.isNotEmpty()) SettingsCard(p) {
        SettingsNavRow("Show hidden posts", "Unhide all ${model.hidden.size} posts on this profile", Icons.Outlined.Visibility, p, model::clearHidden)
    }
    StudioGroup("Mute rules", p) { MutesPanel(model, p) }
    StudioGroup("Drafts & Queue", p) {
        Text("Drafts (${model.drafts.size})", color = p.text, fontWeight = FontWeight.Bold)
        if (model.drafts.isEmpty()) Text("No drafts. Long-press + to save one.", color = p.muted, fontSize = 13.sp)
        model.drafts.forEach { d ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(d.text.take(50), color = p.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { model.deleteDraft(d.id) }) { Text("Delete", color = p.danger) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Queue", color = p.text, fontWeight = FontWeight.Bold)
        Text("Queued posts appear here. Posting to Reddit queue needs their API.", color = p.muted, fontSize = 13.sp)
    }
    StudioGroup("Multireddits", p) {
        var multi by remember { mutableStateOf("") }
        OutlinedTextField(multi, { multi = it }, label = { Text("Multireddit name") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = { if (multi.isNotBlank()) { model.openMulti(multi); multi = "" } }) { Text("Open") }
    }
    StudioGroup("Albums", p) {
        var name by remember { mutableStateOf("") }
        OutlinedTextField(name, { name = it }, label = { Text("New album") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = { if (name.isNotBlank()) { model.createAlbum(name); name = "" } }) { Text("Create") }
        model.albums.forEach { album ->
            Text("${album.name} (${album.postIds.size})", color = p.text, modifier = Modifier.padding(vertical = 4.dp))
        }
    }
    StudioGroup("Navigation", p) {
        StudioChoice("Nav style", look.navStyle, p, listOf("classic", "default", "minimal", "dock", "floating")) { model.updateLook(look.copy(navStyle = it)) }
        StudioChoice("Nav icons", look.navIcons, p, listOf("outline", "filled", "rounded", "sharp")) { model.updateLook(look.copy(navIcons = it)) }
        StudioChoice("Nav color", look.navColor, p, listOf("auto", "light", "dark", "accent")) { model.updateLook(look.copy(navColor = it)) }
    }
    StudioGroup("Filters", p) {
        var kw by remember { mutableStateOf(look.keywordFilter) }
        OutlinedTextField(kw, { kw = it }, label = { Text("Hide keywords (comma separated)") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = { model.updateLook(look.copy(keywordFilter = kw)) }) { Text("Apply") }
    }
    StudioGroup("More filters", p) {
        SettingsSwitchRow("Hide seen", "Hide posts you already opened.", look.hideSeen, p) { model.updateLook(look.copy(hideSeen = it)) }
        SettingsSwitchRow("Blur spoilers", "Blur spoiler posts until tapped.", look.blurSpoilers, p) { model.updateLook(look.copy(blurSpoilers = it)) }
        SettingsSwitchRow("Lazy scroll", "Auto-scroll the feed slowly.", look.lazyScroll, p) { model.updateLook(look.copy(lazyScroll = it)) }
        StudioChoice("Min score", look.minScore.toString(), p, listOf("0", "10", "50", "100", "500")) { 
            model.updateLook(look.copy(minScore = it.toIntOrNull() ?: 0)) 
        }
    }
}

@Composable
internal fun GestureStudio(model: NexlyViewModel, p: NexlyPalette) {
    val look = model.look
    StudioGroup("Post interactions", p) {
        SettingsSwitchRow("Double-tap to like", "Tap twice on the post body.", look.doubleTapLike, p) {
            model.updateLook(look.copy(doubleTapLike = it))
        }
        SettingsSwitchRow("Haptics", "Feel supported actions.", look.haptics, p) { model.updateLook(look.copy(haptics = it)) }
        SettingsSwitchRow("Swipe actions", "Use horizontal swipes on posts.", look.gestures, p) {
            model.updateLook(look.copy(gestures = it))
        }
    }
    if (look.gestures) StudioGroup("Swipe shortcuts", p) {
        val actions = listOf("save", "hide", "reply", "like", "repost", "share", "none")
        // Each active action has one direction. None may be assigned to both.
        StudioChoice("Swipe left", look.swipeLeft, p, actions.filter { it == "none" || it != look.swipeRight }) {
            model.updateLook(look.copy(swipeLeft = it))
        }
        StudioChoice("Swipe right", look.swipeRight, p, actions.filter { it == "none" || it != look.swipeLeft }) {
            model.updateLook(look.copy(swipeRight = it))
        }
        StudioNote("An action assigned to one direction is hidden in the other. Choose None to release it.", p)
        if (look.swipeLeft == "none" && look.swipeRight == "none") {
            StudioNote("Both directions are off. Choose an action to try it here.", p)
        } else {
            StudioSlider("Swipe distance", look.swipeThreshold, 48..144, p) { model.updateLook(look.copy(swipeThreshold = it)) }
            SwipePreview(model, p)
        }
    }
}

@Composable
private fun SwipePreview(model: NexlyViewModel, p: NexlyPalette) {
    val look = model.look
    val threshold = with(LocalDensity.current) { look.swipeThreshold.dp.toPx() }
    var delta by remember(look, threshold) { mutableFloatStateOf(0f) }
    var result by remember(look) { mutableStateOf("Try a swipe here") }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.raised).clipToBounds()
        .semantics { contentDescription = "Swipe preview. Left ${look.swipeLeft}, right ${look.swipeRight}." }
        .pointerInput(look, threshold) {
            detectHorizontalDragGestures(
                onDragCancel = { delta = 0f },
                onDragEnd = {
                    result = if (abs(delta) < threshold) "Swipe a little farther"
                        else "Preview · " + if (delta > 0) look.swipeRight else look.swipeLeft
                    delta = 0f
                },
            ) { _, shift -> delta = (delta + shift).coerceIn(-threshold * 1.15f, threshold * 1.15f) }
        }) {
        val action = if (delta > 0) look.swipeRight else look.swipeLeft
        if (delta != 0f) Text(action, color = p.text, fontWeight = FontWeight.Medium,
            modifier = Modifier.align(if (delta > 0) Alignment.CenterStart else Alignment.CenterEnd).padding(6.dp))
        Text(result, color = p.accentInk, fontWeight = FontWeight.Medium,
            modifier = Modifier.fillMaxWidth().graphicsLayer { translationX = delta }.background(p.accent).padding(18.dp))
    }
    StudioNote("This preview never likes, hides or saves a real post.", p)
}

@Composable
internal fun MediaStudio(model: NexlyViewModel, p: NexlyPalette) {
    val look = model.look
    StudioGroup("Viewing", p) {
        StudioChoice("Multiple photos", look.mediaGrid, p, listOf("grid", "carousel", "stack")) { model.updateLook(look.copy(mediaGrid = it)) }
        if (model.session?.isLocal == false) StudioChoice("Video quality", look.videoQuality, p, listOf("best", "medium", "low")) { model.updateLook(look.copy(videoQuality = it)) }
        StudioChoice("Autoplay", look.autoPlay, p, listOf("always", "wifi", "never")) { model.updateLook(look.copy(autoPlay = it)) }
        StudioChoice("Video speed", look.videoSpeed.toString(), p, listOf("1.0", "1.25", "1.5", "2.0")) { 
            model.updateLook(look.copy(videoSpeed = it.toFloatOrNull() ?: 1f)) 
        }
        SettingsSwitchRow("Data Saver", "Limit media previews.", look.dataSaver, p) { model.updateLook(look.copy(dataSaver = it)) }
        SettingsSwitchRow("Show NSFW", "Show Reddit posts marked 18+.", look.showNsfw, p) { model.updateLook(look.copy(showNsfw = it)) }
    }
    if (model.session?.isLocal == false) StudioGroup("Photo downloads", p) {
        StudioChoice("Format", look.imageFormat, p, listOf("jpg", "png", "webp")) { model.updateLook(look.copy(imageFormat = it)) }
        StudioChoice("Size", look.imageSize, p, listOf("upscale", "original", "large", "medium", "small")) {
            model.updateLook(look.copy(imageSize = it))
        }
        StudioNote("Images and videos save to Downloads/Nexly. Upscaling runs on this device.", p)
    }
    if (model.downloads.isNotEmpty()) StudioGroup("Recent downloads", p) {
        model.downloads.take(12).forEachIndexed { index, job ->
            if (index > 0) SettingsDivider(p)
            Text(job.title, color = p.text, fontWeight = FontWeight.Medium, maxLines = 1)
            StudioNote("${job.size} · ${job.format.uppercase()} · ${job.status}", p)
            if (job.status == "saving") LinearProgressIndicator(
                progress = { job.progress }, modifier = Modifier.fillMaxWidth(), color = p.accent, trackColor = p.raised,
            )
            if (job.detail.isNotBlank()) StudioNote(job.detail, p)
        }
        TextButton(onClick = model::clearDownloads) { Text("Clear history", color = p.text) }
        val failed = model.downloads.count { it.status == "failed" }
        if (failed > 0) StudioNote("$failed failed. Tap a download icon on a post to try again.", p)
    }
    ImageCacheControls(p)
}

@Composable
private fun ImageCacheControls(p: NexlyPalette) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loader = context.imageLoader
    var clearing by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var diskBytes by remember(loader) { mutableStateOf<Long?>(null) }
    LaunchedEffect(loader, clearing) {
        if (!clearing) diskBytes = withContext(Dispatchers.IO) { runCatching { loader.diskCache?.size }.getOrNull() }
    }
    StudioGroup("Image cache", p) {
        val format: (Long) -> String = { Formatter.formatShortFileSize(context, it) }
        if (!clearing) StudioNote("In memory ${format(loader.memoryCache?.size?.toLong() ?: 0L)}  ·  On disk ${diskBytes?.let(format) ?: "—"}", p)
        StudioButton(if (clearing) "Clearing…" else "Clear cached images", p, !clearing) { confirm = true }
        if (note.isNotEmpty()) StudioNote(note, p)
    }
    if (confirm) ConfirmStudio("Clear cached images?", "This clears temporary images for all profiles. Saved photos and downloads stay on this device.", "Clear", { confirm = false }) {
        confirm = false
        clearing = true
        scope.launch {
            note = runCatching {
                withContext(Dispatchers.IO) {
                    loader.memoryCache?.clear()
                    loader.diskCache?.clear()
                }
                "Cached images cleared."
            }.getOrDefault("The cache could not be cleared.")
            clearing = false
        }
    }
}

@Composable
internal fun PrivacyStudio(model: NexlyViewModel, p: NexlyPalette) {
    val context = LocalContext.current
    val look = model.look
    val local = model.session?.isLocal == true
    var message by remember { mutableStateOf("") }
    StudioGroup("Access", p) {
        StudioNote(if (local) "This profile stays on this device. It has no X session."
            else "Signed in with Reddit. Manage the session under Accounts.", p)
        SettingsSwitchRow("Screen privacy", "Block screenshots and non-secure screen sharing.", look.secureScreen, p) {
            model.updateLook(look.copy(secureScreen = it))
        }
    }
    SettingsCard(p) {
        SettingsNavRow("Android permissions", "Review Nexly in system settings", Icons.Outlined.Settings, p) {
            runCatching { context.startActivity(Intent(SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))) }
                .onFailure { message = "Android settings are unavailable." }
        }
        if (!local) {
            SettingsDivider(p)
            SettingsNavRow("Apps connected to Reddit", "Review access on Reddit", Icons.Outlined.OpenInNew, p) {
                model.openLink(context, "https://www.reddit.com/settings/privacy")
            }
        }
    }
    StudioGroup("Local data", p) {
        if (!local) {
            SettingsSwitchRow("Offline Home", "Store a recent copy of your timeline.", look.offlineCache, p) {
                model.updateLook(look.copy(offlineCache = it))
            }
            TextButton(onClick = { model.clearHomeCache(); message = "Offline timeline cleared." }) { Text("Clear offline timeline", color = p.text) }
        }
        TextButton(enabled = model.searchHistory.isNotEmpty(), onClick = {
            model.clearSearchHistory()
            message = "Search history cleared."
        }) { Text("Clear search history (${model.searchHistory.size})") }
        if (model.hidden.isNotEmpty()) TextButton(onClick = model::clearHidden) { Text("Show ${model.hidden.size} hidden posts", color = p.text) }
        if (message.isNotEmpty()) StudioNote(message, p)
    }
}

@Composable
internal fun PerformanceStudio(model: NexlyViewModel, p: NexlyPalette) {
    val context = LocalContext.current
    val look = model.look
    val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val runtime = Runtime.getRuntime()
    val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val memory = remember { ActivityManager.MemoryInfo().also(manager::getMemoryInfo) }
    var heap by remember { mutableLongStateOf(runtime.totalMemory() - runtime.freeMemory()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3000)
            heap = runtime.totalMemory() - runtime.freeMemory()
        }
    }
    val format: (Long) -> String = { Formatter.formatShortFileSize(context, it) }
    StudioGroup("This device", p) {
        Text("Android ${Build.VERSION.RELEASE}  ·  ${look.panelHz} Hz", color = p.text, fontWeight = FontWeight.SemiBold)
        StudioNote("System RAM ${format(memory.totalMem)}  ·  Battery Saver ${if (power.isPowerSaveMode) "on" else "off"}", p)
        LinearProgressIndicator(
            progress = { (heap.toFloat() / runtime.maxMemory()).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), color = p.accent, trackColor = p.raised,
        )
        StudioNote("Nexly heap ${format(heap)} of ${format(runtime.maxMemory())}", p)
    }
    StudioGroup("Display preference", p) {
        val hz = (listOf(30, 60, 90, 120, 144, 165, look.panelHz).filter { it <= look.panelHz } + look.fps).distinct().sorted()
        StudioChoice("Target refresh rate (Hz)", if (look.autoRefresh) "auto" else look.fps.toString(), p, listOf("auto") + hz.map(Int::toString)) {
            model.updateLook(look.copy(fps = it.toIntOrNull() ?: look.panelHz, autoRefresh = it == "auto"))
        }
        val conservative = look.lowRam || power.isPowerSaveMode || memory.lowMemory
        val target = if (conservative) minOf(60, look.panelHz) else look.panelHz
        StudioNote("Android chooses the available rate. The display, other apps and battery limits affect actual frame rate.", p)
        StudioButton("Match this device · $target Hz", p) {
            model.updateLook(look.copy(fps = target, autoRefresh = !conservative, smoothness = if (conservative) "calm" else if (target >= 90) "fluid" else "balanced"))
        }
    }
    StudioGroup("Battery & network", p) {
        SettingsSwitchRow("Data Saver", "Limit automatic media loading.", look.dataSaver, p) { model.updateLook(look.copy(dataSaver = it)) }
        SettingsSwitchRow("Reduce motion", "Limit animation work.", look.reduceMotion, p) { model.updateLook(look.copy(reduceMotion = it)) }
        StudioButton("Use battery-friendly settings", p) {
            model.updateLook(look.copy(fps = minOf(60, look.panelHz), autoRefresh = false, smoothness = "calm", autoPlay = "never",
                reduceMotion = true, dataSaver = true, glass = false))
        }
    }
}

@Composable
internal fun ExperimentalStudio(model: NexlyViewModel, p: NexlyPalette) {
    val look = model.look
    StudioGroup("Reading", p) {
        SettingsSwitchRow("Focus mode", "Hide the header while scrolling down. Scroll up to bring it back.", look.experimentalFocus, p) {
            model.updateLook(look.copy(experimentalFocus = it))
        }
        if (look.experimentalFocus) TextButton(onClick = { model.updateLook(look.copy(experimentalFocus = false)) }) {
            Text("Restore standard header", color = p.text)
        }
    }
}

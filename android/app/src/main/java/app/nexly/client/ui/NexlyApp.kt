package app.nexly.client.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nexly.client.NexlyViewModel
import app.nexly.client.applyFps
import app.nexly.client.data.*
import app.nexly.client.panelHz
import app.nexly.client.ui.LocalUserTags
import app.nexly.client.isLowRam
import app.nexly.client.theme.NexlyPalette
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
fun NexlyApp(model: NexlyViewModel, palette: NexlyPalette) {
    val context = LocalContext.current
    val session = model.session
    val look = model.look
    LaunchedEffect(session?.account?.id, LocalConfiguration.current.orientation) {
        model.noteDevice(panelHz(context), isLowRam(context))
    }
    LaunchedEffect(look.fps) { (context as? Activity)?.let { applyFps(it, look.fps) } }
    CompositionLocalProvider(
                LocalUserTags provides model.userTags,
        LocalMotion provides motionFor(look), LocalHaptics provides look.haptics,
        LocalReduced provides (look.reduceMotion || look.lowRam),
    ) {
        if (session == null) Welcome(model, palette)
        else key(session.account.id) { SignedIn(model, session, palette) }
    }
}

@Composable
private fun SignedIn(model: NexlyViewModel, session: Session, p: NexlyPalette) {
    val context = LocalContext.current
    val look = model.look
    val me = session.account
    val holder = rememberSaveableStateHolder()
    val mainTabs = listOf("home", "communities", "messages", "discover")
    val pagerState = rememberPagerState(pageCount = { mainTabs.size })
    var tab by rememberSaveable { mutableStateOf("home") }
    LaunchedEffect(pagerState.currentPage) { tab = mainTabs.getOrElse(pagerState.currentPage) { "home" } }
    LaunchedEffect(tab) {
        val idx = mainTabs.indexOf(tab)
        if (idx >= 0 && idx != pagerState.currentPage) pagerState.animateScrollToPage(idx)
    }
    var settings by rememberSaveable { mutableStateOf(false) }
    var composing by rememberSaveable { mutableStateOf(false) }
    var reply by rememberSaveable { mutableStateOf<String?>(null) }
    var quote by remember { mutableStateOf<Post?>(null) }
    var quoteId by rememberSaveable { mutableStateOf<String?>(null) }
    var download by remember { mutableStateOf<MediaItem?>(null) }
    var viewer by remember { mutableStateOf<MediaItem?>(null) }
    var gallery by remember { mutableStateOf(emptyList<MediaItem>()) }
    var search by rememberSaveable { mutableStateOf(model.searchQuery) }
    LaunchedEffect(model.searchQuery) { if (model.searchQuery.isBlank() && model.searchHistory.isEmpty() && settings) search = "" }
    var collapsed by remember(tab, look.experimentalFocus) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val keyboard = LocalFocusManager.current
    val ime = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val layer = rememberGraphicsLayer()
    val blur = look.canBlur && !ime
    val toMedia: (MediaItem) -> Unit = { gallery = listOf(it); viewer = it }
    val toSearch: (String) -> Unit = { search = it; model.refresh("search", it); tab = "search"; keyboard.clearFocus() }
    val compose: (String?, Post?) -> Unit = { id, post ->
        if (post != null && !model.canQuote) model.say("Quote posts are not available on Reddit.")
        else {
            model.dismissError()
            reply = id
            quote = post
            quoteId = post?.id
            composing = true
        }
    }
    val onReply: (String) -> Unit = { compose(it, null) }
    val pick: (String) -> Unit = { dest ->
        keyboard.clearFocus()
        model.dismissError()
        collapsed = false
        when (dest) {
            "labs", "menu" -> settings = true
            "create" -> compose(null, null)
            "profile" -> model.session?.account?.id?.let { model.openProfile(it) }
            else -> tab = dest
        }
    }
    val openAuthor: (String) -> Unit = { id ->
        if (model.threadId != null) model.closeThread()
        model.openProfile(id)
    }
    val scrolling = remember(tab, look.experimentalFocus) {
        object : NestedScrollConnection {
            private var dy = 0f
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y * dy < 0) dy = 0f
                dy += available.y
                if (dy < -80) collapsed = true
                if (dy > 20) collapsed = false
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(model.toast) {
        val msg = model.toast ?: return@LaunchedEffect
        model.consumeToast()
        scope.launch { snackbar.showSnackbar(msg) }
    }
    LaunchedEffect(tab, look.saveTarget) {
        Crossfade(tab, animationSpec = tween(280)) { currentTab -> when (currentTab) {
            "alerts" -> if (!model.alertsReady) model.refresh("alerts")
            "saved" -> if (!model.savedReady) model.refresh("saved")
            "lists" -> if (!model.listsReady) model.refresh("lists")
        }
    }
    val overlay = composing || settings || viewer != null || model.threadId != null || model.profileId != null || model.listId != null
    BackHandler(overlay || tab != "home" || model.activeFeed != null) {
        when {
            viewer != null -> { viewer = null; gallery = emptyList() }
            composing -> composing = false
            settings -> settings = false
            model.threadId != null -> model.closeThread()
            model.profileId != null -> model.closeProfile()
            model.listId != null -> model.closeList()
            tab != "home" -> tab = "home"
            else -> model.openFeed(null)
        }
    }
    CompositionLocalProvider(
                LocalUserTags provides model.userTags,
        LocalDownload provides { download = it },
        LocalQuote provides { compose(null, it) },
        LocalShare provides { if (!it.isProtected) sharePostImage(context, model, it, p) },
        LocalMuted provides { model.isMuted(it) },
        LocalOpenGallery provides { group, item -> gallery = group; viewer = item },
        LocalBackdrop provides if (blur) layer else null,
    ) {
        Box(Modifier.fillMaxSize().background(p.ink)) {
            val capture = if (!blur) Modifier else Modifier.drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            }
            Box(Modifier.fillMaxSize().then(capture).background(p.ink).behindSheet(overlay)) {
                if (p.name != "AMOLED Grey" && look.theme != "custom") Box(
                    Modifier.fillMaxWidth().height(330.dp).background(Brush.verticalGradient(
                        listOf(p.haze.copy(.25f), p.glow.copy(.15f), Color.Transparent))))
                BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .statusBarsPadding().imePadding()) {
                    val wide = maxWidth >= 850.dp
                    Row(Modifier.fillMaxSize().widthIn(max = 1280.dp), horizontalArrangement = Arrangement.Center) {
                        if (wide) Sidebar(me, session.isLocal, tab, p, pick) { model.openProfile(me.id) }
                        Column(Modifier.widthIn(max = 680.dp).weight(1f, fill = false).fillMaxWidth().fillMaxHeight()
                            .then(if (look.experimentalFocus && tab in listOf("home","media","saved")) Modifier.nestedScroll(scrolling) else Modifier)) {
                            AnimatedVisibility(!collapsed, enter = if (look.reduceMotion) EnterTransition.None else expandVertically(),
                                exit = if (look.reduceMotion) ExitTransition.None else shrinkVertically()) {
                                TopBar(me, session.isLocal, tab, p, pick, { model.openProfile(me.id) })
                            }
                            model.error?.let {
                                Row(Modifier.fillMaxWidth().padding(start = 16.dp).background(p.raised), verticalAlignment = Alignment.CenterVertically) {
                                    Text(it, color = p.danger, modifier = Modifier.weight(1f), maxLines = 4, fontSize = 13.sp)
                                    IconButton(onClick = model::dismissError) { Icon(Icons.Outlined.Close, "Dismiss error", tint = p.text) }
                                }
                            }
                            if (model.offline) Text("Offline · last saved timeline", color = p.muted, fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 16.dp))
                            Box(Modifier.weight(1f)) {
                                if (tab in mainTabs) {
                                    HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                                        val pageTab = mainTabs.getOrElse(page) { "home" }
                                        holder.SaveableStateProvider(pageTab) {
                                            Timeline(model, session, pageTab, p, search, { search = it }, toSearch, pick,
                                                onReply, openAuthor, toMedia)
                                        }
                                    }
                                } else {
                                    holder.SaveableStateProvider(tab) {
                                        Timeline(model, session, tab, p, search, { search = it }, toSearch, pick,
                                            onReply, openAuthor, toMedia)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (!ime && !overlay) BoxWithConstraints(Modifier.fillMaxSize()) {
                val sidebar = if (maxWidth >= 850.dp) 214.dp else 0.dp
                val margin = ((maxWidth - sidebar - 680.dp) / 2).coerceAtLeast(0.dp)
                if (tab in listOf("home","media","saved","search")) SmallFloatingActionButton(
                    onClick = { compose(null, null) }, shape = CircleShape, containerColor = p.accent, contentColor = p.accentInk,
                    modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding()
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                        .padding(end = margin + 19.dp, bottom = (look.navHeight + look.navLift + 26).dp).size(50.dp)
                ) { Icon(Icons.Outlined.Edit, "New post", modifier = Modifier.size(22.dp)) }
                TumblrFab(
                    onText = { compose(null, null) },
                    onPhoto = { compose(null, null) },
                    onVideo = { compose(null, null) },
                    onLink = { compose(null, null) },
                    onQuote = { compose(null, null) },
                    onChat = { compose(null, null) },
                    onAudio = { compose(null, null) },
                    onDraft = { model.say("Saved as draft") },
                    onQueue = { model.say("Added to queue") },
                    palette = p,
                )
                CapsuleNav(tab, look, p, pick, Modifier.align(Alignment.BottomCenter).padding(start = sidebar)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)), unread = model.unreadCount)
            }
            // Keep the previous timeline mounted, and block touch-through on every full-screen surface.
            val editing = settings || composing || viewer != null
            val reading = editing || model.threadId != null
            Sheet(model.listId != null, p, reading || model.profileId != null) { ListSheet(model, p, onReply, openAuthor, model::openThread, toMedia) }
            Sheet(model.profileId != null, p, reading) { ProfileSheet(model, p, onReply, model::openThread, toMedia) }
            Sheet(model.threadId != null, p, editing) { ThreadSheet(model, p, onReply, openAuthor, toMedia) }
            Sheet(settings, p, composing || viewer != null) {
                Settings(model, p, { settings = false; pick("saved") }, { settings = false; compose(null, null) }) { settings = false }
            }
            if (composing) Sheet(true, p) { Composer(model, p, reply, quoteId, quote) { composing = false; quote = null; quoteId = null; reply = null } }
            viewer?.let { item ->
                MediaViewer(item, p, look, { download = it }, gallery) { viewer = null; gallery = emptyList() }
            }
            download?.let { item ->
                DownloadSheet(item, p, look.imageFormat, look.imageSize, { size, format, variant ->
                    model.download(item, size, format, variant)
                }) { download = null }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                .padding(bottom = if (overlay) 18.dp else (look.navHeight + look.navLift + 82).dp))
        }
    }
}

private fun Modifier.behindSheet(hidden: Boolean) = if (hidden) clearAndSetSemantics {} else this

@Composable
private fun Sheet(open: Boolean, p: NexlyPalette, hidden: Boolean = false, content: @Composable () -> Unit) {
    if (!open) return
    // Participate in hit testing without adding a fake accessibility action or consuming child gestures.
    Box(Modifier.fillMaxSize().background(p.ink).behindSheet(hidden)
        .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).enter()) { content() }
}

@Composable
internal fun Avatar(url: String?, label: String, size: androidx.compose.ui.unit.Dp, palette: NexlyPalette, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(Brush.linearGradient(listOf(palette.raised, palette.haze.copy(.6f)))),
        contentAlignment = Alignment.Center) {
        Text(label.firstOrNull()?.uppercase() ?: "·", color = palette.text, fontWeight = FontWeight.SemiBold)
        if (!url.isNullOrBlank()) AsyncImage(mediaRequest(url), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChoiceRow(values: List<String>, current: String, palette: NexlyPalette, onPick: (String) -> Unit) {
    FlowRow(Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { value ->
            val on = value == current
            Text(value.replaceFirstChar { it.uppercase() }, color = if (on) palette.accentInk else palette.text,
                fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clip(CircleShape).background(if (on) palette.accent else palette.raised)
                    .semantics { selected = on }.bounce { onPick(value) }.padding(horizontal = 14.dp, vertical = 14.dp))
        }
    }
}

@Composable
internal fun fieldColors(palette: NexlyPalette) = OutlinedTextFieldDefaults.colors(
    focusedTextColor = palette.text, unfocusedTextColor = palette.text, cursorColor = palette.accent,
    focusedBorderColor = palette.accent, unfocusedBorderColor = palette.line,
    focusedPlaceholderColor = palette.muted, unfocusedPlaceholderColor = palette.muted,
)

@Composable
internal fun Modifier.bounce(onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && !LocalReduced.current) .96f else 1f,
        LocalMotion.current.spec(), label = "press")
    return graphicsLayer { scaleX = scale; scaleY = scale }.clickable(
        interactionSource = source, indication = LocalIndication.current, role = Role.Button, onClick = onClick)
}

@Composable
internal fun Modifier.enter(key: Any? = Unit): Modifier {
    if (LocalReduced.current) return this
    val phase = remember(key) { Animatable(0f) }
    val spec = LocalMotion.current.spec<Float>()
    LaunchedEffect(key) { phase.animateTo(1f, spec) }
    return graphicsLayer {
        val f = phase.value
        alpha = (.75f + .25f * f).coerceIn(0f, 1f)
        scaleX = .982f + .018f * f
        scaleY = scaleX
        translationY = (1f - f) * 10f * density
    }
}

internal fun compact(n: Int): String {
    val factor = when { n >= 1_000_000 -> 1_000_000; n >= 1000 -> 1000; else -> return n.toString() }
    val digits = String.format(java.util.Locale.US, "%.1f", n.toDouble() / factor).removeSuffix(".0")
    return digits + if (factor == 1000) "K" else "M"
}

internal fun relTime(iso: String): String = runCatching {
    val seconds = java.time.Duration.between(java.time.Instant.parse(iso), java.time.Instant.now()).seconds
    when {
        seconds < 60 -> "now"
        seconds < 3600 -> "${seconds / 60}m"
        seconds < 86400 -> "${seconds / 3600}h"
        seconds < 604800 -> "${seconds / 86400}d"
        else -> iso.take(10)
    }
}.getOrDefault("")

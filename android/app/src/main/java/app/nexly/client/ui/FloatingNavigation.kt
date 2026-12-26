@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package app.nexly.client.ui

import android.Manifest
import android.os.Build
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.foundation.combinedClickable
import kotlin.math.roundToInt
import androidx.compose.animation.core.snap
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nexly.client.data.Look
import app.nexly.client.theme.NexlyPalette

internal val LocalBackdrop = staticCompositionLocalOf<GraphicsLayer?> { null }
internal val LocalReduced = staticCompositionLocalOf { false }
internal val Look.canBlur get() = glass && navBlur > 0 && !lowRam && Build.VERSION.SDK_INT >= 31

internal fun title(tab: String) = when (tab) {
    "profile" -> "Profile"
    "create" -> "Create"
    "messages" -> "Messages"
    "menu" -> "Menu"
    "search" -> "Discover"
    "media" -> "Media"
    "alerts" -> "Alerts"
    "saved" -> "Saved"
    "messages" -> "Messages"
    "labs" -> "Labs"
    "trends" -> "Trending"
    "lists" -> "Communities"
    else -> "Home"
}

private fun icon(tab: String, style: String): ImageVector {
    fun pick(a: ImageVector, b: ImageVector, c: ImageVector, d: ImageVector = a) = when (style) {
        "rounded" -> c
        "filled" -> b
        "sharp" -> d
        else -> a
    }
    return when (tab) {
        "home" -> pick(Icons.Outlined.Home, Icons.Filled.Home, Icons.Rounded.Home)
        "profile" -> pick(Icons.Outlined.Person, Icons.Filled.Person, Icons.Rounded.Person)
        "create" -> pick(Icons.Outlined.Add, Icons.Filled.Add, Icons.Rounded.Add)
        "messages" -> pick(Icons.Outlined.ChatBubbleOutline, Icons.Filled.ChatBubble, Icons.Rounded.ChatBubble)
        "menu" -> pick(Icons.Outlined.Menu, Icons.Filled.Menu, Icons.Rounded.Menu)
        "search" -> pick(Icons.Outlined.Search, Icons.Filled.Search, Icons.Rounded.Search)
        "media" -> pick(Icons.Outlined.PlayArrow, Icons.Filled.PlayArrow, Icons.Rounded.PlayArrow)
        "alerts" -> pick(Icons.Outlined.Notifications, Icons.Filled.Notifications, Icons.Rounded.Notifications)
        "saved" -> pick(Icons.Outlined.BookmarkBorder, Icons.Filled.Bookmark, Icons.Rounded.Bookmark)
        "trends" -> pick(Icons.Outlined.Whatshot, Icons.Filled.Whatshot, Icons.Rounded.Whatshot)
        "labs" -> pick(Icons.Outlined.Layers, Icons.Filled.Layers, Icons.Rounded.Layers)
        else -> pick(Icons.Outlined.MailOutline, Icons.Filled.Mail, Icons.Rounded.Mail)
    }
}

@Composable
internal fun CapsuleNav(
    current: String, look: Look, palette: NexlyPalette, onPick: (String) -> Unit, modifier: Modifier, preview: Boolean = false, unread: Int = 0,
) {
    val tabs = if (look.navStyle == "classic") listOf("home", "profile", "create", "messages", "menu")
        else listOf("home", "search", "media", "alerts", look.navShortcut)
    val alignment = when (look.navPosition) {
        "left" -> Alignment.CenterStart
        "right" -> Alignment.CenterEnd
        else -> Alignment.Center
    }
    val shape = when (look.navStyle) {
        "minimal" -> RoundedCornerShape(8.dp)
        "dock" -> RoundedCornerShape(0.dp)
        "floating" -> RoundedCornerShape(28.dp)
        else -> RoundedCornerShape(look.navRadius.dp)
    }
    val backdrop = if (preview) null else LocalBackdrop.current
    val buzz = LocalHapticFeedback.current
    val motion = motionFor(look)
    val outer = if (preview) modifier else modifier.navigationBarsPadding()
        .padding(start = 12.dp, end = 12.dp, bottom = (14 + look.navLift).dp)
    BoxWithConstraints(outer.fillMaxWidth(), contentAlignment = alignment) {
        val available = minOf(maxWidth, 580.dp)
        val effective = (available * (look.navWidth / 100f)).coerceAtLeast(minOf(available, 256.dp))
        val gap = look.navGap.dp.coerceAtMost(((effective - 252.dp) / 4).coerceAtLeast(0.dp))
        val opacity = if (look.glass) look.navOpacity / 100f else 1f
        val rim = Brush.verticalGradient(listOf(palette.text.copy(alpha = .30f), palette.line.copy(.85f), palette.text.copy(.13f)))
        Box(Modifier.width(effective).height(look.navHeight.dp)
            .shadow(if (preview) 3.dp else 12.dp, shape).clip(shape).border(1.dp, rim, shape)) {
            // Only the content under the bar is blurred. Icons and text stay sharp.
            if (look.canBlur && backdrop != null) {
                var origin by remember { mutableStateOf(Offset.Zero) }
                Spacer(Modifier.matchParentSize().onGloballyPositioned { origin = it.positionInRoot() }
                    .blur(look.navBlur.dp).drawBehind {
                        translate(-origin.x, -origin.y) { drawLayer(backdrop) }
                    })
            } else if (preview && look.canBlur) {
                ThemeArtwork(palette, Modifier.matchParentSize().blur(look.navBlur.dp))
            }
            Box(Modifier.matchParentSize().background(palette.surface.copy(alpha = opacity)))
            if (look.glass) Spacer(Modifier.matchParentSize().background(Brush.linearGradient(
                listOf(palette.glow.copy(.20f), palette.raised.copy(.05f), palette.haze.copy(.22f)))))
            Row(Modifier.fillMaxSize().padding(horizontal = 6.dp).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
                tabs.forEach { tab ->
                    val active = current == tab
                    val pop by animateFloatAsState(if (active) 1.13f else 1f,
                        animationSpec = if (look.reduceMotion) snap() else motion.spec(), label = "destination")
                    val tint = if (active) palette.accent else palette.text.copy(alpha = .77f)
                    Column(Modifier.weight(1f).fillMaxHeight().clip(shape).selectable(
                        selected = active, role = Role.Tab, onClick = {
                            if (look.haptics) buzz.performHapticFeedback(HapticFeedbackType.LongPress)
                            onPick(tab)
                        }), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box {
                            if (tab == "create" && look.navStyle == "classic") {
                                Box(Modifier.size(48.dp).clip(CircleShape).background(Color.Black), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Add, "Create", tint = Color.White, modifier = Modifier.size(28.dp))
                                }
                            } else Icon(icon(tab, if (active && look.navIcons == "outline") "filled" else look.navIcons), title(tab),
                                tint = tint, modifier = Modifier.size(look.navIconSize.dp).graphicsLayer {
                                    scaleX = pop
                                    scaleY = pop
                                })
                            if (tab == "messages" && unread > 0) {
                                Box(Modifier.align(Alignment.TopEnd).offset(4.dp, (-2).dp).size(7.dp).clip(CircleShape).background(Color.Red))
                            }
                        }
                        if (look.navLabels && active) Text(title(tab), color = tint, fontSize = 10.sp,
                            lineHeight = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}


@Composable
internal fun TumblrFab(
    onText: () -> Unit, onPhoto: () -> Unit, onLink: () -> Unit, onQuote: () -> Unit,
    onVideo: () -> Unit = onPhoto, onChat: () -> Unit = onText, onAudio: () -> Unit = onText,
    onDraft: () -> Unit = {}, onQueue: () -> Unit = {},
    palette: app.nexly.client.theme.NexlyPalette,
) {
    var offsetX by remember { mutableStateOf(0f) }
    var offsetY by remember { mutableStateOf(0f) }
    var expanded by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    
    val animX by animateFloatAsState(offsetX, spring(stiffness = Spring.StiffnessMediumLow))
    val animY by animateFloatAsState(offsetY, spring(stiffness = Spring.StiffnessMediumLow))
    val infiniteTransition = rememberInfiniteTransition(label = "bob")
    val bob by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 8f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Reverse),
        label = "bobY"
    )

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
        androidx.compose.animation.AnimatedVisibility(
            expanded,
            enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(),
            exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut(),
            modifier = Modifier.offset { androidx.compose.ui.unit.IntOffset(animX.roundToInt(), (animY - bob).roundToInt()) }.padding(end = 16.dp, bottom = 80.dp)
        ) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    Icons.Outlined.Edit to onText,
                    Icons.Outlined.Image to onPhoto,
                    Icons.Outlined.Videocam to onVideo,
                    Icons.Outlined.Link to onLink,
                    Icons.Outlined.FormatQuote to onQuote,
                    Icons.Outlined.Chat to onChat,
                    Icons.Outlined.Audiotrack to onAudio,
                ).forEach { (ic, action) ->
                    Box(Modifier.size(48.dp).clip(CircleShape).background(palette.raised)
                        .clickable { expanded = false; action() }, contentAlignment = Alignment.Center) {
                        Icon(ic, null, tint = palette.text, modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
        Box(
            Modifier.offset { androidx.compose.ui.unit.IntOffset(animX.roundToInt(), (animY - bob).roundToInt()) }
                .padding(end = 16.dp, bottom = 16.dp).size(56.dp).clip(CircleShape).background(Color.Black)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = { offsetX = 0f; offsetY = 0f },
                        onDrag = { change, drag -> change.consume(); offsetX += drag.x; offsetY += drag.y }
                    )
                }.combinedClickable(onClick = { expanded = !expanded }, onLongClick = {
            expanded = false
            permLauncher.launch(arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO
            ))
            onDraft()
        }),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Outlined.Add, "Create", tint = Color.White, modifier = Modifier.size(28.dp)) }
    }
}

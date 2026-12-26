package app.nexly.client.ui

import android.os.Build
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nexly.client.NexlyViewModel
import app.nexly.client.data.Look
import app.nexly.client.data.LookCodec
import app.nexly.client.theme.NexlyPalette
import app.nexly.client.theme.NexlyTokens
import app.nexly.client.theme.rememberPalette
import app.nexly.client.theme.themeChoices

@Composable
internal fun AppearanceStudio(model: NexlyViewModel, p: NexlyPalette) {
    val look = model.look
    var section by rememberSaveable { mutableStateOf("themes") }
    ChoiceRow(listOf("themes", "colors", "type", "motion"), section, p) { section = it }
    SettingsCard(p) {
        ThemeArtwork(p, Modifier.fillMaxWidth().height(126.dp))
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text(p.name, color = p.text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                StudioNote("Current theme", p)
            }
            listOf(p.ink, p.raised, p.accent, p.text).forEach { color ->
                Box(Modifier.size(23.dp).clip(CircleShape).background(color).border(1.dp, p.line, CircleShape))
            }
        }
    }
    when (section) {
        "themes" -> {
            StudioNote("Tap a theme to apply it everywhere. Edit Custom in Colors.", p)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = when {
                    maxWidth < 285.dp -> 2
                    maxWidth < 380.dp -> 3
                    else -> 4
                }
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    themeChoices.chunked(columns).forEach { group ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            group.forEach { (key, label) ->
                                val preview = rememberPalette(look.copy(theme = key, accent = "auto"))
                                val active = look.theme == key
                                val shape = NexlyTokens.compactShape
                                Column(Modifier.weight(1f).clip(shape).semantics { selected = active }
                                    .clickable(role = Role.RadioButton) { model.updateLook(look.copy(theme = key, accent = "auto")) }
                                    .padding(2.dp)) {
                                    Box(Modifier.fillMaxWidth().aspectRatio(1.05f).clip(shape)
                                        .border(if (active) 2.dp else 1.dp, if (active) p.text else p.line, shape)) {
                                        ThemeArtwork(preview, Modifier.fillMaxSize())
                                        if (active) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(22.dp)
                                            .clip(CircleShape).background(p.text), contentAlignment = Alignment.Center) {
                                            Icon(Icons.Outlined.Check, "Applied", tint = p.ink, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                    Text(label, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium,
                                        color = p.text, modifier = Modifier.padding(top = 7.dp, start = 3.dp))
                                }
                            }
                            repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
        "colors" -> {
            StudioGroup("Accent", p) {
                val swatches = listOf("auto", "ice", "rose", "violet", "mint", "gold", "ocean", "crimson")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(swatches, key = { it }) { value ->
                        val colors = rememberPalette(look.copy(accent = value))
                        val active = value == look.accent
                        Column(Modifier.widthIn(min = 52.dp).clip(RoundedCornerShape(14.dp))
                            .semantics { selected = active }.clickable(role = Role.RadioButton) {
                                model.updateLook(look.copy(accent = value))
                            }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(42.dp).clip(CircleShape).background(colors.accent)
                                .border(1.dp, p.line, CircleShape), contentAlignment = Alignment.Center) {
                                if (active) Icon(Icons.Outlined.Check, null, tint = colors.accentInk)
                            }
                            Text(value.replaceFirstChar { it.uppercase() }, color = p.text, fontSize = 12.sp)
                        }
                    }
                }
            }
            StudioGroup("Custom palette", p) {
                var background by rememberSaveable { mutableStateOf(look.customBackground) }
                var surface by rememberSaveable { mutableStateOf(look.customSurface) }
                var accent by rememberSaveable { mutableStateOf(look.customAccent) }
                StudioNote("Enter six hexadecimal digits per color. Nexly adjusts colors for contrast.", p)
                ColorEntry("Background", background, p) { background = it }
                ColorEntry("Surface", surface, p) { surface = it }
                ColorEntry("Accent", accent, p) { accent = it }
                val valid = listOf(background, surface, accent).all { colorPattern.matches(it) }
                if (valid) {
                    val custom = look.copy(theme = "custom", accent = "auto", customBackground = background,
                        customSurface = surface, customAccent = accent)
                    val preview = rememberPalette(custom)
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(preview.ink).padding(12.dp)) {
                        Text("Nexly", color = preview.text, fontWeight = FontWeight.Bold)
                        Row(Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(preview.surface).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Your palette", color = preview.text, modifier = Modifier.weight(1f))
                            Box(Modifier.size(26.dp).clip(CircleShape).background(preview.accent))
                        }
                    }
                    StudioButton("Apply custom theme", p, look != custom) { model.updateLook(custom) }
                } else StudioNote("Enter three colors in #RRGGBB format.", p)
            }
        }
        "type" -> StudioGroup("Typography", p) {
            StudioChoice("Typeface", look.fontStyle, p, listOf("sans", "serif", "mono")) { model.updateLook(look.copy(fontStyle = it)) }
            val sizes = mapOf("sm" to "small", "md" to "medium", "lg" to "large")
            StudioChoice("Post text", sizes[look.typeScale] ?: "medium", p, sizes.values.toList()) { label ->
                model.updateLook(look.copy(typeScale = sizes.entries.first { it.value == label }.key))
            }
            Text("Here’s how a post will read in your feed.", color = p.text, modifier = Modifier.padding(vertical = 8.dp),
                fontSize = when (look.typeScale) { "sm" -> 14.sp; "lg" -> 18.sp; else -> 15.sp })
        }
        "motion" -> StudioGroup("Motion", p) {
            SettingsSwitchRow("Reduce motion", "Limit transitions and icon motion.", look.reduceMotion, p) {
                model.updateLook(look.copy(reduceMotion = it))
            }
            if (look.lowRam) StudioNote("Calmer motion is active on low-memory devices.", p)
            else if (!look.reduceMotion) StudioChoice("Spring response", look.smoothness, p, listOf("calm", "balanced", "fluid")) {
                model.updateLook(look.copy(smoothness = it))
            }
            SettingsSwitchRow("Haptic feedback", "Feel supported actions.", look.haptics, p) { model.updateLook(look.copy(haptics = it)) }
        }
    }
}

private val colorPattern = Regex("#[0-9a-fA-F]{6}")

@Composable
private fun ColorEntry(label: String, value: String, p: NexlyPalette, change: (String) -> Unit) {
    OutlinedTextField(
        value, { input -> change("#" + input.filter { it in "0123456789abcdefABCDEF" }.take(6).uppercase()) },
        label = { Text(label) }, singleLine = true,
        modifier = Modifier.fillMaxWidth(), colors = fieldColors(p),
        trailingIcon = {
            if (colorPattern.matches(value)) Box(Modifier.size(28.dp).clip(CircleShape)
                .background(Color(android.graphics.Color.parseColor(value))).border(1.dp, p.muted, CircleShape))
        },
    )
}

/** Navigation snapshots deliberately leave privacy, account and content settings untouched. */
private fun Look.withNavigation(from: Look) = copy(
    glass = from.glass, navPosition = from.navPosition, navLabels = from.navLabels, navWidth = from.navWidth,
    navHeight = from.navHeight, navLift = from.navLift, navRadius = from.navRadius, navGap = from.navGap,
    navIconSize = from.navIconSize, navIcons = from.navIcons, navShortcut = from.navShortcut,
    navOpacity = from.navOpacity, navBlur = from.navBlur,
)

@Composable
internal fun NavigationStudio(model: NexlyViewModel, p: NexlyPalette, presets: StudioPresets, pinPreview: Boolean) {
    val current = model.look
    val saver = remember { Saver<Look, String>(
        save = { LookCodec.encode(it) },
        restore = { runCatching { LookCodec.decode(it, current) }.getOrNull() },
    ) }
    var edit by rememberSaveable(stateSaver = saver) { mutableStateOf(current) }
    var pick by rememberSaveable { mutableStateOf("home") }
    var section by rememberSaveable { mutableStateOf("layout") }
    var compare by rememberSaveable { mutableStateOf(current.theme) }
    val preview = current.withNavigation(edit).copy(theme = compare)
    val theme = rememberPalette(preview)
    val changed = current != current.withNavigation(edit)
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().then(if (pinPreview) Modifier else Modifier.verticalScroll(scroll))
        .padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Box(Modifier.fillMaxWidth().clip(NexlyTokens.cardShape).background(theme.ink).border(1.dp, p.line, NexlyTokens.cardShape)) {
        ThemeArtwork(theme, Modifier.matchParentSize())
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Preview  ·  ${theme.name}", color = theme.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(CircleShape).background(theme.ink.copy(alpha = .90f)).padding(horizontal = 12.dp, vertical = 5.dp))
            Spacer(Modifier.height((74 - edit.navLift).dp))
            CapsuleNav(pick, preview, theme, { pick = it }, Modifier.fillMaxWidth(), preview = true)
            Spacer(Modifier.height(edit.navLift.dp))
        }
    }
    StudioButton(if (changed) "Apply navigation" else "Current navigation", p, changed) {
        presets.put("nav-undo", current)
        model.updateLook(current.withNavigation(edit))
    }
    Column(Modifier.fillMaxWidth().then(if (pinPreview) Modifier.weight(1f).verticalScroll(scroll) else Modifier)
        .padding(bottom = 34.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    StudioNote("Try the icons above. Only Apply changes your bar. On narrow screens, touch targets take priority.", p)
    ChoiceRow(listOf("layout", "style", "icons", "saved"), section, p) { section = it }
    when (section) {
        "layout" -> StudioGroup("Position & size", p) {
            ChoiceRow(listOf("left", "center", "right"), edit.navPosition, p) { edit = edit.copy(navPosition = it) }
            StudioSlider("Width", edit.navWidth, 72..100, p, "%") { edit = edit.copy(navWidth = it) }
            StudioSlider("Height", edit.navHeight, 56..80, p) { edit = edit.copy(navHeight = it) }
            StudioSlider("Lift", edit.navLift, 0..64, p) { edit = edit.copy(navLift = it) }
            StudioSlider("Spacing", edit.navGap, 0..10, p) { edit = edit.copy(navGap = it) }
        }
        "style" -> StudioGroup("Surface", p) {
            SettingsSwitchRow("Glass", "Use a translucent surface.", edit.glass, p) { edit = edit.copy(glass = it) }
            if (edit.glass) {
                StudioSlider("Opacity", edit.navOpacity, 65..100, p, "%") { edit = edit.copy(navOpacity = it) }
                if (Build.VERSION.SDK_INT >= 31 && !current.lowRam)
                    StudioSlider("Blur", edit.navBlur, 0..32, p) { edit = edit.copy(navBlur = it) }
                else StudioNote("Blur requires Android 12 or newer and sufficient memory.", p)
            }
            StudioSlider("Corner radius", edit.navRadius, 14..40, p) { edit = edit.copy(navRadius = it) }
            StudioChoice("Preview theme only", compare, p, themeChoices.map { it.first }) { compare = it }
        }
        "icons" -> StudioGroup("Icons & shortcuts", p) {
            StudioChoice("Icon style", edit.navIcons, p, listOf("outline", "filled", "rounded")) { edit = edit.copy(navIcons = it) }
            StudioSlider("Icon size", edit.navIconSize, 18..30, p) { edit = edit.copy(navIconSize = it) }
            SettingsSwitchRow("Labels", "Name the active tab.", edit.navLabels, p) { edit = edit.copy(navLabels = it) }
            StudioChoice("Last destination", edit.navShortcut, p, listOf("messages", "saved", "trends", "labs")) {
                if (pick == edit.navShortcut) pick = it
                edit = edit.copy(navShortcut = it)
            }
        }
        "saved" -> StudioGroup("Saved layouts", p) {
            var saved by remember { mutableStateOf(presets.get("nav", current)) }
            val previous = presets.get("nav-undo", current)
            StudioButton("Save this preview", p, saved?.let { current.withNavigation(it) } != current.withNavigation(edit)) {
                presets.put("nav", edit)
                saved = edit
            }
            saved?.let { layout ->
                TextButton(onClick = { edit = current.withNavigation(layout); section = "layout" }) { Text("Preview saved layout", color = p.text) }
            }
            previous?.let { old ->
                TextButton(onClick = {
                    presets.put("nav-undo", current)
                    edit = current.withNavigation(old)
                    model.updateLook(edit)
                }) { Text("Restore previous bar", color = p.text) }
            }
            TextButton(onClick = { edit = current.withNavigation(Look()); section = "layout" }) { Text("Preview default bar", color = p.text) }
        }
    }
    if (changed) TextButton(onClick = { edit = current }) { Text("Discard preview", color = p.text) }
    }
    }
}

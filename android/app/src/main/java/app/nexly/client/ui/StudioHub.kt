package app.nexly.client.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nexly.client.BuildConfig
import app.nexly.client.NexlyViewModel
import app.nexly.client.theme.NexlyPalette

private enum class Studio(val label: String, val note: String, val icon: ImageVector) {
    Appearance("Appearance", "Themes, color, type", Icons.Outlined.Palette),
    Navigation("Navigation", "Capsule, icons, layout", Icons.Outlined.Layers),
    Feed("Feed", "Density, posts, mutes", Icons.Outlined.ViewAgenda),
    Gestures("Gestures", "Swipes, taps, haptics", Icons.Outlined.TouchApp),
    Media("Media", "Playback, downloads", Icons.Outlined.PlayCircleOutline),
    Accounts("Accounts", "Profiles, sign-in", Icons.Outlined.AccountCircle),
    Privacy("Privacy & security", "Permissions, history", Icons.Outlined.Lock),
    Performance("Performance", "Battery, memory, data", Icons.Outlined.Speed),
    Smart("Smart features", "Collections, topics", Icons.Outlined.AutoAwesome),
    Organize("Organization", "Search, saves, drafts", Icons.Outlined.BookmarkBorder),
    Backup("Backup & recovery", "Export, import, reset", Icons.Outlined.CloudDownload),
    Experiments("Experimental", "Try focus mode", Icons.Outlined.Science),
    Packs("Module store", "Built-in packs, presets", Icons.Outlined.Widgets),
}

@Composable
internal fun Settings(
    model: NexlyViewModel,
    palette: NexlyPalette,
    onSaved: () -> Unit,
    onDrafts: () -> Unit,
    close: () -> Unit,
) {
    val current = model.session?.account ?: return
    val context = LocalContext.current
    key(current.id) {
        var section by rememberSaveable { mutableStateOf<Studio?>(null) }
        var query by rememberSaveable { mutableStateOf("") }
        val hubScroll = rememberScrollState()
        val presets = remember(current.id) { StudioPresets(context.applicationContext, current.id) }
        val back: () -> Unit = { if (section == null) close() else section = null }
        BackHandler(onBack = back)
        Column(
            Modifier.fillMaxSize().background(Brush.verticalGradient(
                listOf(palette.raised.copy(alpha = .28f), palette.ink, palette.ink)))
                .statusBarsPadding().navigationBarsPadding().imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier.widthIn(max = 830.dp).fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = back) {
                    Icon(if (section == null) Icons.Outlined.Close else Icons.AutoMirrored.Outlined.ArrowBack,
                        if (section == null) "Close settings" else "Back to Labs", tint = palette.text)
                }
                Column(Modifier.weight(1f)) {
                    Text(section?.label ?: "Nexly Labs", color = palette.text, fontWeight = FontWeight.Bold,
                        fontSize = 23.sp, letterSpacing = (-.55).sp, modifier = Modifier.semantics { heading() })
                    if (section == null) StudioNote("Settings, mods & tweaks", palette)
                }
                if (section != null) {
                    TextButton(onClick = close) { Text("Done", color = palette.text) }
                }
            }
            model.error?.let { error ->
                Row(Modifier.fillMaxWidth().background(palette.raised).padding(start = 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(error, color = palette.danger, modifier = Modifier.weight(1f), fontSize = 13.sp, maxLines = 3)
                    IconButton(onClick = model::dismissError) { Icon(Icons.Outlined.Close, "Dismiss", tint = palette.text) }
                }
            }
            key(section) {
                if (section == Studio.Navigation) {
                    BoxWithConstraints(Modifier.widthIn(max = 640.dp).fillMaxWidth().weight(1f)) {
                        NavigationStudio(model, palette, presets, pinPreview = maxHeight >= 575.dp && LocalDensity.current.fontScale <= 1.35f)
                    }
                } else {
                val scroll = if (section == null) hubScroll else rememberScrollState()
                Column(
                    Modifier.widthIn(max = if (section == null) 830.dp else 640.dp).fillMaxWidth()
                        .weight(1f).enter(section).verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 34.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (section) {
                        null -> StudioHome(model, palette, query, { query = it }) { section = it }
                        Studio.Appearance -> AppearanceStudio(model, palette)
                        Studio.Navigation -> Unit
                        Studio.Feed -> FeedStudio(model, palette)
                        Studio.Gestures -> GestureStudio(model, palette)
                        Studio.Media -> MediaStudio(model, palette)
                        Studio.Accounts -> AccountStudio(model, palette, presets, close)
                        Studio.Privacy -> PrivacyStudio(model, palette)
                        Studio.Performance -> PerformanceStudio(model, palette)
                        Studio.Smart -> SmartStudio(model, palette, onSaved, close)
                        Studio.Organize -> OrganizationStudio(model, palette, onSaved, onDrafts)
                        Studio.Backup -> BackupStudio(model, palette, presets)
                        Studio.Experiments -> ExperimentalStudio(model, palette)
                        Studio.Packs -> ModuleStudio(model, palette, presets)
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun StudioHome(
    model: NexlyViewModel, p: NexlyPalette, query: String, filter: (String) -> Unit, open: (Studio) -> Unit,
) {
    val account = model.session?.account ?: return
    val local = model.session?.isLocal == true
    SettingsCard(p) {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { open(Studio.Accounts) }
            .padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Avatar(account.portrait, account.name, 44.dp, p)
            Column(Modifier.weight(1f)) {
                Text(account.name, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                StudioNote(if (local) "On this device" else "@${account.handle}", p)
            }
            Icon(Icons.Outlined.SwapHoriz, "Switch account", tint = p.text)
        }
    }
    OutlinedTextField(
        value = query, onValueChange = { filter(it.take(60)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Search settings") },
        leadingIcon = { Icon(Icons.Outlined.Search, null, tint = p.muted) },
        trailingIcon = if (query.isEmpty()) null else {
            { IconButton(onClick = { filter("") }) { Icon(Icons.Outlined.Close, "Clear search", tint = p.text) } }
        },
        shape = CircleShape, colors = fieldColors(p),
    )
    val results = Studio.entries.filter {
        val keywords = when (it) {
            Studio.Appearance -> "text size font custom accent motion wallpaper amoled pastel"
            Studio.Navigation -> "dock blur glass shortcut track transparency opacity labels position width radius"
            Studio.Feed -> "media captions actions creator strip spacing rules hide"
            Studio.Gestures -> "sensitivity action vibration"
            Studio.Media -> "autoplay video quality photo cache storage"
            Studio.Privacy -> "secure screen lock clear history cache offline"
            Studio.Performance -> "rate refresh fps hz network saver"
            Studio.Organize -> "bookmarks feeds searches history"
            Studio.Smart -> "automatic saves organization"
            Studio.Accounts -> "switch add delete local cover sign out"
            Studio.Backup -> "restore settings reset"
            Studio.Packs -> "look modules restore"
            Studio.Experiments -> "header hide scroll"
        }
        "${it.label} ${it.note} $keywords".contains(query.trim(), ignoreCase = true)
    }
    if (results.isEmpty()) StudioNote("No settings match that search.", p)
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columnCount = when {
            maxWidth < 320.dp || fontScale > 1.35f -> 1
            maxWidth >= 675.dp -> 3
            else -> 2
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            results.chunked(columnCount).forEach { items ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items.forEach { studio ->
                        val shape = RoundedCornerShape(21.dp)
                        Column(Modifier.weight(1f).fillMaxHeight().clip(shape)
                            .background(Brush.linearGradient(listOf(p.raised, p.surface)))
                            .border(1.dp, p.line, shape)
                            .clickable(role = Role.Button) { open(studio) }.padding(14.dp)) {
                            StudioIcon(studio.icon, p)
                            Text(studio.label, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 10.dp))
                            StudioNote(studio.note, p)
                        }
                    }
                    repeat(columnCount - items.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    SettingsCard(p) {
        SettingsNavRow("Check for updates", model.updateNote ?: "Nexly ${BuildConfig.VERSION_NAME} · GitHub", Icons.Outlined.Refresh, p) {
            model.checkUpdate()
        }
    }
}

@Composable
private fun AccountStudio(model: NexlyViewModel, p: NexlyPalette, presets: StudioPresets, close: () -> Unit) {
    val current = model.session ?: return
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    SettingsCard(p) {
        model.accounts.forEachIndexed { index, account ->
            if (index > 0) SettingsDivider(p)
            val selected = account.id == current.account.id
            Row(Modifier.fillMaxWidth().clickable(enabled = !selected, role = Role.Button) {
                model.switchAccount(account.id)
                close()
            }.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Avatar(account.portrait, account.name, 42.dp, p)
                Column(Modifier.weight(1f)) {
                    Text(account.name, color = p.text, fontWeight = FontWeight.SemiBold)
                    StudioNote(if (account.id.startsWith("local-")) "On this device" else "@${account.handle}", p)
                }
                if (selected) Icon(Icons.Outlined.CheckCircle, "Active account", tint = p.text)
            }
        }
    }
    if (current.isLocal) LocalProfileEditor(model, p, current.account)
    StudioGroup("Profile view", p) {
        val look = model.look
        StudioChoice("Cover", look.profileCover, p, listOf("artwork", "gradient")) { model.updateLook(look.copy(profileCover = it)) }
        StudioNote("Changes how profiles look on this device. Other people still see the original cover on Reddit.", p)
        if (current.account.bio.isNotBlank()) Text(current.account.bio, color = p.text)
        if (!current.isLocal) LaunchedEffect(current.account.id) { model.refreshMe() }
    }
    StudioGroup("New local profile", p) {
        StudioNote("Keep a separate space for drafts, settings and saved posts on this device.", p)
        OutlinedTextField(name, { name = it.take(36) }, singleLine = true, label = { Text("Display name") },
            modifier = Modifier.fillMaxWidth(), colors = fieldColors(p))
        val duplicate = model.accounts.any { it.id.startsWith("local-") && it.name.equals(name.trim(), true) }
        if (duplicate) StudioNote("A local profile already uses that name. Pick a different name to tell them apart.", p)
        StudioButton("Create and switch", p, name.isNotBlank() && !duplicate) { model.startLocal(name.trim()); close() }
    }
    if (model.xConfigured) {
        SettingsCard(p) {
            SettingsNavRow("Add Reddit account", "Sign in with your Reddit account", Icons.Outlined.PersonAdd, p) {
                model.signIn { model.openAuth(context, it) }
            }
        }
    } else StudioNote("Reddit sign-in is available from the welcome screen. Local profiles work offline.", p)
    val action = if (current.isLocal) "Delete local profile" else "Sign out"
    TextButton(onClick = { confirm = true }) { Text(action, color = p.danger) }
    if (confirm) ConfirmStudio(
        "$action?",
        if (current.isLocal) "This permanently deletes ${current.account.name} and its data on this device, including drafts, saved posts and settings. To keep the data, switch profiles instead."
        else "This removes the session, drafts, local saves and settings for @${current.account.handle} from this device. To revoke access, sign out of Reddit in your browser.",
        action, { confirm = false },
    ) {
        confirm = false
        presets.clear()
        model.signOut()
        close()
    }
}

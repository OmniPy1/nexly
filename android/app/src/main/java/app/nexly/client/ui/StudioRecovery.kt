package app.nexly.client.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.nexly.client.NexlyViewModel
import app.nexly.client.data.Look
import app.nexly.client.data.LookCodec
import app.nexly.client.theme.NexlyPalette
import app.nexly.client.theme.rememberPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Account-specific snapshots contain only Look fields. Never place drafts, filters or sessions here. */
internal class StudioPresets(context: Context, id: String) {
    private val preferences = context.getSharedPreferences("nexly-studios-$id", Context.MODE_PRIVATE)
    fun put(slot: String, value: Look) = preferences.edit().putString(slot, LookCodec.encode(value)).apply()
    fun get(slot: String, base: Look): Look? {
        val raw = preferences.getString(slot, null) ?: return null
        return runCatching { LookCodec.decode(raw, base) }.getOrNull()
    }
    fun clear() = preferences.edit().clear().apply()
}

private fun Look.keepPrivacy(current: Look) = copy(
    secureScreen = current.secureScreen, saveTarget = current.saveTarget, offlineCache = current.offlineCache,
    panelHz = current.panelHz, lowRam = current.lowRam,
)

// These packs ship with the APK. They cannot contain executable code or fetch remote resources.
private data class Pack(val name: String, val description: String, val patch: (Look) -> Look)

private val builtInPacks = listOf(
    Pack("Night reader", "AMOLED Grey, large serif text, a quiet feed and no autoplay.") {
        it.copy(theme = "amoled", accent = "auto", fontStyle = "serif", typeScale = "lg", density = "roomy",
            hideStories = true, mediaFirst = false, autoPlay = "never", reduceMotion = true)
    },
    Pack("Photo journal", "Pastel Cloud, media-first cards, gallery carousel and captions.") {
        it.copy(theme = "pastel", accent = "auto", mediaFirst = true, feedStyle = "cards", mediaGrid = "carousel",
            captions = true, density = "regular", hideStories = false)
    },
    Pack("Pocket", "Mint & Cream, a compact feed and a rounded capsule with a Saved shortcut.") {
        it.copy(theme = "mint", accent = "auto", density = "compact", feedStyle = "flat", navIcons = "rounded",
            navShortcut = "saved", navLabels = false, navHeight = 56, navRadius = 28, navWidth = 90)
    },
    Pack("Low bandwidth", "Midnight Blue, Data Saver, low video quality and no autoplay.") {
        it.copy(theme = "midnight", accent = "auto", dataSaver = true, videoQuality = "low",
            autoPlay = "never", glass = false, reduceMotion = true)
    },
)

@Composable
internal fun ModuleStudio(model: NexlyViewModel, p: NexlyPalette, presets: StudioPresets) {
    val look = model.look
    var undo by remember { mutableStateOf(presets.get("module-undo", look)) }
    var saved by remember { mutableStateOf(presets.get("personal", look)) }
    val apply: (Look) -> Unit = { next ->
        presets.put("module-undo", look)
        undo = look
        model.updateLook(next.keepPrivacy(look))
    }
    StudioNote("These packs are built into Nexly. They change only the preferences listed. You can undo the last change here.", p)
    undo?.let { prior ->
        StudioButton("Restore previous settings", p, prior.keepPrivacy(look) != look) { apply(prior) }
    }
    StudioGroup("Your preset", p) {
        StudioNote("Keep one personal setup for this profile. Saving again replaces it. Privacy and save destinations stay separate.", p)
        StudioButton("Save current setup", p, saved != look) { presets.put("personal", look); saved = look }
        saved?.let { prior ->
            StudioButton("Apply saved setup", p, prior.keepPrivacy(look) != look) { apply(prior) }
        }
    }
    builtInPacks.forEach { pack ->
        val next = pack.patch(look)
        val preview = rememberPalette(next)
        SettingsCard(p) {
            ThemeArtwork(preview, Modifier.fillMaxWidth().height(74.dp))
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(pack.name, color = p.text, fontWeight = FontWeight.Bold)
                StudioNote(pack.description, p)
                StudioButton(if (next == look) "Applied" else "Apply pack", p, next != look) { apply(next) }
            }
        }
    }
}

private const val maxBackupBytes = 262_144

private fun readBackup(context: Context, file: Uri): String {
    require(file.scheme == "content")
    return requireNotNull(context.contentResolver.openInputStream(file)).use { input ->
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            require(n > 0 && n + bytes.size() <= maxBackupBytes)
            bytes.write(buffer, 0, n)
        }
        bytes.toString("UTF-8")
    }
}

@Composable
internal fun BackupStudio(model: NexlyViewModel, p: NexlyPalette, presets: StudioPresets) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val owner = model.session?.account ?: return
    var text by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<String?>(null) }
    var beforeImport by remember { mutableStateOf<String?>(null) }
    var reset by remember { mutableStateOf(false) }
    var undoReset by remember { mutableStateOf(presets.get("reset-undo", model.look)) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { file ->
        if (file != null && model.session?.account?.id == owner.id) {
            val contents = model.exportLook().toByteArray()
            scope.launch {
                message = runCatching {
                    withContext(Dispatchers.IO) {
                        require(file.scheme == "content" && contents.size <= maxBackupBytes)
                        requireNotNull(context.contentResolver.openOutputStream(file, "wt")).use { it.write(contents) }
                    }
                    "Backup saved."
                }.getOrDefault("Unable to save this backup. Check the file location and size limit.")
            }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { file ->
        if (file != null && model.session?.account?.id == owner.id) scope.launch {
            val contents = runCatching { withContext(Dispatchers.IO) { readBackup(context, file) } }.getOrNull()
            if (model.session?.account?.id == owner.id) {
                if (contents.isNullOrBlank()) message = "Choose a Nexly JSON file up to 256 KB."
                else pending = contents
            }
        }
    }
    StudioNote("Includes theme, navigation, settings, mutes and saved searches for ${owner.name}. Excludes sign-ins, drafts, bookmarks and saved presets. Exported files are readable by anyone with access.", p)
    if (message.isNotBlank()) Text(message, color = p.text, fontWeight = FontWeight.Medium)
    beforeImport?.let { snapshot ->
        StudioButton("Undo import", p) {
            if (model.importLook(snapshot)) {
                beforeImport = null
                message = "Previous settings restored."
            }
        }
    }
    SettingsCard(p) {
        SettingsNavRow("Export file", "Save as JSON", Icons.Outlined.FileUpload, p) {
            runCatching { export.launch("Nexly-settings.json") }.onFailure { message = "No file picker available." }
        }
        SettingsDivider(p)
        SettingsNavRow("Import file", "Choose a Nexly backup up to 256 KB", Icons.Outlined.FileDownload, p) {
            runCatching { open.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
                .onFailure { message = "No file picker available." }
        }
    }
    StudioGroup("Copy & paste", p) {
        StudioNote("The clipboard may sync across devices. Keep this text private.", p)
        StudioButton("Copy settings", p) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            message = runCatching {
                val payload = model.exportLook()
                require(payload.toByteArray().size <= maxBackupBytes)
                val clip = ClipData.newPlainText("Nexly settings", payload)
                if (Build.VERSION.SDK_INT >= 33) clip.description.extras = PersistableBundle().apply {
                    putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
                clipboard.setPrimaryClip(clip)
                "Settings copied."
            }.getOrDefault("Unable to copy these settings.")
        }
        OutlinedTextField(text, { if (it.length <= maxBackupBytes) text = it else message = "Backups are limited to 256 KB." },
            label = { Text("Paste backup") }, maxLines = 5, modifier = Modifier.fillMaxWidth(), colors = fieldColors(p))
        StudioButton("Restore pasted settings", p, text.isNotBlank()) { pending = text }
    }
    StudioGroup("Start fresh", p) {
        StudioNote("Reset preferences and themes. Keeps drafts, feeds, mutes, screen privacy, offline storage and save destination.", p)
        TextButton(onClick = { reset = true }) { Text("Reset preferences", color = p.danger) }
        undoReset?.let { prior ->
            TextButton(onClick = { model.updateLook(prior.keepPrivacy(model.look)) }, enabled = prior.keepPrivacy(model.look) != model.look) {
                Text("Undo reset")
            }
        }
    }
    pending?.let { raw ->
        val candidate = remember(raw, model.look) {
            runCatching {
                require(raw.toByteArray().size <= maxBackupBytes)
                LookCodec.decode(raw, model.look)
            }.getOrNull()
        }
        if (candidate == null) {
            AlertDialog(
                onDismissRequest = { pending = null },
                title = { Text("Incompatible backup") },
                text = { Text("Choose a valid Nexly settings file up to 256 KB. Your settings have not changed.") },
                confirmButton = { TextButton(onClick = { pending = null }) { Text("Close") } },
            )
        } else {
        val description = buildString {
            append("Replace settings, mutes and custom feeds for ${owner.name}?")
            append("\n\nTheme · ${app.nexly.client.theme.namedPalette(candidate.theme).name}")
            append("\nScreen privacy · ${if (candidate.secureScreen) "On" else "Off"}")
            if (model.session?.isLocal == false) {
                append("\nBookmarks · ${when (candidate.saveTarget) { "x" -> "X"; "both" -> "Device and X"; else -> "Device" }}")
                append("\nOffline Home · ${if (candidate.offlineCache) "On" else "Off"}")
            }
            if (candidate.gestures) append("\nSwipes · Left ${candidate.swipeLeft}, right ${candidate.swipeRight}")
            if (candidate.doubleTapLike) append("\nDouble-tap · Like")
            append("\n\nYou can undo this import until you leave this screen.")
        }
        ConfirmStudio("Restore settings?", description,
            "Restore", { pending = null }) {
            pending = null
            if (model.session?.account?.id == owner.id) {
                val now = model.exportLook()
                if (now.toByteArray().size > maxBackupBytes) {
                    message = "Current settings are too large to keep an undo copy. Remove some saved searches or rules."
                } else if (model.importLook(raw)) {
                    text = ""
                    beforeImport = now
                    message = "Settings restored."
                } else message = "Invalid or incompatible backup."
            }
        }
        }
    }
    if (reset) ConfirmStudio("Reset preferences?", "Restore Nexly defaults for ${owner.name}?", "Reset", { reset = false }) {
        reset = false
        val current = model.look
        undoReset = current
        presets.put("reset-undo", current)
        model.updateLook(Look().keepPrivacy(current).copy(fps = if (current.lowRam) minOf(current.panelHz, 60) else current.panelHz))
    }
}

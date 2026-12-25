package app.nexly.client.theme

import android.app.WallpaperManager
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val Ink = Color(0xFF000000)
val Surface = Color(0xFF121214)
val Raised = Color(0xFF1A1A1D)
val Line = Color(0xFF2C2C31)
val Text = Color(0xFFF2F2F3)
val Muted = Color(0xFFA3A3A8)
val Accent = Color(0xFFC9D0D8)
val AccentInk = Color(0xFF121316)
val Danger = Color(0xFFE2B1B1)

data class NexlyPalette(
    val ink: Color,
    val surface: Color,
    val raised: Color,
    val line: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val accentInk: Color,
    val danger: Color,
    val name: String,
)

private val Amoled = NexlyPalette(Ink, Surface, Raised, Line, Text, Muted, Accent, AccentInk, Danger, "AMOLED")
private val Gray = NexlyPalette(
    Color(0xFF101012), Color(0xFF1C1C1F), Color(0xFF2A2A2E), Color(0xFF3A3A40),
    Color(0xFFF2F2F3), Color(0xFFB0B0B6), Color(0xFFD0D0D4), Color(0xFF161618), Danger, "Gray",
)
private val Pastel = NexlyPalette(
    Color(0xFF120E14), Color(0xFF221824), Color(0xFF322434), Color(0xFF4A3450),
    Color(0xFFFFF4FA), Color(0xFFD7B8C8), Color(0xFFE7B7D8), Color(0xFF1A1016), Color(0xFFE8A0B4), "Pastel Cloud",
)
private val Mint = NexlyPalette(
    Color(0xFF0A120E), Color(0xFF14201A), Color(0xFF1E3026), Color(0xFF2E463A),
    Color(0xFFF3FFF8), Color(0xFFB7D4C6), Color(0xFF8FCBB0), Color(0xFF0C1612), Color(0xFFD4A0A0), "Mint",
)
private val Sunset = NexlyPalette(
    Color(0xFF140C0A), Color(0xFF241610), Color(0xFF362218), Color(0xFF4E3224),
    Color(0xFFFFF6F0), Color(0xFFE0C0B0), Color(0xFFE8A07A), Color(0xFF1A100C), Color(0xFFE8A0A0), "Sunset",
)
private val Ocean = NexlyPalette(
    Color(0xFF080E14), Color(0xFF101C28), Color(0xFF182838), Color(0xFF243848),
    Color(0xFFF4FAFF), Color(0xFFB0C8DC), Color(0xFF7EB6E8), Color(0xFF081018), Color(0xFFE0A0A8), "Ocean",
)
private val Lavender = NexlyPalette(
    Color(0xFF0E0C16), Color(0xFF1A1628), Color(0xFF282238), Color(0xFF3A304E),
    Color(0xFFF8F4FF), Color(0xFFC8B8E0), Color(0xFFB7A4E8), Color(0xFF120E1C), Color(0xFFE0A8C0), "Lavender",
)
private val Midnight = NexlyPalette(
    Color(0xFF050814), Color(0xFF0E1628), Color(0xFF162038), Color(0xFF243050),
    Color(0xFFF2F6FF), Color(0xFFA8B8D8), Color(0xFF6B8CFF), Color(0xFF080C18), Color(0xFFE0A0B0), "Midnight",
)

fun accentColor(name: String): Color = when (name) {
    "rose" -> Color(0xFFE7B7D8)
    "mint" -> Color(0xFF8FCBB0)
    "gold" -> Color(0xFFE8C07A)
    "violet" -> Color(0xFFB7A4E8)
    "crimson" -> Color(0xFFE53935)
    "ocean" -> Color(0xFF7EB6E8)
    else -> Color(0xFFC9D0D8)
}

fun namedPalette(theme: String): NexlyPalette = when (theme) {
    "gray" -> Gray
    "pastel" -> Pastel
    "mint" -> Mint
    "sunset" -> Sunset
    "ocean" -> Ocean
    "lavender" -> Lavender
    "midnight" -> Midnight
    else -> Amoled
}

val themeChoices = listOf(
    "amoled" to "AMOLED",
    "gray" to "Gray",
    "expressive" to "Expressive",
    "pastel" to "Pastel",
    "mint" to "Mint",
    "sunset" to "Sunset",
    "ocean" to "Ocean",
    "lavender" to "Lavender",
    "midnight" to "Midnight",
)

@Composable
fun rememberPalette(theme: String, accent: String = "ice"): NexlyPalette {
    val context = LocalContext.current
    val named = namedPalette(theme)
    val tinted = named.copy(accent = accentColor(accent))
    if (theme != "expressive") return tinted
    return remember(theme) {
        runCatching {
            if (Build.VERSION.SDK_INT >= 31) {
                val scheme = dynamicDarkColorScheme(context)
                NexlyPalette(
                    ink = Color.Black,
                    surface = Color(0xFF0C0C0E),
                    raised = scheme.surfaceVariant.copy(alpha = 1f),
                    line = scheme.outline.copy(alpha = 0.45f),
                    text = Color(0xFFF7F7F8),
                    muted = scheme.onSurfaceVariant,
                    accent = scheme.primary,
                    accentInk = scheme.onPrimary,
                    danger = scheme.error,
                    name = "Expressive",
                )
            } else {
                val colors = WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                val seed = colors?.primaryColor?.toArgb()?.let { Color(it) } ?: Accent
                Amoled.copy(accent = seed, name = "Expressive")
            }
        }.getOrDefault(Amoled.copy(name = "Expressive"))
    }
}

@Composable
fun NexlyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Ink,
            surface = Surface,
            surfaceVariant = Raised,
            primary = Accent,
            onPrimary = AccentInk,
            onBackground = Text,
            onSurface = Text,
            onSurfaceVariant = Muted,
            error = Danger,
        ),
        content = content,
    )
}

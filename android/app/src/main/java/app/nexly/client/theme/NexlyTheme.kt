package app.nexly.client.theme

import android.os.Build
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import app.nexly.client.data.Look

val Ink = Color.Black
val Surface = Color(0xFF111215)
val Raised = Color(0xFF202126)
val Line = Color(0xFF303137)
val Text = Color(0xFFF8F8FA)
val Muted = Color(0xFFADB0BB)
val Accent = Color(0xFFD9DCE4)
val AccentInk = Color(0xFF13141A)
val Danger = Color(0xFFFF9B9F)

data class NexlyPalette(
    val ink: Color, val surface: Color, val raised: Color, val line: Color,
    val text: Color, val muted: Color, val accent: Color, val accentInk: Color,
    val danger: Color, val name: String,
    val glow: Color = accent, val haze: Color = raised,
) {
    val dark get() = ink.luminance() < 0.18f
}

private val amoled = NexlyPalette(Ink, Surface, Raised, Line, Text, Muted, Accent, AccentInk, Danger, "AMOLED Grey")
private val amoledBlack = NexlyPalette(
    Color.Black, Color.Black, Color(0xFF0A0A0A), Color(0xFF1A1A1A),
    Text, Muted, Accent, AccentInk, Danger, "AMOLED Black"
)
private fun rgb(v: Int) = Color(v or 0xFF000000.toInt())
private fun light(name: String, bg: Int, shade: Int, accent: Int, glow: Int, haze: Int) =
    NexlyPalette(rgb(bg), Color.White, rgb(shade), lerp(rgb(shade), rgb(0x403857), .14f),
        rgb(0x191727), rgb(0x565267), rgb(accent), Color.White, rgb(0xA52243), name, rgb(glow), rgb(haze))

private val palettes = linkedMapOf(
    "amoled" to amoled,
    "amoled-black" to amoledBlack,
    "pastel" to light("Pastel Cloud", 0xFCF4FB, 0xF1E5F8, 0x774295, 0xFFBEDF, 0xBCCFFF),
    "mint" to light("Mint & Cream", 0xFAF9F1, 0xE1F0E6, 0x14664E, 0x8BE3C0, 0xF5E4BC),
    "sunset" to light("Sunset Glow", 0xFFF6EF, 0xFFE4DD, 0xAB402C, 0xFFACC3, 0xFFC18C),
    "ocean" to light("Ocean Breeze", 0xF2F9FF, 0xDEEFFB, 0x11618A, 0x88DCD8, 0x97C8FC),
    "lavender" to light("Lavender Mist", 0xF7F3FF, 0xEAE1FF, 0x6540A5, 0xDBB3FC, 0xAAA8FC),
    "midnight" to NexlyPalette(rgb(0x050C1D), rgb(0x101B31), rgb(0x1B2B48), rgb(0x293C60),
        rgb(0xF3F6FF), rgb(0xA8B8D5), rgb(0xA8C9FF), rgb(0x091936), Danger, "Midnight Blue", rgb(0x516DD4), rgb(0x2095B5)),
    "custom" to light("Custom", 0xF6F3FF, 0xECE7FF, 0x674BB5, 0xE9ACFC, 0x99C8FE),
    "gray" to amoled.copy(ink = rgb(0x101114), surface = rgb(0x1C1E22), raised = rgb(0x282B32), name = "Graphite"),
    "expressive" to amoled.copy(name = "Wallpaper"),
)
val themeChoices = palettes.map { it.key to it.value.name }
fun namedPalette(theme: String) = palettes[theme] ?: amoled
fun accentColor(name: String): Color = when (name) {
    "rose" -> rgb(0xEB91C3)
    "mint" -> rgb(0x7BE2B5)
    "gold" -> rgb(0xFFC079)
    "violet" -> rgb(0xC0A3FF)
    "crimson" -> rgb(0xFF6A83)
    "ocean" -> rgb(0x88CFFF)
    else -> Accent
}

internal fun contrast(a: Color, b: Color): Float {
    val x = a.luminance() + .05f
    val y = b.luminance() + .05f
    return maxOf(x, y) / minOf(x, y)
}
private fun readable(bg: Color) = if (contrast(Color.Black, bg) > contrast(Color.White, bg)) Color.Black else Color.White
private fun accessible(c: Color, bg: Color, surface: Color): Color {
    val target = readable(bg)
    return (0..20).map { lerp(c, target, it / 20f) }
        .firstOrNull { contrast(it, bg) >= 4.5f && contrast(it, surface) >= 4.5f } ?: target
}
private fun hex(v: String, fallback: Color) =
    if (v.matches(Regex("#[0-9a-fA-F]{6}"))) rgb(v.drop(1).toInt(16)) else fallback

fun paletteFor(look: Look, wallpaper: Color? = null): NexlyPalette {
    val p = namedPalette(look.theme)
    if (look.theme == "custom") {
        val bg = hex(look.customBackground, p.ink)
        val fg = readable(bg)
        val rawSurface = hex(look.customSurface, p.surface)
        val surface = if (contrast(fg, rawSurface) >= 4.5f) rawSurface else bg
        val rawAccent = if (look.accent == "auto") hex(look.customAccent, p.accent) else accentColor(look.accent)
        val accent = accessible(rawAccent, bg, surface)
        val raised = lerp(surface, fg, .07f).takeIf { contrast(it, fg) >= 4.5f } ?: surface
        return p.copy(ink = bg, surface = surface, raised = raised, line = lerp(surface, fg, .17f),
            text = fg, muted = accessible(lerp(fg, bg, .32f), bg, surface), accent = accent,
            accentInk = readable(accent), danger = accessible(p.danger, bg, surface), glow = rawAccent, haze = surface)
    }
    val tint = when {
        look.accent != "auto" -> accentColor(look.accent)
        look.theme == "expressive" && wallpaper != null -> wallpaper
        else -> return p
    }
    val accent = accessible(tint, p.ink, p.surface)
    return p.copy(accent = accent, accentInk = readable(accent), glow = tint)
}

@Composable
fun rememberPalette(look: Look): NexlyPalette {
    val context = LocalContext.current
    val wallpaper = if (look.theme == "expressive") remember(context) {
        runCatching {
            if (Build.VERSION.SDK_INT >= 31) dynamicDarkColorScheme(context).primary
            else if (Build.VERSION.SDK_INT >= 27) android.app.WallpaperManager.getInstance(context)
                .getWallpaperColors(android.app.WallpaperManager.FLAG_SYSTEM)?.primaryColor?.toArgb()?.let { Color(it) }
            else Accent
        }.getOrNull()
    } else null
    return remember(look.theme, look.accent, look.customAccent, look.customBackground, look.customSurface, wallpaper) {
        paletteFor(look, wallpaper)
    }
}

@Composable
fun NexlyTheme(look: Look, palette: NexlyPalette, content: @Composable () -> Unit) {
    val colors = remember(palette) {
        (if (palette.dark) darkColorScheme() else lightColorScheme()).copy(
            background = palette.ink, onBackground = palette.text, surface = palette.surface, onSurface = palette.text,
            surfaceVariant = palette.raised, onSurfaceVariant = palette.muted,
            surfaceContainer = palette.surface, surfaceContainerLow = palette.surface, surfaceContainerHigh = palette.raised,
            surfaceContainerHighest = palette.raised, surfaceContainerLowest = palette.ink, surfaceTint = palette.accent,
            primary = palette.accent, onPrimary = palette.accentInk, primaryContainer = palette.raised,
            onPrimaryContainer = palette.text, secondary = palette.accent, onSecondary = palette.accentInk,
            secondaryContainer = palette.raised, onSecondaryContainer = palette.text, tertiary = palette.accent,
            onTertiary = palette.accentInk, outline = palette.muted, outlineVariant = palette.line,
            error = palette.danger, inverseSurface = palette.text, inverseOnSurface = palette.ink, inversePrimary = palette.ink,
        )
    }
    val type = remember(look.fontStyle) {
        val family = when (look.fontStyle) {
            "mono" -> FontFamily.Monospace
            "serif" -> FontFamily.Serif
            else -> FontFamily.SansSerif
        }
        with(Typography()) {
            copy(displayLarge = displayLarge.copy(fontFamily = family), displayMedium = displayMedium.copy(fontFamily = family),
                displaySmall = displaySmall.copy(fontFamily = family), headlineLarge = headlineLarge.copy(fontFamily = family),
                headlineMedium = headlineMedium.copy(fontFamily = family), headlineSmall = headlineSmall.copy(fontFamily = family),
                titleLarge = titleLarge.copy(fontFamily = family), titleMedium = titleMedium.copy(fontFamily = family),
                titleSmall = titleSmall.copy(fontFamily = family), bodyLarge = bodyLarge.copy(fontFamily = family),
                bodyMedium = bodyMedium.copy(fontFamily = family), bodySmall = bodySmall.copy(fontFamily = family),
                labelLarge = labelLarge.copy(fontFamily = family), labelMedium = labelMedium.copy(fontFamily = family),
                labelSmall = labelSmall.copy(fontFamily = family))
        }
    }
    MaterialTheme(colorScheme = colors, typography = type, content = content)
}

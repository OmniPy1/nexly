package app.nexly.client.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Ink = Color(0xFF000000)
val Surface = Color(0xFF121214)
val Raised = Color(0xFF1A1A1D)
val Text = Color(0xFFF2F2F3)
val Muted = Color(0xFFA3A3A8)
val Accent = Color(0xFFC9D0D8)
val AccentInk = Color(0xFF121316)
val Danger = Color(0xFFE2B1B1)

private val Colors = darkColorScheme(
    background = Ink,
    surface = Surface,
    surfaceVariant = Raised,
    primary = Accent,
    onPrimary = AccentInk,
    onBackground = Text,
    onSurface = Text,
    onSurfaceVariant = Muted,
    error = Danger,
)

@Composable
fun NexlyTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}

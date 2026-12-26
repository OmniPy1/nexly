package app.nexly.client.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import app.nexly.client.theme.NexlyPalette

@Composable
internal fun Avatar(url: String?, label: String, size: Dp, palette: NexlyPalette, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(Brush.linearGradient(listOf(palette.raised, palette.haze.copy(.6f)))),
        contentAlignment = Alignment.Center) {
        Text(label.firstOrNull()?.uppercase() ?: "·", color = palette.text, fontWeight = FontWeight.SemiBold)
        if (!url.isNullOrBlank()) AsyncImage(mediaRequest(url), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
internal fun fieldColors(palette: NexlyPalette) = OutlinedTextFieldDefaults.colors(
    focusedTextColor = palette.text, unfocusedTextColor = palette.text,
    focusedBorderColor = palette.accent, unfocusedBorderColor = palette.line,
    cursorColor = palette.accent, focusedLabelColor = palette.accent, unfocusedLabelColor = palette.muted
)

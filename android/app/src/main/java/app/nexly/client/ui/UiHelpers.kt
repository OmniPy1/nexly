package app.nexly.client.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

fun Modifier.bounce(onClick: () -> Unit = {}): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring())
    this.clickable(interactionSource = interaction, indication = null, onClick = onClick)
        .graphicsLayer { scaleX = scale; scaleY = scale }
}

internal fun compact(n: Int): String {
    val factor = when { n >= 1_000_000 -> 1_000_000; n >= 1000 -> 1000; else -> return n.toString() }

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

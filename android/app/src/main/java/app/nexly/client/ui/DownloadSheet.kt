package app.nexly.client.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nexly.client.data.MediaItem
import app.nexly.client.data.VideoVariant
import app.nexly.client.data.photoFormats
import app.nexly.client.data.photoSizes
import app.nexly.client.theme.NexlyPalette
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

/** The popup every photo and video opens to pick a size or quality and a format before saving. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadSheet(
    item: MediaItem,
    palette: NexlyPalette,
    defaultFormat: String,
    defaultSize: String = "original",
    onConfirm: (size: String, format: String, variant: VideoVariant?) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val video = item.isVideo
    var size by remember { mutableStateOf(if (defaultSize in photoSizes) defaultSize else "original") }
    var format by remember { mutableStateOf(if (defaultFormat in photoFormats) defaultFormat else "jpg") }
    val variants = item.variants.ifEmpty { listOf(VideoVariant(item.url)) }
    var variant by remember { mutableStateOf(variants.maxByOrNull { it.bitrate } ?: variants.first()) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = palette.surface,
        contentColor = palette.text,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).background(palette.raised)) {
                    val still = item.preview ?: if (!video) item.url else null
                    if (still != null) AsyncImage(still, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                Column(Modifier.padding(start = 14.dp).weight(1f)) {
                    Text(if (video) "Save video" else "Save photo", color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (video) "MP4 · ${variants.size} quality option${if (variants.size == 1) "" else "s"}" else "Pick a size and a format",
                        color = palette.muted,
                        fontSize = 13.sp,
                    )
                }
            }
            if (video) {
                SheetLabel("Quality", palette)
                variants.forEachIndexed { index, option ->
                    val on = option == variant
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(14.dp))
                            .background(if (on) palette.accent else palette.raised)
                            .bounce { variant = option }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(option.label, color = if (on) palette.accentInk else palette.text, modifier = Modifier.weight(1f))
                        if (index == 0) Text("Best", color = if (on) palette.accentInk else palette.muted, fontSize = 12.sp)
                    }
                }
            } else {
                SheetLabel("Size", palette)
                Chips(photoSizes, size, palette) { size = it }
                SheetLabel("Format", palette)
                Chips(photoFormats, format, palette) { format = it }
                Text(
                    when (size) {
                        "upscale" -> "Saves a 2× copy, up to 4096 px. This is a local upscale, not a new photo from X."
                        "original" -> "Full resolution straight from X."
                        "large" -> "Up to 2048 px on the long side."
                        "medium" -> "Up to 1200 px. Good for sharing."
                        else -> "Up to 680 px. Smallest file."
                    },
                    color = palette.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            Button(
                onClick = {
                    onConfirm(size, if (video) "mp4" else format, if (video) variant else null)
                    scope.launch { state.hide() }.invokeOnCompletion { onDismiss() }
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentInk),
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp).height(52.dp),
            ) {
                Icon(Icons.Filled.Download, null, modifier = Modifier.size(18.dp))
                Text(
                    if (video) "  Download ${variant.size.ifBlank { "MP4" }}" else "  Download ${size.replaceFirstChar { it.uppercase() }} ${format.uppercase()}",
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun SheetLabel(text: String, palette: NexlyPalette) {
    Text(text, color = palette.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
}

@Composable
private fun Chips(values: List<String>, current: String, palette: NexlyPalette, onPick: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { value ->
            val on = value == current
            Text(
                value.replaceFirstChar { it.uppercase() },
                color = if (on) palette.accentInk else palette.text,
                fontSize = 14.sp,
                modifier = Modifier.clip(RoundedCornerShape(14.dp))
                    .background(if (on) palette.accent else palette.raised)
                    .border(1.dp, if (on) palette.accent else palette.line, RoundedCornerShape(14.dp))
                    .bounce { onPick(value) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

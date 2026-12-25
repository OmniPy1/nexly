package app.nexly.client.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nexly.client.NexlyViewModel
import app.nexly.client.theme.NexlyPalette

@Composable
fun LabsPanel(model: NexlyViewModel, palette: NexlyPalette) {
    Column(Modifier.padding(16.dp)) {
        Text("Nexly Labs", color = palette.text, fontSize = 20.sp)
        Text("Full Mods & Tweaks: theme, density, action bar, media grid, gestures, saves, mutes, drafts, custom feeds.", color = palette.muted)
    }
}

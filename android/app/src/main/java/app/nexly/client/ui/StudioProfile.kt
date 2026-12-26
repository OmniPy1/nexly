package app.nexly.client.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import app.nexly.client.NexlyViewModel
import app.nexly.client.data.Account
import app.nexly.client.theme.NexlyPalette
import coil.compose.AsyncImage

@Composable
internal fun LocalProfileEditor(model: NexlyViewModel, p: NexlyPalette, account: Account) {
    var expanded by rememberSaveable(account.id) { mutableStateOf(false) }
    if (!expanded) {
        SettingsCard(p) {
            SettingsNavRow("Edit local profile", "Photo, cover, name and bio", Icons.Outlined.Edit, p) { expanded = true }
        }
        return
    }
    var name by rememberSaveable { mutableStateOf(account.name) }
    var bio by rememberSaveable { mutableStateOf(account.bio) }
    var city by rememberSaveable { mutableStateOf(account.location) }
    var portrait by remember { mutableStateOf<Uri?>(null) }
    var banner by remember { mutableStateOf<Uri?>(null) }
    val pickPortrait = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { if (it != null) portrait = it }
    val pickCover = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { if (it != null) banner = it }
    StudioGroup("Edit local profile", p) {
        StudioNote("Only this profile changes. Choose Artwork under Cover to show your cover photo.", p)
        Box(Modifier.fillMaxWidth().height(146.dp)) {
            val hero = banner?.toString() ?: account.banner
            if (hero == null) ThemeArtwork(p, Modifier.fillMaxWidth().height(116.dp))
            else AsyncImage(mediaRequest(hero), "Cover preview", Modifier.fillMaxWidth().height(116.dp)
                .clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
            Avatar(portrait?.toString() ?: account.portrait, name, 68.dp, p,
                Modifier.align(Alignment.BottomStart).padding(start = 12.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { pickPortrait.launch("image/*") }) { Text("Photo") }
            TextButton(onClick = { pickCover.launch("image/*") }) { Text("Cover") }
        }
        OutlinedTextField(name, { name = it.take(48) }, label = { Text("Name") },
            singleLine = true, modifier = Modifier.fillMaxWidth(), colors = fieldColors(p))
        OutlinedTextField(bio, { bio = it.take(240) }, label = { Text("Bio") },
            minLines = 2, modifier = Modifier.fillMaxWidth(), colors = fieldColors(p))
        OutlinedTextField(city, { city = it.take(60) }, label = { Text("Location") },
            singleLine = true, modifier = Modifier.fillMaxWidth(), colors = fieldColors(p))
        StudioButton("Save local profile", p, name.isNotBlank() && !model.busy) {
            model.editPortfolio(account.id, name, bio, city, portrait, banner) { expanded = false }
        }
        TextButton(onClick = { expanded = false }, enabled = !model.busy) { Text("Cancel") }
    }
}

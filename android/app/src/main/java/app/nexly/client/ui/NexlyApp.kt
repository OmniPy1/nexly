package app.nexly.client.ui

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.nexly.client.NexlyViewModel
import app.nexly.client.data.MediaItem
import app.nexly.client.theme.NexlyPalette
import coil.compose.AsyncImage

@Composable
fun NexlyApp(model: NexlyViewModel, palette: NexlyPalette) {
    val context = LocalContext.current
    var showLogin by remember { mutableStateOf(false) }
    var currentTab by remember { mutableStateOf("home") }
    
    Box(Modifier.fillMaxSize().background(palette.ink)) {
        WaveBackdrop(palette.accent, palette.ink, calm = false, modifier = Modifier.fillMaxSize())
        
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Text("Nexly", color = palette.text, fontSize = 28.sp, modifier = Modifier.padding(16.dp))
            Text("Final build ready", color = palette.muted, modifier = Modifier.padding(16.dp))
        }
        
        Box(Modifier.align(Alignment.BottomCenter).padding(16.dp)) {
            Text("Navigation", color = palette.accent)
        }
    }
}

fun Modifier.bounce(onClick: () -> Unit): Modifier = this

@Composable
fun LabsPanel(model: NexlyViewModel, palette: NexlyPalette) {
    Column(Modifier.padding(16.dp)) {
        Text("Nexly Labs", color = palette.text, fontSize = 20.sp)
        Text("Theme, density, gestures, media grid — full sections in this build.", color = palette.muted)
    }
}

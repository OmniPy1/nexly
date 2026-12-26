package app.nexly.client.ui
import androidx.compose.runtime.*

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nexly.client.NexlyViewModel
import app.nexly.client.theme.NexlyPalette
import app.nexly.client.theme.namedPalette
import app.nexly.client.theme.themeChoices

@Composable
internal fun NexlyMark(p: NexlyPalette, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val a = Offset(w * .14f, h * .80f)
        val b = Offset(w * .39f, h * .20f)
        val c = Offset(w * .63f, h * .80f)
        val d = Offset(w * .86f, h * .20f)
        val sheen = if (p.dark) p.text else p.accent
        val stroke = w * .24f
        drawLine(Brush.linearGradient(listOf(p.glow, sheen), a, b), a, b, stroke, StrokeCap.Round)
        drawLine(Brush.linearGradient(listOf(sheen, p.muted, p.accent), b, c), b, c, stroke, StrokeCap.Round)
        drawLine(Brush.linearGradient(listOf(p.accent, sheen), c, d), c, d, stroke, StrokeCap.Round)
    }
}

/** Shared swatch. The ribbon is drawn in device space, even in tiny preview tiles. */
@Composable
internal fun ThemeArtwork(palette: NexlyPalette, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (h == 0f || w == 0f) return@Canvas
        val dark = palette.dark
        val light = if (dark) palette.glow else Color.White
        drawRect(Brush.linearGradient(listOf(palette.ink, palette.haze, palette.glow)))
        if (palette.name == "AMOLED Grey") drawRect(Color.Black.copy(.86f))
        for (i in 0..3) {
            val y = h * (.56f + .10f * i)
            val ribbon = Path().apply {
                moveTo(0f, y + h * .18f)
                cubicTo(w * .31f, y + h * .16f, w * .31f, y - h * .47f, w * .57f, y - h * .20f)
                cubicTo(w * .78f, y + h * .01f, w * .93f, y - h * .28f, w, y - h * .47f)
            }
            drawPath(ribbon, light.copy(alpha = .55f / (i + 1)), style = Stroke(.75.dp.toPx()))
            ribbon.lineTo(w, h)
            ribbon.lineTo(0f, h)
            ribbon.close()
            drawPath(ribbon, Brush.verticalGradient(listOf(light.copy(alpha = if (dark) .32f else .54f),
                palette.ink.copy(if (dark) .92f else .17f)), startY = y - .24f * h, endY = y + .2f * h))
        }
    }
}

@Composable
internal fun Welcome(model: NexlyViewModel, p: NexlyPalette) {
    var setup by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    androidx.activity.compose.BackHandler(setup) { setup = false }
    Box(Modifier.fillMaxSize().background(p.ink), contentAlignment = Alignment.Center) {
        if (!model.look.reduceMotion && !model.look.lowRam)
            WaveBackdrop(p.glow, p.ink, model.look.smoothness == "calm", Modifier.fillMaxSize())
        else ThemeArtwork(p, Modifier.fillMaxSize())
        Column(Modifier.widthIn(max = 464.dp).fillMaxWidth().systemBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 26.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            NexlyMark(p, Modifier.size(if (setup) 66.dp else 94.dp))
            Text(if (setup) "Your space" else "Nexly", color = p.text, fontSize = if (setup) 34.sp else 46.sp,
                letterSpacing = (-1.7).sp, fontWeight = FontWeight.Bold)
            Text(if (setup) "Choose your name and colors." else "Social. Personalized. Yours.", color = p.text.copy(.86f),
                fontSize = 16.sp, modifier = Modifier.padding(top = 4.dp, bottom = 30.dp))
            if (setup) {
                OutlinedTextField(name, { name = it.take(36) }, singleLine = true,
                    label = { Text("Display name") }, colors = fieldColors(p),
                    shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth())
                LazyRow(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(themeChoices.take(7), key = { it.first }) { (id, label) ->
                        Column(Modifier.width(96.dp).clip(RoundedCornerShape(16.dp)).background(p.surface)
                            .border(if (id == model.look.theme) 2.dp else 1.dp, if (id == model.look.theme) p.accent else p.line, RoundedCornerShape(16.dp))
                            .clickable { model.updateLook(model.look.copy(theme = id, accent = "auto")) }.padding(5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            ThemeArtwork(namedPalette(id), Modifier.fillMaxWidth().height(62.dp).clip(RoundedCornerShape(12.dp)))
                            Text(label, color = p.text, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 2,
                                modifier = Modifier.padding(vertical = 6.dp))
                        }
                    }
                }
                Text("Real X account only. No sample or fake profiles.",
                    color = p.text, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(bottom = 18.dp))
            } else {
                listOf(Icons.Outlined.Palette to "Choose your theme", Icons.Outlined.Tune to "Personalize your feed",
                    Icons.Outlined.PeopleOutline to "Switch between profiles").forEach { (icon, label) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(20.dp))
                        .background(p.surface.copy(.82f)).border(1.dp, p.line, RoundedCornerShape(20.dp)).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, tint = p.accent, modifier = Modifier.size(23.dp))
                        Text(label, color = p.text, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 13.dp))
                    }
                }
                Spacer(Modifier.height(22.dp))
            }
            model.error?.let { Text(it, color = p.danger, modifier = Modifier.padding(bottom = 14.dp)) }
            var cookie by remember { mutableStateOf(false) }
            if (cookie) {
                CookieLoginScreen(p, { cookies -> cookie = false; model.webSignIn(cookies) }) { cookie = false }
            } else {
                Button(
                    onClick = { cookie = true },
                    enabled = !model.busy,
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.accentInk),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) { Text("Sign in with X", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                Text("Uses your real X account. No sample or fake profiles.", color = p.muted, fontSize = 13.sp,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                if (model.xConfigured) TextButton(onClick = { model.signIn { model.openAuth(context, it) } }, enabled = !model.busy) {
                    Text("Or use OAuth", color = p.text)
                }
            }
        }
    }
}

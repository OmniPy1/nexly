package app.nexly.client.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nexly.client.theme.NexlyPalette
import app.nexly.client.theme.NexlyTokens
import kotlin.math.roundToInt

@Composable
internal fun SettingsCard(palette: NexlyPalette, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .clip(NexlyTokens.cardShape)
            .background(if (palette.background == Color(0xFF000000)) Color(0xFF0A0A0A) else palette.surface)
            .border(1.dp, palette.line.copy(alpha = 0.4f), NexlyTokens.cardShape),
        content = content,
    )
}

@Composable
internal fun StudioGroup(title: String, p: NexlyPalette, content: @Composable ColumnScope.() -> Unit) {
    Text(title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 17.sp,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp).semantics { heading() })
    SettingsCard(p) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
    }
}

@Composable
internal fun StudioNote(text: String, p: NexlyPalette) {
    Text(text, color = p.muted, fontSize = 13.sp, lineHeight = 19.sp)
}

@Composable
internal fun StudioIcon(icon: ImageVector, p: NexlyPalette) {
    Box(Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(p.accent.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = p.text, modifier = Modifier.size(21.dp))
    }
}

@Composable
internal fun SettingsNavRow(title: String, subtitle: String, icon: ImageVector, palette: NexlyPalette, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StudioIcon(icon, palette)
        Column(Modifier.weight(1f)) {
            Text(title, color = palette.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) StudioNote(subtitle, palette)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = palette.muted)
    }
}

@Composable
internal fun SettingsSwitchRow(title: String, subtitle: String, checked: Boolean, palette: NexlyPalette, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = palette.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) StudioNote(subtitle, palette)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = palette.accent, checkedThumbColor = palette.accentInk,
                uncheckedTrackColor = palette.raised, uncheckedThumbColor = palette.muted,
                uncheckedBorderColor = palette.muted,
            ),
        )
    }
}

@Composable
internal fun SettingsDivider(palette: NexlyPalette) {
    HorizontalDivider(color = palette.line)
}

@Composable
internal fun StudioChoice(label: String, current: String, p: NexlyPalette, choices: List<String>, onChange: (String) -> Unit) {
    Text(label, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(top = 4.dp))
    ChoiceRow(choices, current, p, onChange)
}

@Composable
internal fun StudioSlider(label: String, value: Int, range: IntRange, p: NexlyPalette, unit: String = "dp", onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = p.text, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text("$value $unit", color = p.muted, fontSize = 13.sp)
    }
    Slider(
        value = value.toFloat(),
        onValueChange = { onChange(it.roundToInt().coerceIn(range)) },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.raised),
    )
}

@Composable
internal fun StudioButton(label: String, p: NexlyPalette, enabled: Boolean = true, click: () -> Unit) {
    Button(
        onClick = click, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.accentInk),
    ) { Text(label, fontWeight = FontWeight.SemiBold) }
}

@Composable
internal fun ConfirmStudio(title: String, body: String, action: String, cancel: () -> Unit, confirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = cancel,
        title = { Text(title) },
        text = { Text(body) },
        dismissButton = { TextButton(onClick = cancel) { Text("Cancel") } },
        confirmButton = { TextButton(onClick = confirm) { Text(action) } },
    )
}

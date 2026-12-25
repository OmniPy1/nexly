package app.nexly.client.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * NexVibe / Nuvio design language for Nexly.
 * Large-radius cards, layered surfaces, consistent spacing and type.
 */
object NexlyTokens {
    object Space {
        val s4 = 4.dp
        val s8 = 8.dp
        val s12 = 12.dp
        val s14 = 14.dp
        val s16 = 16.dp
        val s20 = 20.dp
        val s24 = 24.dp
        val s32 = 32.dp
    }
    object Radius {
        val card = 24.dp
        val compact = 12.dp
        val button = 16.dp
        val sheet = 24.dp
        val chip = 999.dp
        val avatar = 999.dp
    }
    object Type {
        val labelSm = 12.sp
        val bodySm = 13.sp
        val bodyApp = 15.sp
        val bodyLg = 16.sp
        val titleSm = 18.sp
        val titleMd = 22.sp
        val titleLg = 28.sp
    }
    val cardShape = RoundedCornerShape(Radius.card)
    val compactShape = RoundedCornerShape(Radius.compact)
    val buttonShape = RoundedCornerShape(Radius.button)
    val sheetShape = RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet)
    val chipShape = RoundedCornerShape(Radius.chip)
}

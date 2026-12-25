package app.nexly.client.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.sin

/**
 * Layered silver sine waves drifting behind the Welcome screen. On low-RAM phones the waves
 * still draw but move slower, so the screen never janks.
 */
@Composable
fun WaveBackdrop(accent: Color, base: Color, calm: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "waves")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(if (calm) 14000 else 7000, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    val swell by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(if (calm) 9000 else 4200), RepeatMode.Reverse),
        label = "swell",
    )
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(base, accent.copy(alpha = 0.08f), base)))
        val layers = 4
        for (layer in 0 until layers) {
            val t = layer / layers.toFloat()
            val baseline = size.height * (0.58f + t * 0.1f)
            val amplitude = size.height * 0.035f * swell * (1f + t)
            val length = size.width * (0.9f + t * 0.5f)
            val path = Path().apply {
                moveTo(0f, size.height)
                lineTo(0f, baseline)
                var x = 0f
                val step = size.width / 48f
                while (x <= size.width + step) {
                    val y = baseline + amplitude * sin((x / length) * 2f * PI.toFloat() + phase * (1f + t * 0.6f) + layer)
                    lineTo(x, y)
                    x += step
                }
                lineTo(size.width, size.height)
                close()
            }
            drawPath(
                path,
                Brush.verticalGradient(
                    listOf(accent.copy(alpha = 0.18f - t * 0.03f), base.copy(alpha = 0.0f)),
                    startY = baseline - amplitude,
                    endY = size.height,
                ),
            )
        }
        drawCircle(
            Brush.radialGradient(listOf(accent.copy(alpha = 0.16f), Color.Transparent), center = Offset(size.width * 0.8f, size.height * 0.18f), radius = size.width * 0.6f * swell),
            radius = size.width * 0.6f * swell,
            center = Offset(size.width * 0.8f, size.height * 0.18f),
        )
    }
}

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
 * Full high-quality animated silver sine wave backdrop for the Welcome / login screen.
 * Waves are positioned higher so the animation is clearly visible above the sign-in controls.
 * Multiple layered waves with independent phase and amplitude for a rich, fluid look.
 */
@Composable
fun WaveBackdrop(accent: Color, base: Color, calm: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "waves")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            tween(durationMillis = if (calm) 12000 else 5500, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "phase",
    )
    val swell by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            tween(durationMillis = if (calm) 8000 else 3600),
            RepeatMode.Reverse
        ),
        label = "swell",
    )

    Canvas(modifier) {
        drawRect(
            Brush.verticalGradient(
                colors = listOf(base, accent.copy(alpha = 0.06f), base),
                startY = 0f,
                endY = size.height
            )
        )

        val layers = 5
        for (layer in 0 until layers) {
            val t = layer / (layers - 1).toFloat().coerceAtLeast(1f)
            val baseline = size.height * (0.28f + t * 0.18f)
            val amplitude = size.height * 0.055f * swell * (1.1f - t * 0.25f)
            val length = size.width * (1.1f + t * 0.4f)
            val path = Path().apply {
                moveTo(0f, size.height)
                lineTo(0f, baseline)
                var x = 0f
                val step = size.width / 64f
                while (x <= size.width + step) {
                    val wave = sin(
                        (x / length) * 2f * PI.toFloat() +
                            phase * (1f + t * 0.45f) +
                            layer * 0.8f
                    )
                    val y = baseline + amplitude * wave
                    lineTo(x, y)
                    x += step
                }
                lineTo(size.width, size.height)
                close()
            }
            drawPath(
                path = path,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.22f - t * 0.04f),
                        accent.copy(alpha = 0.06f),
                        base.copy(alpha = 0f)
                    ),
                    startY = baseline - amplitude,
                    endY = size.height * 0.85f
                )
            )
        }

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.14f), Color.Transparent),
                center = Offset(size.width * 0.72f, size.height * 0.22f),
                radius = size.width * 0.55f * swell
            ),
            radius = size.width * 0.55f * swell,
            center = Offset(size.width * 0.72f, size.height * 0.22f)
        )
    }
}

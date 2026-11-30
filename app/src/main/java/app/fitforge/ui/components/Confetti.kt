package app.fitforge.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private class Particle(
    val x0: Float,
    val vx: Float,
    val vy: Float,
    val spin: Float,
    val color: Color,
    val w: Float,
    val h: Float,
    val delay: Float,
    val wobble: Float,
)

@Composable
fun Confetti(
    colors: List<Color>,
    modifier: Modifier = Modifier,
    count: Int = 140,
    durationSec: Float = 4.5f,
    key: Any = Unit,
) {
    val particles = remember(key) {
        List(count) {
            Particle(
                x0 = Random.nextFloat(),
                vx = (Random.nextFloat() - 0.5f) * 0.35f,
                vy = -(0.55f + Random.nextFloat() * 0.65f),
                spin = (Random.nextFloat() - 0.5f) * 720f,
                color = colors[it % colors.size],
                w = 8f + Random.nextFloat() * 8f,
                h = 5f + Random.nextFloat() * 6f,
                delay = Random.nextFloat() * 0.5f,
                wobble = Random.nextFloat() * 6f,
            )
        }
    }
    var t by remember(key) { mutableFloatStateOf(0f) }
    LaunchedEffect(key) {
        val start = withFrameNanos { it }
        while (t < durationSec) {
            withFrameNanos { now -> t = (now - start) / 1_000_000_000f }
        }
    }
    if (t >= durationSec) return
    Canvas(modifier) {
        val g = 1.1f
        particles.forEach { p ->
            val tt = (t - p.delay).coerceAtLeast(0f)
            if (tt <= 0f) return@forEach
            val x = (p.x0 + p.vx * tt + sin(tt * p.wobble) * 0.02f) * size.width
            val y = size.height * (1.02f + p.vy * tt + 0.5f * g * tt * tt)
            if (y > size.height * 1.1f && tt > 1f) return@forEach
            val alpha = (1f - (t / durationSec)).coerceIn(0f, 1f)
            rotate(p.spin * tt, Offset(x, y)) {
                drawRect(
                    color = p.color.copy(alpha = alpha),
                    topLeft = Offset(x - p.w / 2, y - p.h / 2),
                    size = Size(p.w, p.h * (0.4f + 0.6f * kotlin.math.abs(cos(tt * 6f)))),
                )
            }
        }
    }
}

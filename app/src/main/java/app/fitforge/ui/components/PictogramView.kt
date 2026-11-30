package app.fitforge.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.StartOffset
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import app.fitforge.domain.model.Pictogram
import kotlin.math.min

private val BONES = listOf(
    Triple(1, 5, true), Triple(5, 6, true), Triple(2, 9, true), Triple(9, 10, true),
    Triple(1, 2, false), Triple(2, 7, false), Triple(7, 8, false), Triple(1, 3, false), Triple(3, 4, false),
)

@Composable
fun PictogramView(
    pictogram: Pictogram,
    color: Color,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    durationMs: Int = 1100,
) {
    val t = if (animate && pictogram.frames.size > 1) {
        val transition = rememberInfiniteTransition(label = "picto")
        val v by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMs, delayMillis = 350, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(0),
            ),
            label = "t",
        )
        v
    } else 0f
    val floor = MaterialTheme.colorScheme.outline
    val prop = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
    val far = color.copy(alpha = 0.45f)
    Canvas(modifier) {
        val k = min(size.width, size.height) / 100f
        val ox = (size.width - 100f * k) / 2f
        val oy = (size.height - 100f * k) / 2f
        fun p(x: Float, y: Float) = Offset(ox + x * k, oy + y * k)
        val a = pictogram.frames[0]
        val b = pictogram.frames.getOrElse(1) { a }
        val pts = a.indices.map { i -> p(lerp(a[i][0], b[i][0], t), lerp(a[i][1], b[i][1], t)) }
        val stroke = maxOf(6.5f * k * pictogram.scale.coerceIn(0.6f, 1f), 2.6.dp.toPx())
        val headR = maxOf(6.5f * k * pictogram.scale.coerceIn(0.6f, 1f), 3.2.dp.toPx())

        drawLine(floor, p(6f, 90f), p(94f, 90f), strokeWidth = 2f * k, cap = StrokeCap.Round)
        pictogram.props.forEach { pr ->
            drawLine(prop, p(pr[0], pr[1]), p(pr[2], pr[3]), strokeWidth = 3f * k, cap = StrokeCap.Round)
        }
        BONES.forEach { (i, j, isFar) -> bone(pts[i], pts[j], if (isFar) far else color, stroke) }
        drawCircle(color, radius = headR, center = pts[0])
    }
}

private fun DrawScope.bone(a: Offset, b: Offset, c: Color, w: Float) =
    drawLine(c, a, b, strokeWidth = w, cap = StrokeCap.Round)

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

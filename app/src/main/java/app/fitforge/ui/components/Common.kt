package app.fitforge.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Locale

fun formatClock(totalSec: Long): String {
    val s = totalSec.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

fun formatKg(kg: Double?): String {
    if (kg == null) return "—"
    return if (kg % 1.0 == 0.0) kg.toInt().toString() else String.format(Locale.forLanguageTag("pt-BR"), "%.1f", kg)
}

fun formatSetShort(reps: Int?, kg: Double?, sec: Int?): String = buildString {
    when {
        sec != null && reps == null -> append(formatClock(sec.toLong()))
        reps != null -> append("$reps")
        else -> append("—")
    }
    if (kg != null && kg > 0) append(" × ${formatKg(kg)} kg")
    else if (reps != null && sec == null) append(" reps")
}

fun formatMinutes(min: Int): String = if (min >= 60) "${min / 60}h${(min % 60).toString().padStart(2, '0')}" else "$min min"

@Composable
fun Stepper(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
    onEdit: ((String) -> Unit)? = null,
    big: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Number,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(vertical = if (big) 10.dp else 6.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.Rounded.Remove, "Menos", onMinus, size = if (big) 44.dp else 36.dp)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                val style = (if (big) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge)
                    .copy(textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface)
                if (onEdit != null) {
                    EditableNumber(value, onEdit, style, keyboardType)
                } else {
                    AnimatedContent(
                        targetState = value,
                        transitionSpec = {
                            (slideInVertically { -it / 2 } + fadeIn(tween(150))) togetherWith (slideOutVertically { it / 2 } + fadeOut(tween(150)))
                        },
                        label = "v",
                    ) { Text(it, style = style) }
                }
            }
            RoundButton(Icons.Rounded.Add, "Mais", onPlus, size = if (big) 44.dp else 36.dp)
        }
    }
}

@Composable
private fun EditableNumber(value: String, onEdit: (String) -> Unit, style: TextStyle, keyboardType: KeyboardType) {
    var focused by remember { mutableStateOf(false) }
    var text by remember(value, focused) { mutableStateOf(if (value == "—") "" else value) }
    BasicTextField(
        value = text,
        onValueChange = { v ->
            val clean = v.replace(',', '.').filter { it.isDigit() || it == '.' }.take(6)
            text = clean
            onEdit(clean)
        },
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.Center) {
                if (text.isEmpty()) Text("—", style = style.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                inner()
            }
        },
    )
}

@Composable
fun RoundButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    size: Dp = 40.dp,
    container: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(container)
            .bounceClick(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = tint, modifier = Modifier.size(size * 0.5f)) }
}

@Composable
fun ProgressRing(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    track: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    stroke: Dp = 14.dp,
) {
    Canvas(modifier) {
        val w = stroke.toPx()
        val d = size.minDimension - w
        val tl = Offset((size.width - d) / 2, (size.height - d) / 2)
        drawArc(track, 0f, 360f, false, tl, Size(d, d), style = Stroke(w))
        drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), false, tl, Size(d, d), style = Stroke(w, cap = StrokeCap.Round))
    }
}

@Composable
fun StatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

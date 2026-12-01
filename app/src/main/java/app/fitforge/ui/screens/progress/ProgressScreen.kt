package app.fitforge.ui.screens.progress

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.fitforge.data.db.SessionEntity
import app.fitforge.domain.stats.DayStatus
import app.fitforge.domain.stats.Stats
import app.fitforge.ui.components.ColumnChart
import app.fitforge.ui.components.EmptyState
import app.fitforge.ui.components.LineChart
import app.fitforge.ui.components.WeightChart
import app.fitforge.ui.components.ProgressRing
import app.fitforge.ui.components.RoundButton
import app.fitforge.ui.components.SelectChip
import app.fitforge.ui.components.bounceClick
import app.fitforge.ui.components.enterAnimation
import app.fitforge.ui.components.formatClock
import app.fitforge.ui.components.formatKg
import app.fitforge.ui.theme.Ember
import app.fitforge.ui.theme.NumberStyle
import app.fitforge.ui.theme.Sky
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private val ptBR = Locale.forLanguageTag("pt-BR")
private val Amber = Color(0xFFFFB020)

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ProgressScreen(onOpenSession: (Long) -> Unit, vm: ProgressViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val month by vm.month.collectAsStateWithLifecycle()
    var daySheet by remember { mutableStateOf<List<SessionEntity>?>(null) }
    var bodyDialog by rememberSaveable { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            Column(Modifier.statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
                Text("Progresso", style = MaterialTheme.typography.headlineLarge)
            }
        }
        item { Box(Modifier.enterAnimation(0)) { StreakCard(s.streak, onGoal = vm::changeGoal) } }
        item {
            Box(Modifier.enterAnimation(1)) {
            CalendarCard(
                month = month,
                status = s.dayStatus,
                onMonth = { vm.month.value = it },
                onDay = { d ->
                    val list = s.sessionsByDay[d].orEmpty()
                    when (list.size) {
                        0 -> Unit
                        1 -> onOpenSession(list.first().id)
                        else -> daySheet = list
                    }
                },
            )
            }
        }
        if (s.loaded && s.totalSessions == 0) {
            item {
                EmptyState(
                    icon = Icons.Rounded.Insights,
                    title = "Os gráficos aparecem aqui",
                    message = "Conclua o primeiro treino para começar a ver sua evolução.",
                )
            }
        } else {
            item { Box(Modifier.enterAnimation(2)) { WeeklyCard(s) } }
            if (s.exercises.isNotEmpty()) {
                item { ExerciseProgressCard(s, vm::select) }
                item { RecordsCard(s.exercises) }
            }
        }
        item { BodyCard(s.body, onAdd = { bodyDialog = true }) }
        if (s.history.isNotEmpty()) {
            item {
                Text(
                    "Histórico",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 6.dp),
                )
            }
        }
        var lastDay: String? = null
        s.history.forEach { row ->
            val day = dayLabel(row.session.startedAt)
            if (day != lastDay) {
                lastDay = day
                item(key = "d$day${row.session.id}") {
                    Text(
                        day,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp),
                    )
                }
            }
            item(key = row.session.id) { HistoryItem(row) { onOpenSession(row.session.id) } }
        }
    }

    daySheet?.let { list ->
        ModalBottomSheet(onDismissRequest = { daySheet = null }) {
            Column(Modifier.padding(bottom = 24.dp)) {
                Text(
                    dayLabel(list.first().startedAt),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                list.forEach { se ->
                    HistoryItem(HistoryRow(se, 0, 0.0)) {
                        daySheet = null
                        onOpenSession(se.id)
                    }
                }
            }
        }
    }
    if (bodyDialog) {
        BodyDialog(existing = s.body.lastOrNull { it.epochDay == LocalDate.now().toEpochDay() }, last = s.body.lastOrNull(), onDismiss = { bodyDialog = false }) {
            vm.saveBody(it)
            bodyDialog = false
        }
    }
}

@Composable
fun ProgressCardBox(title: String, subtitle: String? = null, trailing: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    Column(
        Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            trailing?.invoke()
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun StreakCard(st: Stats.Streak, onGoal: (Int) -> Unit) {
    val progress by animateFloatAsState((st.thisWeek / st.goal.toFloat()).coerceAtMost(1f), tween(700), label = "w")
    Row(
        Modifier
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    if (st.weeks > 0) listOf(Color(0xFF3A1607), Color(0xFF1B1210)) else listOf(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.surfaceContainer),
                ),
            )
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Flame(active = st.weeks > 0, modifier = Modifier.size(74.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                AnimatedContent(st.weeks, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "wk") {
                    Text("$it", style = NumberStyle.copy(fontSize = 44.sp), color = if (st.weeks > 0) Ember else MaterialTheme.colorScheme.onSurface)
                }
                Text(
                    if (st.weeks == 1) " semana" else " semanas",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            Text(
                when {
                    st.weeks == 0 && st.thisWeek == 0 -> "Bata a meta desta semana para acender a chama."
                    st.thisWeek >= st.goal -> "Meta da semana batida! Recorde: ${st.best}."
                    else -> "Faltam ${st.goal - st.thisWeek} para manter a sequência. Recorde: ${st.best}."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(70.dp), contentAlignment = Alignment.Center) {
                ProgressRing(progress, MaterialTheme.colorScheme.secondary, Modifier.fillMaxSize(), stroke = 7.dp)
                Text("${st.thisWeek}/${st.goal}", style = MaterialTheme.typography.titleMedium)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                RoundButton(Icons.Rounded.Remove, "Diminuir meta", { onGoal(-1) }, size = 26.dp)
                Text("meta", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 4.dp))
                RoundButton(Icons.Rounded.Add, "Aumentar meta", { onGoal(1) }, size = 26.dp)
            }
        }
    }
}

@Composable
fun Flame(active: Boolean, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "flame")
    val flicker by t.animateFloat(0.94f, 1.06f, infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "f")
    val sway by t.animateFloat(-1f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "s")
    val off = MaterialTheme.colorScheme.outline
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        fun flame(scaleX: Float, scaleY: Float, swayPx: Float): Path = Path().apply {
            val cx = w / 2
            val bottom = h * 0.95f
            val top = h * (1f - 0.9f * scaleY)
            val half = w * 0.36f * scaleX
            moveTo(cx, bottom)
            cubicTo(cx - half * 1.3f, bottom, cx - half * 1.1f, h * 0.55f, cx - half * 0.2f + swayPx, h * 0.42f)
            cubicTo(cx - half * 0.1f + swayPx, h * 0.55f, cx + half * 0.1f + swayPx, top + h * 0.12f, cx + swayPx * 1.6f, top)
            cubicTo(cx + half * 0.9f + swayPx, h * 0.3f, cx + half * 1.4f, h * 0.6f, cx + half * 1.1f, h * 0.78f)
            cubicTo(cx + half * 0.9f, bottom, cx + half * 0.4f, bottom, cx, bottom)
            close()
        }
        val s = if (active) flicker else 1f
        scale(1f, s, pivot = Offset(w / 2, h * 0.95f)) {
            if (active) {
                drawPath(flame(1f, 1f, sway * w * 0.03f), Brush.verticalGradient(listOf(Color(0xFFFFD166), Ember, Color(0xFFE8341A))))
                drawPath(flame(0.55f, 0.62f, -sway * w * 0.02f), Brush.verticalGradient(listOf(Color(0xFFFFF3C4), Color(0xFFFFC14D))))
            } else {
                drawPath(flame(1f, 1f, 0f), off)
            }
        }
    }
}

@Composable
private fun CalendarCard(
    month: YearMonth,
    status: Map<LocalDate, DayStatus>,
    onMonth: (YearMonth) -> Unit,
    onDay: (LocalDate) -> Unit,
) {
    val title = month.month.getDisplayName(TextStyle.FULL, ptBR).replaceFirstChar { it.uppercase() } + " ${month.year}"
    val trained = status.count { (d, st) -> YearMonth.from(d) == month && st != DayStatus.PULADO }
    ProgressCardBox(
        title = title,
        subtitle = "$trained ${if (trained == 1) "dia treinado" else "dias treinados"}",
        trailing = {
            Row {
                IconButton(onClick = { onMonth(month.minusMonths(1)) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Mês anterior") }
                IconButton(onClick = { onMonth(month.plusMonths(1)) }, enabled = month < YearMonth.now()) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Próximo mês")
                }
            }
        },
    ) {
        Row(Modifier.fillMaxWidth()) {
            listOf("S", "T", "Q", "Q", "S", "S", "D").forEach {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        val first = month.atDay(1)
        val offset = first.dayOfWeek.value - DayOfWeek.MONDAY.value
        val days = month.lengthOfMonth()
        val cells = offset + days
        val rows = (cells + 6) / 7
        val today = LocalDate.now()
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val n = r * 7 + c - offset + 1
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(3.dp), contentAlignment = Alignment.Center) {
                        if (n in 1..days) {
                            val d = month.atDay(n)
                            DayCell(n, status[d], d == today, d.isAfter(today)) { onDay(d) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Legend(MaterialTheme.colorScheme.secondary, "Feito")
            Legend(Amber, "Parcial")
            Legend(MaterialTheme.colorScheme.outline, "Pulado")
        }
    }
}

@Composable
private fun DayCell(n: Int, st: DayStatus?, today: Boolean, future: Boolean, onClick: () -> Unit) {
    val bg = when (st) {
        DayStatus.FEITO -> MaterialTheme.colorScheme.secondary
        DayStatus.PARCIAL -> Amber
        DayStatus.PULADO -> MaterialTheme.colorScheme.surfaceContainerHighest
        null -> Color.Transparent
    }
    val fg = when (st) {
        DayStatus.FEITO, DayStatus.PARCIAL -> Color(0xFF15161A)
        else -> if (future) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface
    }
    Box(
        Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .background(bg)
            .then(if (today) Modifier.border(2.dp, Ember, CircleShape) else Modifier)
            .then(if (st != null) Modifier.bounceClick(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "$n",
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            fontWeight = if (st != null || today) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(" $label", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WeeklyCard(s: ProgressState) {
    var volume by rememberSaveable { mutableStateOf(false) }
    ProgressCardBox(
        title = if (volume) "Volume semanal" else "Frequência semanal",
        subtitle = if (volume) "Soma de repetições × carga (kg), últimas 12 semanas" else "Dias treinados por semana, últimas 12 semanas",
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectChip("Frequência", !volume, { volume = false })
            SelectChip("Volume", volume, { volume = true })
        }
        Spacer(Modifier.height(12.dp))
        AnimatedContent(volume, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "chart") { v ->
            ColumnChart(
                values = if (v) s.weekVolume else s.weekFrequency,
                labels = s.weekLabels,
                color = if (v) Ember else Sky,
                modifier = Modifier.fillMaxWidth().height(190.dp),
                emptyMessage = if (v) "O volume aparece quando você registra carga" else "Sem treinos nas últimas semanas",
                integerSteps = !v,
            )
        }
    }
}

@Composable
private fun ExerciseProgressCard(s: ProgressState, onSelect: (String) -> Unit) {
    val ex = s.exercises.firstOrNull { it.id == s.selectedExercise } ?: return
    ProgressCardBox(title = "Evolução por exercício", subtitle = s.progressLabel) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(s.exercises.take(15), key = { it.id }) { e ->
                SelectChip(e.name, e.id == ex.id, { onSelect(e.id) })
            }
        }
        Spacer(Modifier.height(12.dp))
        LineChart(
            values = s.progressValues,
            labels = s.progressDates,
            color = Ember,
            modifier = Modifier.fillMaxWidth().height(190.dp),
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val r = ex.record
            r.maxWeight?.let { MiniStat("Maior carga", "${formatKg(it)} kg" + (r.maxWeightReps?.let { n -> " × $n" } ?: ""), Modifier.weight(1f)) }
            r.best1rm?.let { MiniStat("1RM estimado", "${formatKg(Math.round(it * 2) / 2.0)} kg", Modifier.weight(1f)) }
            if (r.maxWeight == null) r.maxReps?.let { MiniStat("Mais reps", "$it", Modifier.weight(1f)) }
            if (r.maxWeight == null) r.maxDuration?.let { MiniStat("Mais tempo", formatClock(it.toLong()), Modifier.weight(1f)) }
            MiniStat("Sessões", "${ex.sessions}", Modifier.weight(1f))
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(10.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun RecordsCard(exercises: List<ExerciseSummary>) {
    val list = exercises
        .filter { it.sessions >= 1 && (it.record.maxWeight != null || it.record.maxReps != null || it.record.maxDuration != null) }
        .sortedByDescending { it.lastAt }
        .take(6)
    if (list.isEmpty()) return
    ProgressCardBox(title = "Recordes pessoais", subtitle = "Seu melhor em cada exercício") {
        list.forEach { e ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(Amber.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.EmojiEvents, null, tint = Amber, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(e.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                val r = e.record
                Text(
                    when {
                        r.maxWeight != null -> "${formatKg(r.maxWeight)} kg" + (r.maxWeightReps?.let { " × $it" } ?: "")
                        r.maxReps != null -> "${r.maxReps} reps"
                        else -> formatClock((r.maxDuration ?: 0).toLong())
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun BodyCard(entries: List<app.fitforge.data.db.BodyEntryEntity>, onAdd: () -> Unit) {
    val weights = entries.filter { it.weightKg != null }
    val average = Stats.movingAverage(weights.map { LocalDate.ofEpochDay(it.epochDay) to it.weightKg!! })
    val delta = if (average.size >= 2) average.last() - average.first() else null
    ProgressCardBox(
        title = "Peso e medidas",
        subtitle = when {
            weights.isEmpty() -> "Registre o peso de vez em quando para acompanhar"
            delta == null -> "Média de 7 dias: ${formatKg(Math.round(average.last() * 10) / 10.0)} kg"
            else -> "Média de 7 dias: ${formatKg(Math.round(average.last() * 10) / 10.0)} kg · " +
                "${if (delta <= 0) "−" else "+"}${formatKg(kotlin.math.abs(Math.round(delta * 10) / 10.0))} kg desde o início"
        },
        trailing = {
            FilledTonalButton(onClick = onAdd) {
                Icon(Icons.Rounded.MonitorWeight, null, Modifier.size(18.dp))
                Text(" Registrar")
            }
        },
    ) {
        if (weights.isNotEmpty()) {
            WeightChart(
                daily = weights.map { it.weightKg!! },
                average = average,
                labels = weights.map { LocalDate.ofEpochDay(it.epochDay).let { d -> "${d.dayOfMonth}/${d.monthValue}" } },
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.fillMaxWidth().height(170.dp),
            )
            if (weights.size >= 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(top = 6.dp)) {
                    Legend(MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f), "Peso do dia")
                    Legend(MaterialTheme.colorScheme.secondary, "Média de 7 dias")
                }
            }
        }
        val lastMeasures = entries.lastOrNull { listOf(it.waistCm, it.hipCm, it.chestCm, it.armCm, it.thighCm).any { m -> m != null } }
        if (lastMeasures != null) {
            val firstMeasures = entries.firstOrNull { listOf(it.waistCm, it.hipCm, it.chestCm, it.armCm, it.thighCm).any { m -> m != null } }
            Spacer(Modifier.height(10.dp))
            Text("Medidas (cm)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = 3,
                modifier = Modifier.padding(top = 6.dp),
            ) {
                listOf(
                    "Cintura" to { e: app.fitforge.data.db.BodyEntryEntity -> e.waistCm },
                    "Quadril" to { e: app.fitforge.data.db.BodyEntryEntity -> e.hipCm },
                    "Peito" to { e: app.fitforge.data.db.BodyEntryEntity -> e.chestCm },
                    "Braço" to { e: app.fitforge.data.db.BodyEntryEntity -> e.armCm },
                    "Coxa" to { e: app.fitforge.data.db.BodyEntryEntity -> e.thighCm },
                ).forEach { (label, get) ->
                    val v = get(lastMeasures) ?: return@forEach
                    val v0 = firstMeasures?.let(get)
                    val delta = if (v0 != null && firstMeasures != lastMeasures) (v - v0).takeIf { kotlin.math.abs(it) >= 0.05 } else null
                    MiniStat(
                        label + (delta?.let { " ${if (it <= 0) "−" else "+"}${formatKg(kotlin.math.abs(Math.round(it * 10) / 10.0))}" } ?: ""),
                        formatKg(v),
                        Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            }
        }
    }
}

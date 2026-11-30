package app.fitforge.ui.screens.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Timelapse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.fitforge.data.db.SessionEntity
import app.fitforge.data.db.SetLogEntity
import app.fitforge.data.repo.SessionRepository
import app.fitforge.data.repo.SessionStatus
import app.fitforge.ui.components.EmptyState
import app.fitforge.ui.components.StatPill
import app.fitforge.ui.components.Tag
import app.fitforge.ui.components.bounceClick
import app.fitforge.ui.components.formatClock
import app.fitforge.ui.components.formatKg
import app.fitforge.ui.components.formatSetShort
import app.fitforge.ui.navigation.SessionDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import javax.inject.Inject

private val ptBR: Locale = Locale.forLanguageTag("pt-BR")
private val dayFmt = DateTimeFormatter.ofPattern("EEE, d 'de' MMM", ptBR)
private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", ptBR)

fun dayLabel(millis: Long): String {
    val d = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    val today = LocalDate.now()
    return when (d) {
        today -> "Hoje"
        today.minusDays(1) -> "Ontem"
        else -> d.format(dayFmt).replaceFirstChar { it.uppercase() }
    }
}

fun timeLabel(millis: Long): String = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(timeFmt)

data class HistoryRow(val session: SessionEntity, val sets: Int, val volume: Double)

data class HistoryState(val rows: List<HistoryRow> = emptyList(), val weekCount: Int = 0, val loaded: Boolean = false)

@HiltViewModel
class ProgressViewModel @Inject constructor(repo: SessionRepository) : ViewModel() {
    val state: StateFlow<HistoryState> = combine(repo.history, repo.allSets) { sessions, sets ->
        val bySession = sets.groupBy { it.sessionId }
        val weekStart = LocalDate.now().with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
            .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        HistoryState(
            rows = sessions.map { s ->
                val list = bySession[s.id].orEmpty()
                HistoryRow(s, list.size, list.sumOf { (it.reps ?: 0) * (it.weightKg ?: 0.0) })
            },
            weekCount = sessions.count { it.startedAt >= weekStart && it.status != SessionStatus.PULADO },
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryState())
}

@Composable
fun ProgressScreen(onOpenSession: (Long) -> Unit, vm: ProgressViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            Column(Modifier.statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
                Text("Progresso", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "Gráficos, calendário e recordes chegam na próxima versão.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatPill("Treinos nesta semana", "${s.weekCount}", Modifier.weight(1f))
                    StatPill("Sessões no total", "${s.rows.count { it.session.status != SessionStatus.PULADO }}", Modifier.weight(1f))
                }
                Text("Histórico", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 22.dp, bottom = 6.dp))
            }
        }
        if (s.loaded && s.rows.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.Insights,
                    title = "Sem treinos registrados",
                    message = "Quando você concluir o primeiro treino, ele aparece aqui.",
                )
            }
        }
        var lastDay: String? = null
        s.rows.forEach { row ->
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
}

fun statusVisual(status: String): Triple<ImageVector, String, Color?> = when (status) {
    SessionStatus.FEITO -> Triple(Icons.Rounded.CheckCircle, "Feito", null)
    SessionStatus.PARCIAL -> Triple(Icons.Rounded.Timelapse, "Parcial", Color(0xFFFFB020))
    else -> Triple(Icons.Rounded.EventBusy, "Pulado", Color(0xFF8A8F9C))
}

@Composable
private fun HistoryItem(row: HistoryRow, onClick: () -> Unit) {
    val (icon, label, c) = statusVisual(row.session.status)
    val color = c ?: MaterialTheme.colorScheme.secondary
    Row(
        Modifier
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .bounceClick(pressedScale = 0.98f, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = color)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(row.session.workoutName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (row.session.status == SessionStatus.PULADO) {
                    "Pulado" + (row.session.skipReason?.let { " · $it" } ?: "")
                } else {
                    timeLabel(row.session.startedAt) + " · " + formatClock(row.session.durationSec.toLong()) + " · ${row.sets} séries" +
                        if (row.volume > 0) " · ${formatKg(row.volume)} kg" else ""
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@HiltViewModel
class SessionDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: SessionRepository,
) : ViewModel() {
    private val id = savedState.toRoute<SessionDetailRoute>().id
    val session: StateFlow<SessionEntity?> = repo.observe(id).stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val sets: StateFlow<List<SetLogEntity>> = repo.observeSets(id).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    fun delete(onDone: () -> Unit) = viewModelScope.launch { repo.delete(id); onDone() }
}

@Composable
fun SessionDetailScreen(onBack: () -> Unit, vm: SessionDetailViewModel = hiltViewModel()) {
    val s by vm.session.collectAsStateWithLifecycle()
    val sets by vm.sets.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf(false) }
    val session = s ?: return Box(Modifier.fillMaxSize())
    val (icon, label, c) = statusVisual(session.status)
    LazyColumn(Modifier.fillMaxSize().navigationBarsPadding(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            Column(Modifier.statusBarsPadding().padding(12.dp)) {
                Row {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Voltar") }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { confirm = true }) { Icon(Icons.Rounded.Delete, "Excluir") }
                }
                Column(Modifier.padding(horizontal = 8.dp)) {
                    Text(session.workoutName, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        dayLabel(session.startedAt) + " às " + timeLabel(session.startedAt),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Tag(label, icon = icon, color = c ?: MaterialTheme.colorScheme.secondary, filled = true)
                        if (session.status != SessionStatus.PULADO) Tag(formatClock(session.durationSec.toLong()))
                    }
                    session.skipReason?.let {
                        Text("Motivo: $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp))
                    }
                    session.notes?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp))
                    }
                }
            }
        }
        sets.groupBy { it.itemIndex to it.exerciseId }.forEach { (_, list) ->
            item {
                Column(
                    Modifier
                        .padding(horizontal = 16.dp, vertical = 5.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(14.dp),
                ) {
                    Text(list.first().exerciseName, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    list.sortedBy { it.setIndex }.forEachIndexed { i, st ->
                        Row(Modifier.padding(vertical = 2.dp)) {
                            Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(24.dp))
                            Text(formatSetShort(st.reps, st.weightKg, st.durationSec), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Excluir do histórico?") },
            text = { Text("As séries desta sessão também serão apagadas.") },
            confirmButton = { TextButton(onClick = { confirm = false; vm.delete(onBack) }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancelar") } },
        )
    }
}

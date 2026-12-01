package app.fitforge.ui.screens.session

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Timelapse
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import app.fitforge.ui.components.Confetti
import app.fitforge.ui.components.SelectChip
import app.fitforge.ui.components.StatPill
import app.fitforge.ui.components.formatClock
import app.fitforge.ui.components.formatKg
import app.fitforge.ui.navigation.SummaryRoute
import app.fitforge.ui.theme.Ember
import app.fitforge.ui.theme.Lime
import app.fitforge.ui.theme.Rose
import app.fitforge.ui.theme.Sky
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.width
import app.fitforge.domain.stats.NewRecord
import app.fitforge.domain.stats.Stats
import app.fitforge.session.toSetData
import javax.inject.Inject

@HiltViewModel
class SummaryViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: SessionRepository,
) : ViewModel() {
    private val id = savedState.toRoute<SummaryRoute>().sessionId
    val session: StateFlow<SessionEntity?> = repo.observe(id).stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val sets: StateFlow<List<SetLogEntity>> = repo.observeSets(id).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val records = kotlinx.coroutines.flow.MutableStateFlow<List<Pair<String, NewRecord>>>(emptyList())

    init {
        viewModelScope.launch {
            val session = repo.get(id) ?: return@launch
            val mine = repo.observeSets(id).first()
            val ids = mine.map { it.exerciseId }.distinct()
            val past = repo.setsForExercises(ids, id).filter { it.completedAt < session.startedAt }
                .map { it.toSetData() }.groupBy { it.exerciseId }
            records.value = mine.groupBy { it.exerciseId }.mapNotNull { (ex, list) ->
                val prev = past[ex].orEmpty()
                if (prev.isEmpty()) return@mapNotNull null
                var running = prev
                var best: NewRecord? = null
                list.sortedBy { it.completedAt }.forEach { st ->
                    Stats.beats(Stats.record(running), st.reps, st.weightKg, st.durationSec)?.let { best = it }
                    running = running + st.toSetData()
                }
                best?.let { list.first().exerciseName to it }
            }
        }
    }

    fun save(status: String, notes: String, onDone: () -> Unit) = viewModelScope.launch {
        session.value?.let { repo.update(it.copy(status = status, notes = notes.trim().ifBlank { null })) }
        onDone()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SummaryScreen(onDone: () -> Unit, vm: SummaryViewModel = hiltViewModel()) {
    val s by vm.session.collectAsStateWithLifecycle()
    val sets by vm.sets.collectAsStateWithLifecycle()
    val records by vm.records.collectAsStateWithLifecycle()
    val session = s ?: return Box(Modifier.fillMaxSize())
    var status by remember(session.id) { mutableStateOf(session.status) }
    var notes by remember(session.id) { mutableStateOf(session.notes.orEmpty()) }
    val haptic = LocalHapticFeedback.current
    val trophy = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        trophy.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }
    val volume = sets.sumOf { (it.reps ?: 0) * (it.weightKg ?: 0.0) }
    val reps = sets.sumOf { it.reps ?: 0 }
    val exercises = sets.map { it.exerciseId }.distinct().size

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(24.dp))
            Box(
                Modifier
                    .size(132.dp)
                    .graphicsLayer {
                        scaleX = trophy.value
                        scaleY = trophy.value
                        rotationZ = (1f - trophy.value) * -40f
                    }
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.EmojiEvents, null, Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(18.dp))
            Text(
                if (session.status == SessionStatus.FEITO) "Treino concluído!" else "Bom trabalho!",
                style = MaterialTheme.typography.headlineLarge,
                textAlign = TextAlign.Center,
            )
            Text(session.workoutName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatPill("Duração", formatClock(session.durationSec.toLong()), Modifier.weight(1f))
                StatPill("Séries", "${sets.size}", Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatPill("Exercícios", "$exercises", Modifier.weight(1f))
                if (volume > 0) StatPill("Volume", "${formatKg(volume)} kg", Modifier.weight(1f))
                else StatPill("Repetições", "$reps", Modifier.weight(1f))
            }
            if (records.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                Text("Recordes nesta sessão", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
                records.forEach { (name, r) ->
                    Row(
                        Modifier
                            .padding(top = 8.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFFFFB020).copy(alpha = 0.16f))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, null, tint = Color(0xFFFFB020))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.titleSmall)
                            Text("${r.kind.label}: ${r.value}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Text("Como foi?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SelectChip("Feito", status == SessionStatus.FEITO, { status = SessionStatus.FEITO }, icon = Icons.Rounded.CheckCircle,
                    accent = MaterialTheme.colorScheme.secondary)
                SelectChip("Parcial", status == SessionStatus.PARCIAL, { status = SessionStatus.PARCIAL }, icon = Icons.Rounded.Timelapse)
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                placeholder = { Text("Anotação (opcional): como se sentiu, ajuste de carga…") },
                minLines = 2,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = { vm.save(status, notes, onDone) },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text("Salvar", fontWeight = FontWeight.Bold) }
        }
        Confetti(
            colors = listOf(Ember, Lime, Sky, Rose, MaterialTheme.colorScheme.onBackground),
            modifier = Modifier.fillMaxSize(),
            count = if (session.status == SessionStatus.FEITO) 160 else 70,
            key = session.id,
        )
    }
}

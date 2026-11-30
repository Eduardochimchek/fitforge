package app.fitforge.ui.screens.workouts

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.fitforge.data.repo.ExerciseRepository
import app.fitforge.data.repo.SessionRepository
import app.fitforge.data.repo.TemplateRepository
import app.fitforge.data.repo.WorkoutRepository
import app.fitforge.data.repo.WorkoutTemplate
import app.fitforge.domain.model.Category
import app.fitforge.domain.model.Exercise
import app.fitforge.domain.model.PlanItem
import app.fitforge.domain.model.SessionPlan
import app.fitforge.domain.model.StepBuilder
import app.fitforge.domain.model.WorkoutMode
import app.fitforge.session.ActiveSessionManager
import app.fitforge.ui.components.ExerciseImage
import app.fitforge.ui.components.SelectChip
import app.fitforge.ui.components.Tag
import app.fitforge.ui.components.bounceClick
import app.fitforge.ui.components.formatMinutes
import app.fitforge.ui.components.formatSetShort
import app.fitforge.ui.components.rememberNotificationPermission
import app.fitforge.ui.navigation.TemplateRoute
import app.fitforge.ui.navigation.WorkoutRoute
import app.fitforge.ui.theme.Ember
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlanView(val plan: SessionPlan, val exercises: Map<String, Exercise>, val minutes: Int)

@HiltViewModel
class TemplateViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val templates: TemplateRepository,
    private val exercises: ExerciseRepository,
    private val workouts: WorkoutRepository,
    private val sessions: ActiveSessionManager,
) : ViewModel() {
    private val id = savedState.toRoute<TemplateRoute>().id
    val template = MutableStateFlow<WorkoutTemplate?>(null)
    val plans = MutableStateFlow<List<PlanView>>(emptyList())

    init {
        viewModelScope.launch {
            val t = templates.get(id) ?: return@launch
            template.value = t
            plans.value = t.treinos.indices.map { i ->
                val p = templates.planFor(t, i)
                PlanView(p, exercises.getMany(p.items.map { it.exerciseId }).associateBy { it.id }, StepBuilder.estimateMinutes(p))
            }
        }
    }

    fun start(index: Int, onStarted: () -> Unit) = viewModelScope.launch {
        val p = plans.value.getOrNull(index)?.plan ?: return@launch
        workouts.prefetchImages(p.items.map { it.exerciseId })
        sessions.start(p)
        onStarted()
    }

    fun addToMine(onAdded: (Long) -> Unit) = viewModelScope.launch {
        workouts.addFromTemplate(id).firstOrNull()?.let(onAdded)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TemplateScreen(
    onBack: () -> Unit,
    onSessionStarted: () -> Unit,
    onAdded: (Long) -> Unit,
    vm: TemplateViewModel = hiltViewModel(),
) {
    val t by vm.template.collectAsStateWithLifecycle()
    val plans by vm.plans.collectAsStateWithLifecycle()
    val askNotif = rememberNotificationPermission()
    val tpl = t ?: return Box(Modifier.fillMaxSize())
    val c = templateColor(tpl.icone)
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 110.dp),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(c.copy(alpha = 0.35f), MaterialTheme.colorScheme.background)))
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Voltar") }
                Column(Modifier.padding(horizontal = 8.dp)) {
                    Icon(templateIcon(tpl.icone), null, tint = c, modifier = Modifier.size(40.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(tpl.nome, style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(tpl.descricao, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Tag(if (tpl.local == "casa") "Em casa" else "Academia", icon = if (tpl.local == "casa") Icons.Rounded.Home else Icons.Rounded.FitnessCenter)
                        Tag(levelLabel(tpl.nivel))
                        plans.firstOrNull()?.let { Tag(it.plan.workoutMode.label, icon = Icons.Rounded.Repeat) }
                    }
                }
            }
            plans.forEachIndexed { i, pv ->
                PlanCard(pv, showTitle = plans.size > 1) {
                    askNotif()
                    vm.start(i, onSessionStarted)
                }
            }
        }
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .navigationBarsPadding()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = { vm.addToMine(onAdded) },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.weight(1f).height(56.dp),
            ) {
                Icon(Icons.Rounded.PlaylistAdd, null)
                Text(" Salvar")
            }
            if (plans.size == 1) {
                Button(
                    onClick = { askNotif(); vm.start(0, onSessionStarted) },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f).height(56.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, null)
                    Text(" Começar", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun PlanCard(pv: PlanView, showTitle: Boolean, onStart: (() -> Unit)?) {
    val p = pv.plan
    Column(
        Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (showTitle) Text(p.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    modeSummary(p) + " · ~${formatMinutes(pv.minutes)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (onStart != null && showTitle) {
                IconButton(onClick = onStart) { Icon(Icons.Rounded.PlayArrow, "Começar", tint = MaterialTheme.colorScheme.primary) }
            }
        }
        Spacer(Modifier.height(8.dp))
        p.items.forEachIndexed { i, item ->
            val ex = pv.exercises[item.exerciseId]
            val linkedPrev = item.groupKey != null && p.items.getOrNull(i - 1)?.groupKey == item.groupKey
            val linkedNext = item.groupKey != null && p.items.getOrNull(i + 1)?.groupKey == item.groupKey
            PlanItemRow(item, ex, p.workoutMode, linkedPrev || linkedNext)
        }
    }
}

fun modeSummary(p: SessionPlan): String = when (p.workoutMode) {
    WorkoutMode.NORMAL -> "Séries"
    WorkoutMode.CIRCUITO -> "Circuito · ${p.rounds} voltas"
    WorkoutMode.TABATA -> "${p.workSec}s esforço / ${p.restSec}s pausa · ${p.rounds} voltas"
    WorkoutMode.EMOM -> "EMOM · a cada ${p.workSec}s · ${p.rounds} voltas"
}

@Composable
fun PlanItemRow(item: PlanItem, ex: Exercise?, mode: WorkoutMode, linked: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(4.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(50))
                .background(if (linked) MaterialTheme.colorScheme.tertiary else Color.Transparent),
        )
        Spacer(Modifier.width(6.dp))
        ExerciseImage(
            images = ex?.images.orEmpty(),
            category = ex?.category ?: Category.MUSCULACAO,
            pictogram = ex?.pictogram,
            animate = false,
            iconSize = 20.dp,
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(ex?.name ?: item.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                itemSummary(item, mode),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (linked) Icon(Icons.Rounded.Link, "Bi-set", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
    }
}

fun itemSummary(item: PlanItem, mode: WorkoutMode): String = when (mode) {
    WorkoutMode.NORMAL -> "${item.sets} × " + formatSetShort(item.reps, item.weightKg, item.durationSec) +
        if (item.restSec > 0) " · descanso ${item.restSec}s" else ""
    WorkoutMode.CIRCUITO -> formatSetShort(item.reps, item.weightKg, item.durationSec) +
        if (item.restSec > 0) " · ${item.restSec}s de transição" else ""
    WorkoutMode.TABATA -> "No tempo de esforço"
    WorkoutMode.EMOM -> (item.reps?.let { "$it reps" } ?: "No intervalo") + " a cada intervalo"
}

@HiltViewModel
class WorkoutDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val workouts: WorkoutRepository,
    exercises: ExerciseRepository,
    private val sessions: ActiveSessionManager,
    private val history: SessionRepository,
) : ViewModel() {
    val id = savedState.toRoute<WorkoutRoute>().id

    val view: StateFlow<PlanView?> = combine(workouts.observe(id), exercises.all) { w, all ->
        if (w == null) return@combine null
        val byId = all.associateBy { it.id }
        val items = w.items.sortedBy { it.position }
        val plan = SessionPlan(
            w.workout.id, w.workout.name, w.workout.mode, w.workout.rounds, w.workout.workSec, w.workout.restSec,
            items.map { PlanItem(it.exerciseId, byId[it.exerciseId]?.name ?: it.exerciseId, it.sets, it.reps, it.durationSec, it.weightKg, it.restSec, it.groupKey) },
        )
        PlanView(plan, byId.filterKeys { k -> items.any { it.exerciseId == k } }, StepBuilder.estimateMinutes(plan))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val place = MutableStateFlow("casa")

    init {
        viewModelScope.launch { workouts.get(id)?.let { place.value = it.workout.place } }
    }

    fun start(onStarted: () -> Unit) = viewModelScope.launch {
        workouts.planFor(id)?.let { sessions.start(it); onStarted() }
    }

    fun duplicate(onDone: (Long) -> Unit) = viewModelScope.launch { workouts.duplicate(id)?.let(onDone) }
    fun delete(onDone: () -> Unit) = viewModelScope.launch { workouts.delete(id); onDone() }
    fun skip(reason: String?, onDone: () -> Unit) = viewModelScope.launch {
        history.skip(id, view.value?.plan?.name ?: "Treino", reason)
        onDone()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkoutDetailScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onOpened: (Long) -> Unit,
    onSessionStarted: () -> Unit,
    vm: WorkoutDetailViewModel = hiltViewModel(),
) {
    val v by vm.view.collectAsStateWithLifecycle()
    val place by vm.place.collectAsStateWithLifecycle()
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var skipDialog by remember { mutableStateOf(false) }
    val askNotif = rememberNotificationPermission()
    val pv = v ?: return Box(Modifier.fillMaxSize())

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 110.dp),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Ember.copy(alpha = 0.3f), MaterialTheme.colorScheme.background)))
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Voltar") }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { onEdit(vm.id) }) { Icon(Icons.Rounded.Edit, "Editar") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Mais") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Pular hoje") },
                                leadingIcon = { Icon(Icons.Rounded.EventBusy, null) },
                                onClick = { menu = false; skipDialog = true },
                            )
                            DropdownMenuItem(
                                text = { Text("Duplicar") },
                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                                onClick = { menu = false; vm.duplicate(onOpened) },
                            )
                            DropdownMenuItem(
                                text = { Text("Excluir") },
                                leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                onClick = { menu = false; confirmDelete = true },
                            )
                        }
                    }
                }
                Column(Modifier.padding(horizontal = 8.dp)) {
                    Text(pv.plan.name, style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Tag(if (place == "casa") "Em casa" else "Academia", icon = if (place == "casa") Icons.Rounded.Home else Icons.Rounded.FitnessCenter)
                        Tag("~${formatMinutes(pv.minutes)}", icon = Icons.Rounded.Timer)
                        Tag("${pv.plan.items.size} exercícios")
                    }
                }
            }
            if (pv.plan.items.isEmpty()) {
                Text(
                    "Nenhum exercício ainda. Toque em editar para montar o treino.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                PlanCard(pv, showTitle = false, onStart = null)
            }
        }
        Button(
            onClick = { askNotif(); vm.start(onSessionStarted) },
            enabled = pv.plan.items.isNotEmpty(),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(16.dp)
                .fillMaxWidth()
                .height(60.dp),
        ) {
            Icon(Icons.Rounded.PlayArrow, null)
            Text(" Começar treino", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Excluir treino?") },
            text = { Text("O histórico de sessões já feitas continua salvo.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete(onBack) }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
    if (skipDialog) SkipDialog(onDismiss = { skipDialog = false }) { reason -> skipDialog = false; vm.skip(reason, onBack) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkipDialog(onDismiss: () -> Unit, onConfirm: (String?) -> Unit) {
    val reasons = listOf("Sem tempo", "Cansado", "Dor ou lesão", "Doente", "Viagem")
    var chosen by remember { mutableStateOf<String?>(null) }
    var other by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pular o treino de hoje?") },
        text = {
            Column {
                Text("Fica registrado no histórico. Motivo (opcional):", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    reasons.forEach { r -> SelectChip(r, chosen == r, { chosen = if (chosen == r) null else r }) }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = other,
                    onValueChange = { other = it },
                    placeholder = { Text("Outro motivo") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(other.ifBlank { chosen }) }) { Text("Pular") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}


package app.fitforge.ui.screens.workouts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.fitforge.data.db.WorkoutEntity
import app.fitforge.data.db.WorkoutItemEntity
import app.fitforge.data.repo.ExerciseRepository
import app.fitforge.data.repo.WorkoutRepository
import app.fitforge.domain.model.Exercise
import app.fitforge.domain.model.PlanItem
import app.fitforge.domain.model.WorkoutMode
import app.fitforge.domain.model.fromCode
import app.fitforge.ui.components.ExerciseImage
import app.fitforge.ui.components.SelectChip
import app.fitforge.ui.components.Stepper
import app.fitforge.ui.components.formatKg
import app.fitforge.ui.navigation.EditWorkoutRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import javax.inject.Inject

data class BuilderItem(
    val key: Long,
    val exercise: Exercise,
    val sets: Int = 3,
    val reps: Int? = 12,
    val durationSec: Int? = null,
    val weightKg: Double? = null,
    val restSec: Int = 60,
    val linkNext: Boolean = false,
    val expanded: Boolean = false,
)

data class BuilderState(
    val loaded: Boolean = false,
    val id: Long = 0,
    val name: String = "",
    val place: String = "casa",
    val mode: WorkoutMode = WorkoutMode.NORMAL,
    val rounds: Int = 3,
    val workSec: Int = 40,
    val restSec: Int = 20,
    val items: List<BuilderItem> = emptyList(),
    val templateId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val sortOrder: Int = 0,
) {
    val canSave: Boolean get() = name.isNotBlank()
}

@HiltViewModel
class EditWorkoutViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val workouts: WorkoutRepository,
    private val exercises: ExerciseRepository,
) : ViewModel() {
    private val editId = savedState.toRoute<EditWorkoutRoute>().id
    private val _state = MutableStateFlow(BuilderState())
    val state: StateFlow<BuilderState> = _state
    private var nextKey = 1L

    init {
        viewModelScope.launch {
            if (editId != 0L) {
                val w = workouts.get(editId)
                if (w != null) {
                    val items = w.items.sortedBy { it.position }
                    val byId = exercises.getMany(items.map { it.exerciseId }).associateBy { it.id }
                    _state.value = BuilderState(
                        loaded = true,
                        id = w.workout.id,
                        name = w.workout.name,
                        place = w.workout.place,
                        mode = fromCode(w.workout.mode, WorkoutMode.NORMAL),
                        rounds = w.workout.rounds,
                        workSec = w.workout.workSec,
                        restSec = w.workout.restSec,
                        templateId = w.workout.templateId,
                        createdAt = w.workout.createdAt,
                        sortOrder = w.workout.sortOrder,
                        items = items.mapIndexedNotNull { i, it ->
                            val ex = byId[it.exerciseId] ?: return@mapIndexedNotNull null
                            BuilderItem(
                                key = nextKey++,
                                exercise = ex,
                                sets = it.sets,
                                reps = it.reps,
                                durationSec = it.durationSec,
                                weightKg = it.weightKg,
                                restSec = it.restSec,
                                linkNext = it.groupKey != null && items.getOrNull(i + 1)?.groupKey == it.groupKey,
                            )
                        },
                    )
                    return@launch
                }
            }
            _state.value = BuilderState(loaded = true)
        }
    }

    fun addPicked(ids: List<String>) = viewModelScope.launch { addExercises(ids) }

    private suspend fun addExercises(ids: List<String>) {
        val byId = exercises.getMany(ids).associateBy { it.id }
        val new = ids.mapNotNull { byId[it] }.map { ex ->
            BuilderItem(
                key = nextKey++,
                exercise = ex,
                sets = 3,
                reps = if (ex.timeBased) null else 12,
                durationSec = if (ex.timeBased) 30 else null,
                restSec = if (ex.category.code in setOf("hiit", "cardio", "mobilidade")) 20 else 60,
            )
        }
        _state.update { it.copy(items = it.items + new) }
        workouts.prefetchImages(ids)
    }

    fun update(block: (BuilderState) -> BuilderState) = _state.update(block)

    fun updateItem(key: Long, block: (BuilderItem) -> BuilderItem) = _state.update { s ->
        s.copy(items = s.items.map { if (it.key == key) block(it) else it })
    }

    fun remove(key: Long) = _state.update { s -> s.copy(items = s.items.filterNot { it.key == key }) }

    fun move(fromKey: Any?, toKey: Any?) = _state.update { s ->
        val from = s.items.indexOfFirst { it.key == fromKey }
        val to = s.items.indexOfFirst { it.key == toKey }
        if (from < 0 || to < 0) s else s.copy(items = s.items.toMutableList().apply { add(to, removeAt(from)) })
    }

    fun save(onSaved: (Long) -> Unit) = viewModelScope.launch {
        val s = _state.value
        if (!s.canSave) return@launch
        val n = s.items.size
        val keys = arrayOfNulls<Int>(n)
        var group = 0
        var i = 0
        while (i < n) {
            if (s.mode == WorkoutMode.NORMAL && s.items[i].linkNext && i < n - 1) {
                group++
                var j = i
                keys[j] = group
                while (j < n - 1 && s.items[j].linkNext) {
                    j++
                    keys[j] = group
                }
                i = j + 1
            } else {
                i++
            }
        }
        val entities = s.items.mapIndexed { idx, it ->
            WorkoutItemEntity(
                workoutId = s.id,
                exerciseId = it.exercise.id,
                position = idx,
                sets = it.sets,
                reps = it.reps,
                durationSec = it.durationSec,
                weightKg = it.weightKg,
                restSec = it.restSec,
                groupKey = keys[idx],
            )
        }
        val id = workouts.save(
            WorkoutEntity(
                id = s.id,
                name = s.name.trim(),
                place = s.place,
                mode = s.mode.code,
                rounds = s.rounds,
                workSec = s.workSec,
                restSec = s.restSec,
                templateId = s.templateId,
                createdAt = s.createdAt,
                sortOrder = s.sortOrder,
            ),
            entities,
        )
        onSaved(id)
    }

    companion object {
        const val PICKED_KEY = "picked_exercises"
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditWorkoutScreen(
    onBack: () -> Unit,
    onPickExercises: () -> Unit,
    onSaved: (Long) -> Unit,
    picked: List<String> = emptyList(),
    onPickedConsumed: () -> Unit = {},
    vm: EditWorkoutViewModel = hiltViewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(picked, s.loaded) {
        if (picked.isNotEmpty() && s.loaded) {
            vm.addPicked(picked)
            onPickedConsumed()
        }
    }
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        vm.move(from.key, to.key)
        haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (s.id == 0L) "Novo treino" else "Editar treino") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Voltar") } },
                actions = {
                    TextButton(onClick = { vm.save(onSaved) }, enabled = s.canSave) { Text("Salvar", fontWeight = FontWeight.Bold) }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        if (!s.loaded) return@Scaffold
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = 40.dp),
            modifier = Modifier.padding(pad).fillMaxSize().imePadding(),
        ) {
            item(key = "header") {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    OutlinedTextField(
                        value = s.name,
                        onValueChange = { v -> vm.update { it.copy(name = v) } },
                        label = { Text("Nome do treino") },
                        placeholder = { Text("Ex.: Treino A, Pernas em casa") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Label("Onde")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectChip("Em casa", s.place == "casa", { vm.update { it.copy(place = "casa") } }, icon = Icons.Rounded.Home)
                        SelectChip("Academia", s.place == "academia", { vm.update { it.copy(place = "academia") } }, icon = Icons.Rounded.FitnessCenter)
                    }
                    Label("Formato")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        WorkoutMode.entries.forEach { m ->
                            SelectChip(m.label, s.mode == m, {
                                vm.update {
                                    when (m) {
                                        WorkoutMode.TABATA -> it.copy(mode = m, workSec = 40, restSec = 20, rounds = 3)
                                        WorkoutMode.EMOM -> it.copy(mode = m, workSec = 60, restSec = 0, rounds = 4)
                                        WorkoutMode.CIRCUITO -> it.copy(mode = m, restSec = 90, rounds = 3)
                                        WorkoutMode.NORMAL -> it.copy(mode = m)
                                    }
                                }
                            })
                        }
                    }
                    Text(
                        s.mode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    ModeParams(s, vm)
                    Row(Modifier.padding(top = 22.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Exercícios (${s.items.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        if (s.items.size > 1) {
                            Text("Segure ⠿ para reordenar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            items(s.items, key = { it.key }) { item ->
                ReorderableItem(reorder, key = item.key) { dragging -> Column {
                    val elevation by animateDpAsState(if (dragging) 10.dp else 0.dp, label = "e")
                    val idx = s.items.indexOf(item)
                    val linkedPrev = s.mode == WorkoutMode.NORMAL && idx > 0 && s.items[idx - 1].linkNext
                    val linkedNext = s.mode == WorkoutMode.NORMAL && item.linkNext && idx < s.items.lastIndex
                    val bar = if (linkedPrev || linkedNext) MaterialTheme.colorScheme.tertiary else Color.Transparent
                    Row(
                        Modifier
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .shadow(elevation, RoundedCornerShape(20.dp))
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (dragging) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer)
                            .drawBehind { drawRect(bar, size = Size(5.dp.toPx(), size.height)) }
                            .animateContentSize(),
                    ) {
                        Column(Modifier.weight(1f).padding(start = 15.dp, top = 10.dp, end = 10.dp, bottom = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.DragIndicator,
                                    "Arrastar",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.draggableHandle(
                                        onDragStarted = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                                    ).padding(end = 6.dp),
                                )
                                ExerciseImage(
                                    images = item.exercise.images,
                                    category = item.exercise.category,
                                    pictogram = item.exercise.pictogram,
                                    animate = false,
                                    iconSize = 18.dp,
                                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.exercise.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        itemSummary(
                                            PlanItem(item.exercise.id, "", item.sets, item.reps, item.durationSec, item.weightKg, item.restSec),
                                            s.mode,
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { vm.updateItem(item.key) { it.copy(expanded = !it.expanded) } }) {
                                    Icon(if (item.expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, "Editar")
                                }
                            }
                            AnimatedVisibility(item.expanded) {
                                ItemEditor(item, s.mode, isLast = idx == s.items.lastIndex, vm)
                            }
                        }
                    }
                    if (linkedNext) {
                        Row(Modifier.padding(start = 34.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Link, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.tertiary)
                            Text(" bi-set", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                        }
                    }
                } }
            }
            item(key = "add") {
                OutlinedButton(
                    onClick = onPickExercises,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.padding(16.dp).fillMaxWidth().height(54.dp),
                ) {
                    Icon(Icons.Rounded.Add, null)
                    Text(" Adicionar exercícios")
                }
            }
            item(key = "save") {
                Button(
                    onClick = { vm.save(onSaved) },
                    enabled = s.canSave,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(56.dp),
                ) { Text("Salvar treino", fontWeight = FontWeight.Bold) }
                if (!s.canSave) {
                    Text(
                        "Dê um nome ao treino para salvar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 18.dp, bottom = 8.dp),
    )
}

@Composable
private fun ModeParams(s: BuilderState, vm: EditWorkoutViewModel) {
    when (s.mode) {
        WorkoutMode.NORMAL -> Unit
        WorkoutMode.CIRCUITO -> Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stepper("Voltas", "${s.rounds}", { vm.update { it.copy(rounds = (it.rounds - 1).coerceAtLeast(1)) } }, { vm.update { it.copy(rounds = it.rounds + 1) } }, Modifier.weight(1f))
            Stepper("Pausa entre voltas", "${s.restSec}s", { vm.update { it.copy(restSec = (it.restSec - 15).coerceAtLeast(0)) } }, { vm.update { it.copy(restSec = it.restSec + 15) } }, Modifier.weight(1f))
        }
        WorkoutMode.TABATA -> Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stepper("Esforço", "${s.workSec}s", { vm.update { it.copy(workSec = (it.workSec - 5).coerceAtLeast(5)) } }, { vm.update { it.copy(workSec = it.workSec + 5) } }, Modifier.weight(1f))
                Stepper("Pausa", "${s.restSec}s", { vm.update { it.copy(restSec = (it.restSec - 5).coerceAtLeast(0)) } }, { vm.update { it.copy(restSec = it.restSec + 5) } }, Modifier.weight(1f))
            }
            Stepper("Voltas", "${s.rounds}", { vm.update { it.copy(rounds = (it.rounds - 1).coerceAtLeast(1)) } }, { vm.update { it.copy(rounds = it.rounds + 1) } }, Modifier.fillMaxWidth())
        }
        WorkoutMode.EMOM -> Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stepper("A cada", "${s.workSec}s", { vm.update { it.copy(workSec = (it.workSec - 15).coerceAtLeast(15)) } }, { vm.update { it.copy(workSec = it.workSec + 15) } }, Modifier.weight(1f))
            Stepper("Voltas", "${s.rounds}", { vm.update { it.copy(rounds = (it.rounds - 1).coerceAtLeast(1)) } }, { vm.update { it.copy(rounds = it.rounds + 1) } }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ItemEditor(item: BuilderItem, mode: WorkoutMode, isLast: Boolean, vm: EditWorkoutViewModel) {
    val k = item.key
    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (mode != WorkoutMode.TABATA) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectChip("Repetições", item.durationSec == null, { vm.updateItem(k) { it.copy(durationSec = null, reps = it.reps ?: 12) } })
                if (mode != WorkoutMode.EMOM) {
                    SelectChip("Tempo", item.durationSec != null, { vm.updateItem(k) { it.copy(durationSec = it.durationSec ?: 30, reps = null) } })
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (mode == WorkoutMode.NORMAL) {
                Stepper("Séries", "${item.sets}", { vm.updateItem(k) { it.copy(sets = (it.sets - 1).coerceAtLeast(1)) } }, { vm.updateItem(k) { it.copy(sets = it.sets + 1) } }, Modifier.weight(1f))
            }
            if (mode != WorkoutMode.TABATA) {
                if (item.durationSec != null) {
                    Stepper("Tempo", "${item.durationSec}s", { vm.updateItem(k) { it.copy(durationSec = (it.durationSec!! - 5).coerceAtLeast(5)) } }, { vm.updateItem(k) { it.copy(durationSec = it.durationSec!! + 5) } }, Modifier.weight(1f))
                } else {
                    Stepper("Reps", "${item.reps ?: 0}", { vm.updateItem(k) { it.copy(reps = ((it.reps ?: 0) - 1).coerceAtLeast(1)) } }, { vm.updateItem(k) { it.copy(reps = (it.reps ?: 0) + 1) } }, Modifier.weight(1f))
                }
            }
        }
        if (mode == WorkoutMode.NORMAL || mode == WorkoutMode.CIRCUITO) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stepper(
                    "Carga (kg)", formatKg(item.weightKg),
                    { vm.updateItem(k) { it.copy(weightKg = ((it.weightKg ?: 0.0) - 2.5).takeIf { w -> w > 0 }) } },
                    { vm.updateItem(k) { it.copy(weightKg = (it.weightKg ?: 0.0) + 2.5) } },
                    Modifier.weight(1f),
                )
                Stepper(
                    if (mode == WorkoutMode.CIRCUITO) "Transição" else "Descanso", "${item.restSec}s",
                    { vm.updateItem(k) { it.copy(restSec = (it.restSec - 15).coerceAtLeast(0)) } },
                    { vm.updateItem(k) { it.copy(restSec = it.restSec + 15) } },
                    Modifier.weight(1f),
                )
            }
        }
        if (mode == WorkoutMode.NORMAL && !isLast) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Link, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text("Bi-set com o próximo", style = MaterialTheme.typography.bodyMedium)
                    Text("Faz os dois em sequência e só descansa depois do segundo", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = item.linkNext, onCheckedChange = { v -> vm.updateItem(k) { it.copy(linkNext = v) } })
            }
        }
        TextButton(onClick = { vm.remove(k) }) {
            Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            Text(" Remover do treino", color = MaterialTheme.colorScheme.error)
        }
    }
}

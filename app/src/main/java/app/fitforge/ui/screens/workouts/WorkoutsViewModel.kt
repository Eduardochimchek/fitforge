package app.fitforge.ui.screens.workouts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.fitforge.data.repo.ExerciseRepository
import app.fitforge.data.repo.TemplateRepository
import app.fitforge.data.repo.WorkoutRepository
import app.fitforge.data.repo.WorkoutTemplate
import app.fitforge.domain.model.Exercise
import app.fitforge.domain.model.PlanItem
import app.fitforge.domain.model.SessionPlan
import app.fitforge.domain.model.StepBuilder
import app.fitforge.domain.model.WorkoutMode
import app.fitforge.domain.model.fromCode
import app.fitforge.session.ActiveSessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WorkoutCard(
    val id: Long,
    val name: String,
    val place: String,
    val mode: WorkoutMode,
    val exerciseCount: Int,
    val minutes: Int,
    val preview: List<Exercise>,
)

data class TemplateCard(val template: WorkoutTemplate, val minutes: Int, val preview: List<Exercise>)

@HiltViewModel
class WorkoutsViewModel @Inject constructor(
    private val workouts: WorkoutRepository,
    private val templates: TemplateRepository,
    private val exercises: ExerciseRepository,
    private val sessions: ActiveSessionManager,
) : ViewModel() {
    private val _templates = MutableStateFlow<List<TemplateCard>>(emptyList())
    val templateCards: StateFlow<List<TemplateCard>> = _templates

    val activeSessionName = MutableStateFlow<String?>(null)

    val myWorkouts: StateFlow<List<WorkoutCard>?> = combine(workouts.all, exercises.all) { list, all ->
        val byId = all.associateBy { it.id }
        list.map { w ->
            val items = w.items.sortedBy { it.position }
            val plan = SessionPlan(
                w.workout.id, w.workout.name, w.workout.mode, w.workout.rounds, w.workout.workSec, w.workout.restSec,
                items.map { PlanItem(it.exerciseId, "", it.sets, it.reps, it.durationSec, it.weightKg, it.restSec, it.groupKey) },
            )
            WorkoutCard(
                id = w.workout.id,
                name = w.workout.name,
                place = w.workout.place,
                mode = fromCode(w.workout.mode, WorkoutMode.NORMAL),
                exerciseCount = items.size,
                minutes = StepBuilder.estimateMinutes(plan),
                preview = items.mapNotNull { byId[it.exerciseId] }.take(4),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            val all = templates.all()
            _templates.value = all.map { t ->
                val plan = templates.planFor(t, 0)
                TemplateCard(t, StepBuilder.estimateMinutes(plan), exercises.getMany(t.treinos[0].exercicios.map { it.id }.take(4)))
            }
        }
        viewModelScope.launch { sessions.state.collect { activeSessionName.value = it?.plan?.name } }
    }

    fun startWorkout(id: Long, onStarted: () -> Unit) = viewModelScope.launch {
        workouts.planFor(id)?.let { sessions.start(it); onStarted() }
    }

    fun startTemplate(id: String, index: Int, onStarted: () -> Unit) = viewModelScope.launch {
        val t = templates.get(id) ?: return@launch
        val plan = templates.planFor(t, index)
        workouts.prefetchImages(plan.items.map { it.exerciseId })
        sessions.start(plan)
        onStarted()
    }

    fun startFreeTimer(mode: WorkoutMode, work: Int, rest: Int, rounds: Int, onStarted: () -> Unit) = viewModelScope.launch {
        sessions.start(
            SessionPlan(
                workoutId = null,
                name = if (mode == WorkoutMode.EMOM) "EMOM livre" else "Timer intervalado",
                mode = mode.code,
                rounds = rounds,
                workSec = work,
                restSec = rest,
                items = listOf(PlanItem("livre", "Esforço", rounds, null, work, null, rest)),
            ),
        )
        onStarted()
    }
}

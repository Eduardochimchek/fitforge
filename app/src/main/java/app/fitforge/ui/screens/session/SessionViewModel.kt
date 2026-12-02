package app.fitforge.ui.screens.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.fitforge.data.prefs.AppSettings
import app.fitforge.data.prefs.UserPrefsRepository
import app.fitforge.session.ActiveSession
import app.fitforge.session.ActiveSessionManager
import app.fitforge.session.SetResult
import app.fitforge.domain.model.Step
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SessionViewModel @Inject constructor(
    private val manager: ActiveSessionManager,
    private val prefs: UserPrefsRepository,
    exercises: app.fitforge.data.repo.ExerciseRepository,
) : ViewModel() {
    val allExercises: StateFlow<List<app.fitforge.domain.model.Exercise>> =
        exercises.all.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    fun clearMessage() {
        _message.value = null
    }

    fun alternatives(s: ActiveSession, itemIndex: Int): List<app.fitforge.domain.model.Exercise> {
        val ex = s.exercises[s.plan.items[itemIndex].exerciseId] ?: return emptyList()
        return app.fitforge.domain.plan.Alternatives.forExercise(ex, allExercises.value)
    }

    private fun pendingItems(s: ActiveSession): Set<Int> =
        s.steps.filter { it.index !in s.done }.map { it.itemIndex }.toSet()

    fun hasEquipmentPending(s: ActiveSession): Boolean = pendingItems(s).any { i ->
        s.exercises[s.plan.items[i].exerciseId]?.let { app.fitforge.domain.plan.Alternatives.needsEquipment(it) } == true
    }

    fun swap(s: ActiveSession, itemIndex: Int, exerciseId: String) {
        val stepIdx = s.steps.filter { it.itemIndex == itemIndex }.map { it.index }.toSet()
        _drafts.update { d -> d.filterKeys { it !in stepIdx } }
        manager.replaceExercises(mapOf(itemIndex to exerciseId))
    }

    fun noEquipment(s: ActiveSession) {
        val all = allExercises.value
        val changes = mutableMapOf<Int, String>()
        val missing = mutableListOf<String>()
        pendingItems(s).sorted().forEach { i ->
            val ex = s.exercises[s.plan.items[i].exerciseId] ?: return@forEach
            if (!app.fitforge.domain.plan.Alternatives.needsEquipment(ex)) return@forEach
            val alt = app.fitforge.domain.plan.Alternatives.withoutEquipment(ex, all)
            if (alt == null || changes.containsValue(alt.id) || s.plan.items.any { it.exerciseId == alt.id }) missing += ex.name
            else changes[i] = alt.id
        }
        val stepIdx = s.steps.filter { it.itemIndex in changes.keys }.map { it.index }.toSet()
        _drafts.update { d -> d.filterKeys { it !in stepIdx } }
        manager.replaceExercises(changes)
        _message.value = buildString {
            append(if (changes.isEmpty()) "Nenhum exercício trocado." else "${changes.size} exercício${if (changes.size > 1) "s trocados" else " trocado"} por versão sem equipamento.")
            if (missing.isNotEmpty()) append(" Sem equivalente: ${missing.joinToString()}.")
        }
    }

    val session: StateFlow<ActiveSession?> = manager.state
    val events = manager.events
    val restored: StateFlow<Boolean> = manager.restored
    val settings: StateFlow<AppSettings> = prefs.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val _drafts = MutableStateFlow<Map<Int, SetResult>>(emptyMap())
    val drafts: StateFlow<Map<Int, SetResult>> = _drafts

    fun draftFor(s: ActiveSession, step: Step): SetResult = _drafts.value[step.index] ?: s.prefill(step)

    fun editDraft(s: ActiveSession, step: Step, block: (SetResult) -> SetResult) {
        _drafts.update { it + (step.index to block(draftFor(s, step))) }
    }

    fun complete(s: ActiveSession, step: Step) {
        val d = draftFor(s, step)
        manager.completeSet(d, step.index)
        _drafts.update { it - step.index }
    }

    suspend fun tick() = manager.tick()
    fun startWork() = manager.startWorkTimer()
    fun cancelWork() = manager.cancelTimer()
    fun adjust(sec: Int) = manager.adjustTimer(sec)
    fun skipTimer() = manager.skipTimer()
    fun togglePause() = manager.togglePause()
    fun goTo(i: Int) = manager.goTo(i)
    fun undo(i: Int) = manager.undoSet(i)

    fun next(s: ActiveSession) {
        val n = s.nextSetStep() ?: s.steps.firstOrNull { it.index !in s.done && it.index != s.cursor }
        n?.let { manager.goTo(it.index) }
    }

    fun previous(s: ActiveSession) {
        if (s.cursor > 0) manager.goTo(s.cursor - 1)
    }

    fun finish(onDone: (Long) -> Unit) = viewModelScope.launch { manager.finish()?.let(onDone) }
    fun discard(onDone: () -> Unit) = viewModelScope.launch { manager.discard(); onDone() }

    fun setSound(v: Boolean) = viewModelScope.launch { prefs.setSound(v) }
    fun setVibration(v: Boolean) = viewModelScope.launch { prefs.setVibration(v) }
    fun setCountdown(v: Boolean) = viewModelScope.launch { prefs.setCountdownBeeps(v) }
}

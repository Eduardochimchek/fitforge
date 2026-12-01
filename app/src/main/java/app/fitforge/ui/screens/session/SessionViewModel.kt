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
) : ViewModel() {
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

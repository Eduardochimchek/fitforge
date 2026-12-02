package app.fitforge.session

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import app.fitforge.data.db.SessionDao
import app.fitforge.data.db.SessionEntity
import app.fitforge.data.db.SetLogEntity
import app.fitforge.data.repo.ExerciseRepository
import app.fitforge.data.repo.SessionStatus
import app.fitforge.di.ApplicationScope
import app.fitforge.domain.model.Exercise
import app.fitforge.domain.model.SessionPlan
import app.fitforge.domain.model.Step
import app.fitforge.domain.model.StepBuilder
import app.fitforge.domain.model.StepKind
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import app.fitforge.domain.stats.NewRecord
import app.fitforge.domain.stats.SetData
import app.fitforge.domain.stats.Stats
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

enum class TimerKind { REST, WORK, PHASE }

@Serializable
data class TimerState(
    val kind: TimerKind,
    val endsAt: Long,
    val totalSec: Int,
    val pausedRemainingMs: Long? = null,
) {
    val paused: Boolean get() = pausedRemainingMs != null
    fun remainingMs(now: Long): Long = pausedRemainingMs ?: (endsAt - now).coerceAtLeast(0)
}

@Serializable
data class SetResult(val reps: Int? = null, val weightKg: Double? = null, val durationSec: Int? = null)

@Serializable
private data class PersistedState(
    val cursor: Int = 0,
    val done: Map<Int, SetResult> = emptyMap(),
    val timer: TimerState? = null,
    val startedAt: Long,
)

data class ActiveSession(
    val sessionId: Long,
    val plan: SessionPlan,
    val steps: List<Step>,
    val cursor: Int,
    val done: Map<Int, SetResult>,
    val timer: TimerState?,
    val startedAt: Long,
    val previous: Map<String, List<SetLogEntity>>,
    val exercises: Map<String, Exercise>,
    val history: Map<String, List<SetData>> = emptyMap(),
) {
    val current: Step? get() = steps.getOrNull(cursor)
    val allDone: Boolean get() = steps.isNotEmpty() && steps.filter { it.kind == StepKind.SET || it.kind == StepKind.WORK }.all { it.index in done }
    val timedMode: Boolean get() = steps.any { it.timed }
    val countableSteps: Int get() = steps.count { it.kind == StepKind.SET || it.kind == StepKind.WORK }

    fun exerciseOf(step: Step): Exercise? = plan.items.getOrNull(step.itemIndex)?.let { exercises[it.exerciseId] }

    fun nextSetStep(after: Int = cursor): Step? =
        steps.drop(after + 1).firstOrNull { (it.kind == StepKind.SET || it.kind == StepKind.WORK) && it.index !in done }

    fun previousFor(step: Step): SetLogEntity? {
        val item = plan.items.getOrNull(step.itemIndex) ?: return null
        val list = previous[item.exerciseId].orEmpty()
        return list.getOrNull(step.setIndex) ?: list.lastOrNull()
    }

    fun prefill(step: Step): SetResult {
        val item = plan.items[step.itemIndex]
        done[step.index]?.let { return it }
        val prev = previousFor(step)
        val sameExerciseThisSession = steps
            .filter { it.itemIndex == step.itemIndex && it.index in done }
            .maxByOrNull { it.index }
            ?.let { done[it.index] }
        return SetResult(
            reps = prev?.reps ?: sameExerciseThisSession?.reps ?: item.reps,
            weightKg = sameExerciseThisSession?.weightKg ?: prev?.weightKg ?: item.weightKg,
            durationSec = item.durationSec,
        )
    }
}

sealed interface SessionEvent {
    data object CountdownTick : SessionEvent
    data object RestEnded : SessionEvent
    data object WorkEnded : SessionEvent
    data class PhaseStarted(val kind: StepKind) : SessionEvent
    data object Finished : SessionEvent
    data class Record(val exercise: String, val record: NewRecord) : SessionEvent
}

@Singleton
class ActiveSessionManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: SessionDao,
    private val exerciseRepo: ExerciseRepository,
    private val alerts: Alerts,
    private val json: Json,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<ActiveSession?>(null)
    val state: StateFlow<ActiveSession?> = _state
    private val _restored = MutableStateFlow(false)
    val restored: StateFlow<Boolean> = _restored
    private val _events = MutableSharedFlow<SessionEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<SessionEvent> = _events
    private val mutex = Mutex()
    private var lastBeepSecond = -1L

    suspend fun restore() {
        mutex.withLock {
            if (_state.value == null) {
                val s = dao.inProgress()
                if (s?.planJson != null) {
                    runCatching {
                        val plan = json.decodeFromString<SessionPlan>(s.planJson)
                        val persisted = s.stateJson?.let { json.decodeFromString<PersistedState>(it) }
                            ?: PersistedState(startedAt = s.startedAt)
                        val now = System.currentTimeMillis()
                        val timer = persisted.timer?.let { t ->
                            when {
                                t.paused -> t
                                t.kind == TimerKind.PHASE && t.endsAt < now -> t.copy(pausedRemainingMs = t.totalSec * 1000L)
                                t.endsAt < now -> null
                                else -> t
                            }
                        }
                        _state.value = load(s.id, plan, persisted.copy(timer = timer))
                    }
                }
            }
            _restored.value = true
        }
        if (_state.value != null) startService()
    }

    suspend fun start(plan: SessionPlan): Long {
        _state.value?.let { return it.sessionId }
        val now = System.currentTimeMillis()
        val id = dao.insert(
            SessionEntity(
                workoutId = plan.workoutId,
                workoutName = plan.name,
                status = SessionStatus.EM_ANDAMENTO,
                startedAt = now,
                planJson = json.encodeToString(plan),
            ),
        )
        val steps = StepBuilder.build(plan)
        val first = steps.firstOrNull()
        val timer = if (first != null && first.timed) {
            TimerState(TimerKind.PHASE, now + first.durationSec!! * 1000L, first.durationSec)
        } else null
        val session = load(id, plan, PersistedState(cursor = 0, timer = timer, startedAt = now))
        mutex.withLock { set(session) }
        startService()
        return id
    }

    private suspend fun load(id: Long, plan: SessionPlan, p: PersistedState): ActiveSession {
        val ids = plan.items.map { it.exerciseId }.distinct()
        val exercises = exerciseRepo.getMany(ids).associateBy { it.id }
        val previous = ids.associateWith { ex ->
            dao.lastSessionWith(ex, id)?.let { dao.setsOfExercise(it, ex) }.orEmpty()
        }
        val history = dao.setsForExercises(ids, id).map { it.toSetData() }.groupBy { it.exerciseId }
        return ActiveSession(
            sessionId = id,
            plan = plan,
            steps = StepBuilder.build(plan),
            cursor = p.cursor,
            done = p.done,
            timer = p.timer,
            startedAt = p.startedAt,
            previous = previous,
            exercises = exercises,
            history = history,
        )
    }

    private suspend fun set(s: ActiveSession) {
        withContext(NonCancellable) {
            dao.updateState(
                s.sessionId,
                json.encodeToString(PersistedState(cursor = s.cursor, done = s.done, timer = s.timer, startedAt = s.startedAt)),
            )
        }
        _state.value = s
    }

    private fun launch(block: suspend (ActiveSession) -> ActiveSession?) {
        scope.launch {
            mutex.withLock {
                val s = _state.value ?: return@withLock
                block(s)?.let { set(it) }
            }
        }
    }

    fun completeSet(result: SetResult, stepIndex: Int? = null) = launch { s -> doComplete(s, stepIndex ?: s.cursor, result) }

    private suspend fun doComplete(s: ActiveSession, index: Int, result: SetResult): ActiveSession {
        val step = s.steps.getOrNull(index) ?: return s
        val item = s.plan.items[step.itemIndex]
        dao.deleteStep(s.sessionId, index)
        dao.insertSet(
            SetLogEntity(
                sessionId = s.sessionId,
                exerciseId = item.exerciseId,
                exerciseName = item.name,
                itemIndex = step.itemIndex,
                setIndex = step.setIndex,
                stepIndex = index,
                reps = result.reps,
                weightKg = result.weightKg,
                durationSec = result.durationSec,
            ),
        )
        val past = s.history[item.exerciseId].orEmpty()
        if (past.isNotEmpty() && step.kind == StepKind.SET) {
            val thisSession = s.steps
                .filter { it.index in s.done && it.index != index && s.plan.items[it.itemIndex].exerciseId == item.exerciseId }
                .mapNotNull { st -> s.done[st.index]?.let { SetData(s.sessionId, item.exerciseId, it.reps, it.weightKg, it.durationSec, 0) } }
            Stats.beats(Stats.record(past + thisSession), result.reps, result.weightKg, result.durationSec)?.let {
                alerts.record()
                _events.tryEmit(SessionEvent.Record(item.name, it))
            }
        }
        val done = s.done + (index to result)
        val after = s.copy(done = done)
        val next = after.nextSetStep(index) ?: after.steps.firstOrNull { it.kind == StepKind.SET && it.index !in done }
        val now = System.currentTimeMillis()
        val timer = if (step.kind == StepKind.SET && step.restAfterSec > 0 && next != null) {
            TimerState(TimerKind.REST, now + step.restAfterSec * 1000L, step.restAfterSec)
        } else null
        return after.copy(cursor = next?.index ?: index, timer = timer)
    }

    fun replaceExercises(changes: Map<Int, String>) = launch { s ->
        if (changes.isEmpty()) return@launch null
        val newEx = exerciseRepo.getMany(changes.values.distinct()).associateBy { it.id }
        val items = s.plan.items.mapIndexed { i, it ->
            val e = changes[i]?.let { id -> newEx[id] } ?: return@mapIndexed it
            it.copy(
                exerciseId = e.id,
                name = e.name,
                reps = if (e.timeBased) null else (it.reps ?: 12),
                durationSec = if (e.timeBased) (it.durationSec ?: 30) else null,
                weightKg = if (app.fitforge.domain.plan.Alternatives.needsEquipment(e)) it.weightKg else null,
            )
        }
        val plan = s.plan.copy(items = items)
        withContext(NonCancellable) { dao.updatePlan(s.sessionId, json.encodeToString(plan)) }
        load(s.sessionId, plan, PersistedState(cursor = s.cursor, done = s.done, timer = s.timer, startedAt = s.startedAt))
    }

    fun undoSet(index: Int) = launch { s ->
        dao.deleteStep(s.sessionId, index)
        s.copy(done = s.done - index, cursor = index, timer = null)
    }

    fun goTo(index: Int) = launch { s ->
        if (index !in s.steps.indices || s.timedMode) null else s.copy(cursor = index)
    }

    fun startWorkTimer() = launch { s ->
        val step = s.current ?: return@launch null
        val sec = s.plan.items[step.itemIndex].durationSec ?: return@launch null
        s.copy(timer = TimerState(TimerKind.WORK, System.currentTimeMillis() + sec * 1000L, sec))
    }

    fun adjustTimer(deltaSec: Int) = launch { s ->
        val t = s.timer ?: return@launch null
        val now = System.currentTimeMillis()
        val nt = if (t.paused) {
            t.copy(pausedRemainingMs = (t.pausedRemainingMs!! + deltaSec * 1000L).coerceAtLeast(1000))
        } else {
            t.copy(endsAt = (t.endsAt + deltaSec * 1000L).coerceAtLeast(now + 1000))
        }
        s.copy(timer = nt.copy(totalSec = (t.totalSec + deltaSec).coerceAtLeast(1)))
    }

    fun skipTimer() = launch { s ->
        val t = s.timer ?: return@launch null
        when (t.kind) {
            TimerKind.REST -> s.copy(timer = null)
            TimerKind.WORK -> {
                val elapsed = ((System.currentTimeMillis() - (t.endsAt - t.totalSec * 1000L)) / 1000).toInt()
                doComplete(s, s.cursor, s.prefill(s.current!!).copy(durationSec = elapsed.coerceIn(1, t.totalSec)))
            }
            TimerKind.PHASE -> advancePhase(s, System.currentTimeMillis(), logWork = true)
        }
    }

    fun cancelTimer() = launch { s -> if (s.timer?.kind == TimerKind.WORK) s.copy(timer = null) else null }

    fun togglePause() = launch { s ->
        val t = s.timer ?: return@launch null
        val now = System.currentTimeMillis()
        s.copy(
            timer = if (t.paused) t.copy(endsAt = now + t.pausedRemainingMs!!, pausedRemainingMs = null)
            else t.copy(pausedRemainingMs = (t.endsAt - now).coerceAtLeast(0)),
        )
    }

    private suspend fun advancePhase(s: ActiveSession, now: Long, logWork: Boolean): ActiveSession {
        val step = s.current ?: return s
        var cur = s
        if (step.kind == StepKind.WORK && logWork) {
            val item = s.plan.items[step.itemIndex]
            val done = (s.timer?.totalSec ?: step.durationSec ?: 0)
            cur = doComplete(s, step.index, SetResult(reps = item.reps, weightKg = item.weightKg, durationSec = done))
                .copy(cursor = step.index)
        }
        val next = cur.steps.getOrNull(step.index + 1)
        return if (next == null) {
            cur.copy(timer = null, cursor = step.index)
        } else {
            alerts.phase(next.kind)
            cur.copy(cursor = next.index, timer = TimerState(TimerKind.PHASE, now + next.durationSec!! * 1000L, next.durationSec))
        }
    }

    suspend fun tick(): List<SessionEvent> = withContext(NonCancellable) { tickLocked() }

    private suspend fun tickLocked(): List<SessionEvent> = mutex.withLock {
        val s = _state.value ?: return@withLock emptyList()
        val t = s.timer ?: return@withLock emptyList()
        if (t.paused) return@withLock emptyList()
        val now = System.currentTimeMillis()
        val remaining = t.endsAt - now
        val events = mutableListOf<SessionEvent>()
        if (remaining > 0) {
            val sec = (remaining + 999) / 1000
            if (sec in 1..3 && sec != lastBeepSecond) {
                lastBeepSecond = sec
                alerts.countdown()
                events += SessionEvent.CountdownTick
            }
            return@withLock events
        }
        lastBeepSecond = -1
        val updated = when (t.kind) {
            TimerKind.REST -> {
                alerts.restEnded()
                events += SessionEvent.RestEnded
                s.copy(timer = null)
            }
            TimerKind.WORK -> {
                alerts.restEnded()
                events += SessionEvent.WorkEnded
                doComplete(s, s.cursor, s.prefill(s.current!!).copy(durationSec = t.totalSec))
            }
            TimerKind.PHASE -> {
                val n = advancePhase(s, now, logWork = true)
                if (n.timer == null) {
                    alerts.finished()
                    events += SessionEvent.Finished
                }
                n
            }
        }
        set(updated)
        events.forEach { _events.tryEmit(it) }
        events
    }

    suspend fun finish(notes: String? = null): Long? = mutex.withLock {
        val s = _state.value ?: return@withLock null
        val e = dao.get(s.sessionId) ?: return@withLock null
        val now = System.currentTimeMillis()
        val status = if (s.allDone) SessionStatus.FEITO else SessionStatus.PARCIAL
        dao.update(
            e.copy(
                status = status,
                endedAt = now,
                durationSec = ((now - s.startedAt) / 1000).toInt(),
                notes = notes,
                stateJson = null,
            ),
        )
        _state.value = null
        stopService()
        s.sessionId
    }

    suspend fun discard() = mutex.withLock {
        val s = _state.value ?: return@withLock
        dao.delete(s.sessionId)
        _state.value = null
        stopService()
    }

    private fun startService() {
        runCatching { ContextCompat.startForegroundService(context, Intent(context, WorkoutService::class.java)) }
    }

    private fun stopService() {
        context.stopService(Intent(context, WorkoutService::class.java))
    }
}

fun SetLogEntity.toSetData() = SetData(sessionId, exerciseId, reps, weightKg, durationSec, completedAt)

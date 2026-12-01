package app.fitforge.ui.screens.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.fitforge.data.db.BodyEntryEntity
import app.fitforge.data.db.SessionDao
import app.fitforge.data.db.SessionEntity
import app.fitforge.data.prefs.UserPrefsRepository
import app.fitforge.data.repo.BodyRepository
import app.fitforge.data.repo.ExerciseRepository
import app.fitforge.data.repo.SessionRepository
import app.fitforge.data.repo.SessionStatus
import app.fitforge.domain.stats.DayStatus
import app.fitforge.domain.stats.PersonalRecord
import app.fitforge.domain.stats.SessionData
import app.fitforge.domain.stats.Stats
import app.fitforge.session.toSetData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

data class ExerciseSummary(
    val id: String,
    val name: String,
    val sessions: Int,
    val record: PersonalRecord,
    val lastAt: Long,
)

data class ProgressState(
    val loaded: Boolean = false,
    val streak: Stats.Streak = Stats.Streak(0, 0, 3, 0),
    val dayStatus: Map<LocalDate, DayStatus> = emptyMap(),
    val sessionsByDay: Map<LocalDate, List<SessionEntity>> = emptyMap(),
    val weekLabels: List<String> = emptyList(),
    val weekFrequency: List<Double> = emptyList(),
    val weekVolume: List<Double> = emptyList(),
    val exercises: List<ExerciseSummary> = emptyList(),
    val selectedExercise: String? = null,
    val progressLabel: String = "",
    val progressValues: List<Double> = emptyList(),
    val progressDates: List<String> = emptyList(),
    val body: List<BodyEntryEntity> = emptyList(),
    val history: List<HistoryRow> = emptyList(),
    val totalSessions: Int = 0,
)

private val shortDate = DateTimeFormatter.ofPattern("d/M", Locale.forLanguageTag("pt-BR"))

@HiltViewModel
class ProgressViewModel @Inject constructor(
    private val sessions: SessionRepository,
    sessionDao: SessionDao,
    exercises: ExerciseRepository,
    private val body: BodyRepository,
    private val prefs: UserPrefsRepository,
) : ViewModel() {
    private val selected = MutableStateFlow<String?>(null)
    val month = MutableStateFlow(YearMonth.now())

    val state: StateFlow<ProgressState> = combine(
        sessions.history,
        sessionDao.observeValidSets(),
        exercises.all,
        body.all,
        combine(prefs.settings, selected, prefs.goalHistory) { s, sel, gh -> Triple(s.weeklyGoal, sel, gh) },
    ) { history, validSets, allEx, bodyEntries, (goal, sel, goalHistory) ->
        val names = allEx.associate { it.id to it.name }
        val sessionData = history.map { SessionData(it.id, it.status, it.startedAt) }
        val today = LocalDate.now()
        val weeks = Stats.lastWeeks(today, 12)
        val counts = Stats.weeklyCounts(sessionData)
        val setData = validSets.map { it.toSetData() }
        val byExercise = setData.groupBy { it.exerciseId }
        val summaries = byExercise.map { (id, list) ->
            ExerciseSummary(
                id = id,
                name = names[id] ?: validSets.firstOrNull { it.exerciseId == id }?.exerciseName ?: id,
                sessions = list.map { it.sessionId }.distinct().size,
                record = Stats.record(list),
                lastAt = list.maxOf { it.completedAt },
            )
        }.sortedWith(compareByDescending<ExerciseSummary> { it.sessions }.thenByDescending { it.lastAt })
        val current = sel?.takeIf { s -> summaries.any { it.id == s } } ?: summaries.firstOrNull()?.id
        val (label, points) = current?.let { Stats.progression(byExercise[it].orEmpty()) } ?: ("" to emptyList())
        val setsBySession = validSets.groupBy { it.sessionId }
        ProgressState(
            loaded = true,
            streak = Stats.streak(sessionData, goal, today, goalHistory),
            dayStatus = Stats.dayStatuses(sessionData),
            sessionsByDay = history.groupBy { Stats.day(it.startedAt) },
            weekLabels = weeks.map { it.format(shortDate) },
            weekFrequency = weeks.map { (counts[it] ?: 0).toDouble() },
            weekVolume = Stats.weeklyVolume(setData, weeks),
            exercises = summaries,
            selectedExercise = current,
            progressLabel = label,
            progressValues = points.map { it.value },
            progressDates = points.map { it.day.format(shortDate) },
            body = bodyEntries,
            history = history.map { s ->
                val list = setsBySession[s.id].orEmpty()
                HistoryRow(s, list.size, list.sumOf { (it.reps ?: 0) * (it.weightKg ?: 0.0) })
            },
            totalSessions = history.count { it.status != SessionStatus.PULADO },
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressState())

    fun select(id: String) {
        selected.value = id
    }

    fun changeGoal(delta: Int) = viewModelScope.launch {
        prefs.setWeeklyGoal(state.value.streak.goal + delta)
    }

    fun saveBody(entry: BodyEntryEntity) = viewModelScope.launch { body.save(entry) }

    fun deleteBody(id: Long) = viewModelScope.launch { body.delete(id) }
}

package app.fitforge.ui.screens.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.fitforge.data.db.BodyEntryEntity
import app.fitforge.data.db.WorkoutDao
import app.fitforge.data.prefs.UserPrefsRepository
import app.fitforge.data.repo.BodyRepository
import app.fitforge.data.repo.PlanRepository
import app.fitforge.domain.plan.GeneratedPlan
import app.fitforge.domain.plan.UserProfile
import app.fitforge.domain.plan.defaultWeekdays
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

const val LAST_STEP = 6

data class OnboardingState(
    val loaded: Boolean = false,
    val step: Int = 0,
    val firstStep: Int = 0,
    val profile: UserProfile = UserProfile(weekdays = defaultWeekdays(3)),
    val homeEquipment: Set<String> = setOf("nenhum"),
    val plan: GeneratedPlan? = null,
    val hasGenerated: Boolean = false,
    val saving: Boolean = false,
    val finished: Boolean = false,
) {
    val canAdvance: Boolean
        get() = when (step) {
            2 -> profile.sex != null && profile.age != null && profile.heightCm != null && profile.weightKg != null
            5 -> profile.weekdays.size == profile.daysPerWeek
            else -> true
        }
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val prefs: UserPrefsRepository,
    private val plans: PlanRepository,
    private val body: BodyRepository,
    private val workoutDao: WorkoutDao,
) : ViewModel() {
    private val _state = MutableStateFlow(OnboardingState())
    val state: StateFlow<OnboardingState> = _state
    private var started = false

    fun init(edit: Boolean) {
        if (started) return
        started = true
        viewModelScope.launch {
            val saved = prefs.profile.first()
            val lastWeight = body.all.first().lastOrNull { it.weightKg != null }?.weightKg
            val profile = (saved ?: UserProfile(weekdays = defaultWeekdays(3))).let {
                if (it.weightKg == null && lastWeight != null) it.copy(weightKg = lastWeight) else it
            }.let { if (it.weekdays.size != it.daysPerWeek) it.copy(weekdays = defaultWeekdays(it.daysPerWeek)) else it }
            val first = if (edit) 1 else 0
            _state.value = OnboardingState(
                loaded = true,
                step = first,
                firstStep = first,
                profile = profile,
                homeEquipment = prefs.settings.first().homeEquipment,
                hasGenerated = workoutDao.observeAll().first().any { it.workout.templateId == PlanRepository.GENERATED },
            )
        }
    }

    fun update(block: (UserProfile) -> UserProfile) = _state.update { it.copy(profile = block(it.profile), plan = null) }

    fun setDays(d: Int) = update { it.copy(daysPerWeek = d, weekdays = defaultWeekdays(d)) }

    fun toggleWeekday(d: Int) = update { p ->
        val set = if (d in p.weekdays) p.weekdays - d else p.weekdays + d
        p.copy(weekdays = set.sorted())
    }

    fun setEquipment(e: Set<String>) = _state.update { it.copy(homeEquipment = e + "nenhum", plan = null) }

    fun next() {
        val s = _state.value
        if (!s.canAdvance) return
        val n = (s.step + 1).coerceAtMost(LAST_STEP)
        _state.update { it.copy(step = n) }
        if (n == LAST_STEP) viewModelScope.launch {
            prefs.setHomeEquipment(_state.value.homeEquipment)
            val plan = plans.generate(_state.value.profile)
            _state.update { it.copy(plan = plan) }
        }
    }

    fun back() = _state.update { it.copy(step = (it.step - 1).coerceAtLeast(it.firstStep)) }

    private suspend fun persistProfile() {
        val s = _state.value
        prefs.setProfile(s.profile)
        prefs.setHomeEquipment(s.homeEquipment)
        prefs.setOnboardingDone()
        val w = s.profile.weightKg
        if (w != null) {
            val today = LocalDate.now().toEpochDay()
            val existing = body.get(LocalDate.now())
            if (existing?.weightKg == null) body.save((existing ?: BodyEntryEntity(epochDay = today)).copy(weightKg = w))
        }
    }

    fun save() = viewModelScope.launch {
        val plan = _state.value.plan ?: return@launch
        _state.update { it.copy(saving = true) }
        persistProfile()
        plans.apply(plan)
        _state.update { it.copy(saving = false, finished = true) }
    }

    fun saveProfileOnly() = viewModelScope.launch {
        _state.update { it.copy(saving = true) }
        persistProfile()
        prefs.setWeeklyGoal(_state.value.profile.daysPerWeek)
        _state.update { it.copy(saving = false, finished = true) }
    }

    fun skipAll() = viewModelScope.launch {
        prefs.setOnboardingDone()
        _state.update { it.copy(finished = true) }
    }
}

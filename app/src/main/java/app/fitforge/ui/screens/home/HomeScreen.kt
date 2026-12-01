package app.fitforge.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.fitforge.data.repo.SessionRepository
import app.fitforge.data.repo.TemplateRepository
import app.fitforge.data.repo.WorkoutRepository
import app.fitforge.domain.model.PlanItem
import app.fitforge.domain.model.SessionPlan
import app.fitforge.domain.model.StepBuilder
import app.fitforge.session.ActiveSessionManager
import app.fitforge.ui.components.bounceClick
import app.fitforge.ui.components.enterAnimation
import app.fitforge.ui.components.formatMinutes
import app.fitforge.ui.screens.setup.rememberSessionGate
import app.fitforge.ui.screens.workouts.ActiveBanner
import app.fitforge.ui.theme.Ember
import app.fitforge.ui.theme.EmberDeep
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import app.fitforge.domain.stats.SessionData
import app.fitforge.domain.stats.Stats
import app.fitforge.ui.screens.progress.Flame
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

data class TodayWorkout(val id: Long, val name: String, val exercises: Int, val minutes: Int)

data class HomeState(
    val today: TodayWorkout? = null,
    val hasWorkouts: Boolean = false,
    val weekCount: Int = 0,
    val weekGoal: Int = 3,
    val streakWeeks: Int = 0,
    val activeName: String? = null,
    val loaded: Boolean = false,
    val restDay: Boolean = false,
    val nextPlanned: String? = null,
    val doneToday: Boolean = false,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val workouts: WorkoutRepository,
    private val sessions: SessionRepository,
    private val templates: TemplateRepository,
    private val active: ActiveSessionManager,
    private val prefs: app.fitforge.data.prefs.UserPrefsRepository,
) : ViewModel() {
    private val weekStart = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    val state: StateFlow<HomeState> = combine(
        workouts.all,
        combine(sessions.observeLastWorkoutId(), prefs.schedule) { a, b -> a to b },
        combine(sessions.history, prefs.settings, prefs.goalHistory) { h, st, gh ->
            Stats.streak(h.map { SessionData(it.id, it.status, it.startedAt) }, st.weeklyGoal, history = gh) to
                h.any { it.status != "pulado" && Stats.day(it.startedAt) == LocalDate.now() }
        },
        active.state.map { it?.plan?.name },
    ) { list, (lastId, schedule), (streak, doneToday), activeName ->
        val byId = list.associateBy { it.workout.id }
        val todayDow = LocalDate.now().dayOfWeek.value
        val planned = schedule.filterValues { it in byId }
        val usePlan = planned.isNotEmpty()
        val next = if (usePlan) {
            planned[todayDow]?.let { byId[it] }
        } else if (list.isEmpty()) null else {
            val idx = list.indexOfFirst { it.workout.id == lastId }
            list[(idx + 1).mod(list.size)]
        }
        val nextPlanned = if (usePlan) {
            (1..7).map { (todayDow + it - 1) % 7 + 1 }.firstOrNull { it in planned }?.let { d ->
                app.fitforge.ui.screens.onboarding.WEEKDAY_LONG[d - 1] + " · " + byId[planned.getValue(d)]!!.workout.name
            }
        } else null
        HomeState(
            today = next?.let { w ->
                val items = w.items
                val plan = SessionPlan(
                    w.workout.id, w.workout.name, w.workout.mode, w.workout.rounds, w.workout.workSec, w.workout.restSec,
                    items.map { PlanItem(it.exerciseId, "", it.sets, it.reps, it.durationSec, it.weightKg, it.restSec, it.groupKey) },
                )
                TodayWorkout(w.workout.id, w.workout.name, items.size, StepBuilder.estimateMinutes(plan))
            },
            hasWorkouts = list.isNotEmpty(),
            weekCount = streak.thisWeek,
            weekGoal = streak.goal,
            streakWeeks = streak.weeks,
            activeName = activeName,
            loaded = true,
            restDay = usePlan && next == null,
            nextPlanned = nextPlanned,
            doneToday = doneToday,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    fun startWorkout(id: Long, onStarted: () -> Unit) = viewModelScope.launch {
        workouts.planFor(id)?.let { active.start(it); onStarted() }
    }

    fun startQuickHome(onStarted: () -> Unit) = viewModelScope.launch {
        val t = templates.get("express_20") ?: return@launch
        val plan = templates.planFor(t, 0)
        workouts.prefetchImages(plan.items.map { it.exerciseId })
        active.start(plan)
        onStarted()
    }
}

@Composable
fun HomeScreen(
    onOpenLibrary: () -> Unit,
    onOpenWorkouts: () -> Unit,
    onOpenTemplate: (String) -> Unit,
    onSessionStarted: () -> Unit,
    onOpenProgress: () -> Unit = {},
    vm: HomeViewModel = hiltViewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val gate = rememberSessionGate()
    val greeting = when (LocalTime.now().hour) {
        in 5..11 -> "Bom dia"
        in 12..17 -> "Boa tarde"
        else -> "Boa noite"
    }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(20.dp),
    ) {
        Text(greeting, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Bora treinar?", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(16.dp))

        s.activeName?.let { name ->
            ActiveBanner(name, Modifier.padding(bottom = 12.dp), onSessionStarted)
        }

        val today = s.today
        Box(
            Modifier
                .enterAnimation(0)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(Ember, EmberDeep, Color(0xFFB8360B))))
                .bounceClick(onClick = onOpenWorkouts)
                .padding(22.dp),
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.LocalFireDepartment, null, tint = Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text("Treino de hoje", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
                    Spacer(Modifier.weight(1f))
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.18f))
                            .bounceClick(onClick = onOpenProgress)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (s.streakWeeks > 0) {
                            Flame(active = true, modifier = Modifier.size(16.dp))
                            Text(" ${s.streakWeeks} sem · ", style = MaterialTheme.typography.labelLarge, color = Color.White)
                        }
                        Text("${s.weekCount}/${s.weekGoal} na semana", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (s.restDay) {
                    Text("Hoje é descanso", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    Text(
                        (s.nextPlanned?.let { "Próximo: $it. " } ?: "") + "Uma mobilidade leve ajuda na recuperação.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White)
                            .bounceClick { onOpenTemplate("mobilidade_10") }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Mobilidade 10 min", style = MaterialTheme.typography.titleSmall, color = EmberDeep)
                    }
                } else if (today != null) {
                    if (s.doneToday) {
                        Text(
                            "Feito hoje! Quer mais um?",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    Text(today.name, style = MaterialTheme.typography.headlineSmall, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${today.exercises} exercícios · ~${formatMinutes(today.minutes)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White)
                            .bounceClick {
                                gate { vm.startWorkout(today.id, onSessionStarted) }
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = EmberDeep)
                        Text(" Começar", style = MaterialTheme.typography.titleSmall, color = EmberDeep)
                    }
                } else {
                    Text(if (s.streakWeeks > 0 || s.weekCount > 0) "Escolha o treino de hoje" else "Escolha seu primeiro treino", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    Text(
                        "Monte um do zero ou salve um dos prontos para ele aparecer aqui todo dia.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        ShortcutCard(
            icon = Icons.Rounded.Home,
            title = "Treino rápido em casa",
            subtitle = "20 minutos, sem equipamento · começa agora",
            accent = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.enterAnimation(1),
            onClick = {
                gate { vm.startQuickHome(onSessionStarted) }
            },
        )
        Spacer(Modifier.height(12.dp))
        ShortcutCard(
            icon = Icons.Rounded.Bolt,
            title = "HIIT para emagrecer",
            subtitle = "40s de esforço, 20s de pausa",
            accent = MaterialTheme.colorScheme.primary,
            modifier = Modifier.enterAnimation(2),
            onClick = { onOpenTemplate("hiit_emagrecer") },
        )
        Spacer(Modifier.height(12.dp))
        ShortcutCard(
            icon = Icons.Rounded.MenuBook,
            title = "Biblioteca de exercícios",
            subtitle = "Busque por músculo, equipamento ou local",
            accent = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.enterAnimation(3),
            onClick = onOpenLibrary,
        )
    }
}

@Composable
private fun ShortcutCard(icon: ImageVector, title: String, subtitle: String, accent: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .bounceClick(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(accent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = accent) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

package app.fitforge.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.fitforge.data.prefs.UserPrefsRepository
import app.fitforge.data.repo.PlanRepository
import app.fitforge.data.repo.WorkoutRepository
import app.fitforge.domain.plan.UserProfile
import app.fitforge.domain.plan.bmiLabel
import app.fitforge.ui.components.bounceClick
import app.fitforge.ui.components.formatKg
import app.fitforge.ui.components.formatMinutes
import app.fitforge.ui.screens.onboarding.WEEKDAY_LONG
import app.fitforge.ui.screens.onboarding.WEEKDAY_SHORT
import app.fitforge.ui.theme.Ember
import app.fitforge.ui.theme.EmberDeep
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class PlanDay(val weekday: Int, val workoutId: Long?, val workoutName: String?)

data class PlanCardState(
    val profile: UserProfile? = null,
    val days: List<PlanDay> = emptyList(),
    val workouts: List<Pair<Long, String>> = emptyList(),
    val loaded: Boolean = false,
)

@HiltViewModel
class PlanCardViewModel @Inject constructor(
    prefs: UserPrefsRepository,
    private val plans: PlanRepository,
    workouts: WorkoutRepository,
) : ViewModel() {
    val state: StateFlow<PlanCardState> = combine(prefs.profile, plans.schedule, workouts.all) { profile, schedule, list ->
        val names = list.associate { it.workout.id to it.workout.name }
        PlanCardState(
            profile = profile,
            days = (1..7).map { d -> PlanDay(d, schedule[d]?.takeIf { it in names }, schedule[d]?.let { names[it] }) },
            workouts = list.map { it.workout.id to it.workout.name },
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanCardState())

    fun setDay(weekday: Int, workoutId: Long?) = viewModelScope.launch { plans.setDay(weekday, workoutId) }
}

@Composable
fun ProfileHeader(onEdit: () -> Unit, vm: PlanCardViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val p = s.profile
    Column(
        Modifier
            .padding(top = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Ember, EmberDeep)))
            .bounceClick(pressedScale = 0.99f, onClick = onEdit)
            .padding(20.dp),
    ) {
        if (p == null) {
            Text("Monte seu perfil", style = MaterialTheme.typography.titleLarge, color = androidx.compose.ui.graphics.Color.White)
            Text(
                "Objetivo, rotina e onde você treina viram um plano semanal automático.",
                style = MaterialTheme.typography.bodyMedium,
                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f),
            )
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(onClick = onEdit) {
                Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp))
                Text(" Começar")
            }
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.goal.label, style = MaterialTheme.typography.titleLarge, color = androidx.compose.ui.graphics.Color.White)
                Text(
                    "${p.experience.label} · ${p.place.label} · ${p.daysPerWeek}x/semana · ${formatMinutes(p.minutes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f),
                )
            }
            Icon(Icons.Rounded.Edit, "Editar perfil", tint = androidx.compose.ui.graphics.Color.White)
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            p.weightKg?.let { Mini("Peso", "${formatKg(it)} kg", Modifier.weight(1f)) }
            p.bmi?.let { Mini("IMC · " + bmiLabel(it), String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f", it), Modifier.weight(1.3f)) }
            p.tdee?.let { Mini("Gasto/dia", "$it kcal", Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun Mini(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.16f))
            .padding(10.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleSmall, color = androidx.compose.ui.graphics.Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MaterialTheme.typography.labelSmall, color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.8f))
    }
}

@Composable
fun PlanCard(onRegenerate: () -> Unit, onOpenWorkout: (Long) -> Unit, vm: PlanCardViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Int?>(null) }
    if (!s.loaded) return
    val today = LocalDate.now().dayOfWeek.value
    Column(
        Modifier
            .padding(top = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Meu plano", style = MaterialTheme.typography.titleMedium)
                Text("Toque no dia para trocar o treino", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onRegenerate) {
                Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp))
                Text(" Gerar novo")
            }
        }
        Spacer(Modifier.height(6.dp))
        s.days.forEach { d ->
            val isToday = d.weekday == today
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isToday) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else androidx.compose.ui.graphics.Color.Transparent)
                    .bounceClick(pressedScale = 0.98f) { editing = d.weekday }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    WEEKDAY_SHORT[d.weekday - 1],
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(44.dp),
                )
                if (d.workoutName != null) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        d.workoutName,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f).bounceClick { d.workoutId?.let(onOpenWorkout) },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Icon(Icons.Rounded.Hotel, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.outline)
                    Spacer(Modifier.width(8.dp))
                    Text("Descanso", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                }
            }
        }
    }

    editing?.let { day ->
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(WEEKDAY_LONG[day - 1]) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TextButton(onClick = { vm.setDay(day, null); editing = null }) { Text("Descanso") }
                    s.workouts.forEach { (id, name) ->
                        TextButton(onClick = { vm.setDay(day, id); editing = null }) { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                    if (s.workouts.isEmpty()) {
                        Text("Você ainda não tem treinos salvos.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { editing = null }) { Text("Fechar") } },
        )
    }
}

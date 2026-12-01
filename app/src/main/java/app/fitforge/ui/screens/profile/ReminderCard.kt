package app.fitforge.ui.screens.profile

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.fitforge.data.prefs.UserPrefsRepository
import app.fitforge.reminders.ReminderScheduler
import app.fitforge.reminders.ReminderSettings
import app.fitforge.ui.components.SelectChip
import app.fitforge.ui.screens.library.toggle
import app.fitforge.ui.screens.onboarding.WEEKDAY_SHORT
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReminderUi(val settings: ReminderSettings = ReminderSettings(), val planDays: Set<Int> = emptySet())

@HiltViewModel
class ReminderViewModel @Inject constructor(
    private val prefs: UserPrefsRepository,
    private val scheduler: ReminderScheduler,
) : ViewModel() {
    val state: StateFlow<ReminderUi> = combine(prefs.reminders, prefs.schedule) { r, sch -> ReminderUi(r, sch.keys) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ReminderUi())

    fun update(block: (ReminderSettings) -> ReminderSettings) = viewModelScope.launch {
        prefs.setReminders(block(state.value.settings))
        scheduler.reschedule()
    }

    fun test() = viewModelScope.launch { scheduler.fire(force = true) }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ReminderCard(vm: ReminderViewModel = hiltViewModel()) {
    val ui by vm.state.collectAsStateWithLifecycle()
    val s = ui.settings
    var picking by remember { mutableStateOf(false) }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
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
                Text("Lembretes", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Avisa no horário escolhido, só se você ainda não treinou no dia.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = s.enabled, onCheckedChange = { on ->
                if (on && Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                vm.update { it.copy(enabled = on) }
            })
        }
        AnimatedVisibility(s.enabled) {
            Column {
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(onClick = { picking = true }) {
                    Icon(Icons.Rounded.Alarm, null)
                    Text("  %02d:%02d".format(s.minuteOfDay / 60, s.minuteOfDay % 60), style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Nos dias do meu plano", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = s.followPlan, onCheckedChange = { v -> vm.update { it.copy(followPlan = v) } })
                }
                val days = if (s.followPlan && ui.planDays.isNotEmpty()) ui.planDays else s.days
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..7).forEach { d ->
                        SelectChip(
                            WEEKDAY_SHORT[d - 1],
                            d in days,
                            { if (!s.followPlan || ui.planDays.isEmpty()) vm.update { it.copy(days = it.days.toggle(d)) } },
                        )
                    }
                }
                if (s.followPlan && ui.planDays.isEmpty()) {
                    Text(
                        "Você ainda não tem plano; usando os dias marcados.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                val ctx = androidx.compose.ui.platform.LocalContext.current
                if (!androidx.core.app.NotificationManagerCompat.from(ctx).areNotificationsEnabled()) {
                    Text(
                        "As notificações do FitForge estão bloqueadas: libere em Perfil > Timer confiável.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                TextButton(onClick = vm::test, modifier = Modifier.padding(top = 4.dp)) { Text("Testar lembrete agora") }
            }
        }
    }

    if (picking) {
        val state = rememberTimePickerState(s.minuteOfDay / 60, s.minuteOfDay % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("Horário do lembrete") },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    vm.update { it.copy(minuteOfDay = state.hour * 60 + state.minute) }
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancelar") } },
        )
    }
}

package app.fitforge.ui.screens.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Timelapse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.fitforge.data.db.SessionEntity
import app.fitforge.data.db.SetLogEntity
import app.fitforge.data.repo.SessionRepository
import app.fitforge.data.repo.SessionStatus
import app.fitforge.ui.components.EmptyState
import app.fitforge.ui.components.StatPill
import app.fitforge.ui.components.Tag
import app.fitforge.ui.components.bounceClick
import app.fitforge.ui.components.formatClock
import app.fitforge.ui.components.formatKg
import app.fitforge.ui.components.formatSetShort
import app.fitforge.ui.navigation.SessionDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import javax.inject.Inject

private val ptBR: Locale = Locale.forLanguageTag("pt-BR")
private val dayFmt = DateTimeFormatter.ofPattern("EEE, d 'de' MMM", ptBR)
private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", ptBR)

fun dayLabel(millis: Long): String {
    val d = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    val today = LocalDate.now()
    return when (d) {
        today -> "Hoje"
        today.minusDays(1) -> "Ontem"
        else -> d.format(dayFmt).replaceFirstChar { it.uppercase() }
    }
}

fun timeLabel(millis: Long): String = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(timeFmt)

fun statusVisual(status: String): Triple<ImageVector, String, Color?> = when (status) {
    SessionStatus.FEITO -> Triple(Icons.Rounded.CheckCircle, "Feito", null)
    SessionStatus.PARCIAL -> Triple(Icons.Rounded.Timelapse, "Parcial", Color(0xFFFFB020))
    else -> Triple(Icons.Rounded.EventBusy, "Pulado", Color(0xFF8A8F9C))
}

@Composable
fun HistoryItem(row: HistoryRow, onClick: () -> Unit) {
    val (icon, label, c) = statusVisual(row.session.status)
    val color = c ?: MaterialTheme.colorScheme.secondary
    Row(
        Modifier
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .bounceClick(pressedScale = 0.98f, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = color)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(row.session.workoutName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (row.session.status == SessionStatus.PULADO) {
                    "Pulado" + (row.session.skipReason?.let { " · $it" } ?: "")
                } else {
                    timeLabel(row.session.startedAt) + " · " + formatClock(row.session.durationSec.toLong()) + " · ${row.sets} séries" +
                        if (row.volume > 0) " · ${formatKg(row.volume)} kg" else ""
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}


data class HistoryRow(val session: SessionEntity, val sets: Int, val volume: Double)

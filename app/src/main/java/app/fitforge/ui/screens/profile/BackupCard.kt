package app.fitforge.ui.screens.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.fitforge.data.backup.BackupException
import app.fitforge.data.backup.BackupFile
import app.fitforge.data.backup.BackupManager
import app.fitforge.data.backup.BackupSummary
import app.fitforge.data.backup.summary
import app.fitforge.data.prefs.UserPrefsRepository
import app.fitforge.session.ActiveSessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

data class BackupUiState(
    val busy: Boolean = false,
    val message: String? = null,
    val error: Boolean = false,
    val pending: BackupFile? = null,
)

@HiltViewModel
class BackupViewModel @Inject constructor(
    private val backup: BackupManager,
    private val prefs: UserPrefsRepository,
    private val session: ActiveSessionManager,
) : ViewModel() {
    private val _state = MutableStateFlow(BackupUiState())
    val state: StateFlow<BackupUiState> = _state
    val lastExport: StateFlow<Long?> = prefs.lastBackupAt.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun export(uri: Uri) = viewModelScope.launch {
        _state.value = BackupUiState(busy = true)
        runCatching { backup.export(uri) }
            .onSuccess {
                prefs.setLastBackupAt(System.currentTimeMillis())
                _state.value = BackupUiState(message = "Backup salvo: ${describe(it)}.")
            }
            .onFailure { _state.value = BackupUiState(message = it.message ?: "Falha ao exportar.", error = true) }
    }

    fun read(uri: Uri) = viewModelScope.launch {
        if (session.state.value != null) {
            _state.value = BackupUiState(message = "Termine ou descarte o treino em andamento antes de importar.", error = true)
            return@launch
        }
        _state.value = BackupUiState(busy = true)
        runCatching { backup.read(uri) }
            .onSuccess { _state.value = BackupUiState(pending = it) }
            .onFailure { _state.value = BackupUiState(message = (it as? BackupException)?.message ?: "Arquivo inválido.", error = true) }
    }

    fun confirmImport() = viewModelScope.launch {
        val file = _state.value.pending ?: return@launch
        _state.value = BackupUiState(busy = true)
        runCatching { backup.restore(file) }
            .onSuccess { _state.value = BackupUiState(message = "Dados importados: ${describe(file.summary())}.") }
            .onFailure { _state.value = BackupUiState(message = "Falha ao importar: ${it.message}", error = true) }
    }

    fun cancelImport() {
        _state.value = BackupUiState()
    }
}

private val dateTime = SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale.forLanguageTag("pt-BR"))

fun describe(s: BackupSummary): String =
    "${s.sessions} sessões, ${s.sets} séries, ${s.workouts} treinos, ${s.bodyEntries} registros de peso, " +
        "${s.customExercises} exercícios próprios e ${s.favorites} favoritos"

@Composable
fun BackupCard(vm: BackupViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val last by vm.lastExport.collectAsStateWithLifecycle()
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.export(uri)
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.read(uri)
    }
    Column(
        Modifier
            .padding(top = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(18.dp),
    ) {
        Text("Backup dos dados", style = MaterialTheme.typography.titleMedium)
        Text(
            "Exporta tudo (treinos, histórico, recordes, peso, exercícios próprios e ajustes) num arquivo JSON. " +
                "Guarde no Drive ou no PC para não perder nada ao trocar de celular.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            last?.let { "Último backup: ${dateTime.format(Date(it))}" } ?: "Nenhum backup feito ainda",
            style = MaterialTheme.typography.labelLarge,
            color = if (last == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        AnimatedVisibility(s.busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(50)))
        }
        s.message?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = if (s.error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    val name = "fitforge-backup-" + SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date()) + ".json"
                    exporter.launch(name)
                },
                enabled = !s.busy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.FileDownload, null)
                Text(" Exportar")
            }
            OutlinedButton(
                onClick = { importer.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*")) },
                enabled = !s.busy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.FileUpload, null)
                Text(" Importar")
            }
        }
    }

    s.pending?.let { file ->
        val sum = file.summary()
        AlertDialog(
            onDismissRequest = vm::cancelImport,
            title = { Text("Substituir os dados atuais?") },
            text = {
                Text(
                    "Backup de ${dateTime.format(Date(sum.exportedAt))} (versão ${sum.appVersion}) com ${describe(sum)}.\n\n" +
                        "Tudo o que está no app agora será trocado pelo conteúdo do arquivo. Se tiver dúvida, exporte um backup antes.",
                )
            },
            confirmButton = { TextButton(onClick = vm::confirmImport) { Text("Importar e substituir") } },
            dismissButton = { TextButton(onClick = vm::cancelImport) { Text("Cancelar") } },
        )
    }
}

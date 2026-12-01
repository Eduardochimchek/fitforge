package app.fitforge.ui.screens.progress

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.fitforge.data.db.BodyEntryEntity
import app.fitforge.ui.components.formatKg
import java.time.LocalDate

private fun Double?.txt() = this?.let { formatKg(it) }.orEmpty()
private fun String.num(): Double? = replace(',', '.').trim().toDoubleOrNull()?.takeIf { it > 0 }

@Composable
fun BodyDialog(
    existing: BodyEntryEntity?,
    last: BodyEntryEntity?,
    onDismiss: () -> Unit,
    onSave: (BodyEntryEntity) -> Unit,
) {
    var weight by rememberSaveable { mutableStateOf((existing?.weightKg ?: last?.weightKg).txt()) }
    var waist by rememberSaveable { mutableStateOf(existing?.waistCm.txt()) }
    var hip by rememberSaveable { mutableStateOf(existing?.hipCm.txt()) }
    var chest by rememberSaveable { mutableStateOf(existing?.chestCm.txt()) }
    var arm by rememberSaveable { mutableStateOf(existing?.armCm.txt()) }
    var thigh by rememberSaveable { mutableStateOf(existing?.thighCm.txt()) }
    var showMeasures by rememberSaveable { mutableStateOf(existing?.let { listOf(it.waistCm, it.hipCm, it.chestCm, it.armCm, it.thighCm).any { m -> m != null } } ?: false) }
    val ok = weight.num() != null || listOf(waist, hip, chest, arm, thigh).any { it.num() != null }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registro de hoje") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Peso (kg)", weight) { weight = it }
                if (!showMeasures) {
                    TextButton(onClick = { showMeasures = true }) { Text("+ Medidas (cm)") }
                }
                AnimatedVisibility(showMeasures) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Field("Cintura", waist, Modifier.weight(1f)) { waist = it }
                            Field("Quadril", hip, Modifier.weight(1f)) { hip = it }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Field("Peito", chest, Modifier.weight(1f)) { chest = it }
                            Field("Braço", arm, Modifier.weight(1f)) { arm = it }
                        }
                        Field("Coxa", thigh) { thigh = it }
                    }
                }
                Text(
                    "Para comparar, meça sempre no mesmo horário (de manhã, em jejum, é o mais estável).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = ok,
                onClick = {
                    onSave(
                        BodyEntryEntity(
                            epochDay = LocalDate.now().toEpochDay(),
                            weightKg = weight.num(),
                            waistCm = waist.num(),
                            hipCm = hip.num(),
                            chestCm = chest.num(),
                            armCm = arm.num(),
                            thighCm = thigh.num(),
                        ),
                    )
                },
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun Field(label: String, value: String, modifier: Modifier = Modifier.fillMaxWidth(), onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || it == ',' || it == '.' }.take(6)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier,
    )
}

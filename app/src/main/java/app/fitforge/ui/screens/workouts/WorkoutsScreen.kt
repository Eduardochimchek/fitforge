package app.fitforge.ui.screens.workouts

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SportsGymnastics
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.fitforge.domain.model.Exercise
import app.fitforge.domain.model.WorkoutMode
import app.fitforge.ui.components.ExerciseImage
import app.fitforge.ui.components.SelectChip
import app.fitforge.ui.components.Stepper
import app.fitforge.ui.components.Tag
import app.fitforge.ui.components.bounceClick
import app.fitforge.ui.components.formatMinutes
import app.fitforge.ui.components.rememberNotificationPermission
import app.fitforge.ui.theme.CategoryColors
import app.fitforge.ui.theme.Ember
import app.fitforge.ui.theme.Sky

fun templateIcon(icon: String): ImageVector = when (icon) {
    "home" -> Icons.Rounded.Home
    "bolt" -> Icons.Rounded.Bolt
    "gymnastics" -> Icons.Rounded.SportsGymnastics
    "timer" -> Icons.Rounded.Timer
    "core", "yoga" -> Icons.Rounded.SelfImprovement
    else -> Icons.Rounded.FitnessCenter
}

fun templateColor(icon: String): Color = when (icon) {
    "home" -> Sky
    "bolt" -> CategoryColors.getValue("hiit")
    "gymnastics" -> CategoryColors.getValue("calistenia")
    "timer" -> Color(0xFFC6F432)
    "core" -> CategoryColors.getValue("cardio")
    "yoga" -> CategoryColors.getValue("mobilidade")
    else -> Ember
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutsScreen(
    onOpenWorkout: (Long) -> Unit,
    onOpenTemplate: (String) -> Unit,
    onNewWorkout: () -> Unit,
    onSessionStarted: () -> Unit,
    vm: WorkoutsViewModel = hiltViewModel(),
) {
    val mine by vm.myWorkouts.collectAsStateWithLifecycle()
    val templates by vm.templateCards.collectAsStateWithLifecycle()
    val active by vm.activeSessionName.collectAsStateWithLifecycle()
    var showTimer by rememberSaveable { mutableStateOf(false) }
    val askNotif = rememberNotificationPermission()

    Box(Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(bottom = 100.dp)) {
            item {
                Column(Modifier.statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
                    Text("Treinos", style = MaterialTheme.typography.headlineLarge)
                }
            }
            active?.let { name ->
                item {
                    ActiveBanner(name) { onSessionStarted() }
                }
            }
            item { Section("Meus treinos") }
            val list = mine
            if (list != null && list.isEmpty()) {
                item {
                    Text(
                        "Você ainda não tem treinos salvos. Crie um do zero ou adicione um dos prontos abaixo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            }
            items(list.orEmpty(), key = { it.id }) { w ->
                MyWorkoutCard(
                    w,
                    onClick = { onOpenWorkout(w.id) },
                    onStart = {
                        askNotif()
                        vm.startWorkout(w.id, onSessionStarted)
                    },
                    modifier = Modifier.animateItem(),
                )
            }
            item {
                Spacer(Modifier.height(8.dp))
                QuickTimerCard { showTimer = true }
            }
            val home = templates.filter { it.template.grupo == "casa" }
            val gym = templates.filter { it.template.grupo != "casa" }
            if (home.isNotEmpty()) item { Section("Prontos · Em casa e emagrecimento") }
            items(home, key = { it.template.id }) { t -> TemplateRow(t) { onOpenTemplate(t.template.id) } }
            if (gym.isNotEmpty()) item { Section("Prontos · Academia") }
            items(gym, key = { it.template.id }) { t -> TemplateRow(t) { onOpenTemplate(t.template.id) } }
        }
        ExtendedFloatingActionButton(
            onClick = onNewWorkout,
            icon = { Icon(Icons.Rounded.Add, null) },
            text = { Text("Novo treino") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        )
    }

    if (showTimer) {
        ModalBottomSheet(onDismissRequest = { showTimer = false }) {
            FreeTimerSheet { mode, work, rest, rounds ->
                showTimer = false
                askNotif()
                vm.startFreeTimer(mode, work, rest, rounds, onSessionStarted)
            }
        }
    }
}

@Composable
fun Section(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp),
    )
}

@Composable
fun ActiveBanner(name: String, modifier: Modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), onClick: () -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .bounceClick(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.PlayArrow, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Treino em andamento", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Text("Continuar", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

@Composable
private fun MyWorkoutCard(w: WorkoutCard, onClick: () -> Unit, onStart: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .bounceClick(pressedScale = 0.98f, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PreviewStack(w.preview)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(w.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tag(if (w.place == "casa") "Casa" else "Academia", icon = if (w.place == "casa") Icons.Rounded.Home else Icons.Rounded.FitnessCenter)
                Tag("${w.exerciseCount} ex · ~${formatMinutes(w.minutes)}")
            }
        }
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .bounceClick(onClick = onStart),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.PlayArrow, "Começar", tint = Color.White) }
    }
}

@Composable
fun PreviewStack(preview: List<Exercise>) {
    Box(Modifier.size(width = 64.dp, height = 56.dp)) {
        preview.take(3).forEachIndexed { i, e ->
            ExerciseImage(
                images = e.images,
                category = e.category,
                pictogram = e.pictogram,
                animate = false,
                iconSize = 18.dp,
                modifier = Modifier
                    .offset(x = (i * 10).dp, y = (i * 4).dp)
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
        }
    }
}

@Composable
private fun QuickTimerCard(onClick: () -> Unit) {
    Row(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF2A1A4A), Color(0xFF1B2A55))))
            .bounceClick(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Timer, null, tint = Color.White)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Timer intervalado", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text("Tabata ou EMOM livre, só o cronômetro", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f))
        }
    }
}

@Composable
private fun TemplateRow(t: TemplateCard, onClick: () -> Unit) {
    val c = templateColor(t.template.icone)
    Row(
        Modifier
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.horizontalGradient(listOf(c.copy(alpha = 0.22f), MaterialTheme.colorScheme.surfaceContainer)))
            .bounceClick(pressedScale = 0.98f, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(c.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
            Icon(templateIcon(t.template.icone), null, tint = c, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(t.template.nome, style = MaterialTheme.typography.titleMedium)
            Text(
                t.template.descricao,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tag("~${formatMinutes(t.minutes)}", icon = Icons.Rounded.Timer)
                if (t.template.treinos.size > 1) Tag("${t.template.treinos.size} treinos")
                Tag(levelLabel(t.template.nivel))
            }
        }
    }
}

fun levelLabel(code: String) = when (code) {
    "intermediario" -> "Intermediário"
    "avancado" -> "Avançado"
    else -> "Iniciante"
}

@Composable
private fun FreeTimerSheet(onStart: (WorkoutMode, Int, Int, Int) -> Unit) {
    var mode by rememberSaveable { mutableStateOf(WorkoutMode.TABATA) }
    var work by rememberSaveable { mutableIntStateOf(20) }
    var rest by rememberSaveable { mutableIntStateOf(10) }
    var rounds by rememberSaveable { mutableIntStateOf(8) }
    Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
        Text("Timer intervalado", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectChip("Tabata", mode == WorkoutMode.TABATA, {
                mode = WorkoutMode.TABATA; work = 20; rest = 10; rounds = 8
            })
            SelectChip("EMOM", mode == WorkoutMode.EMOM, {
                mode = WorkoutMode.EMOM; work = 60; rest = 0; rounds = 10
            })
        }
        Spacer(Modifier.height(14.dp))
        Stepper(if (mode == WorkoutMode.EMOM) "Intervalo (s)" else "Esforço (s)", "$work", { work = (work - 5).coerceAtLeast(5) }, { work += 5 }, Modifier.fillMaxWidth())
        if (mode == WorkoutMode.TABATA) {
            Spacer(Modifier.height(8.dp))
            Stepper("Pausa (s)", "$rest", { rest = (rest - 5).coerceAtLeast(0) }, { rest += 5 }, Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(8.dp))
        Stepper("Rodadas", "$rounds", { rounds = (rounds - 1).coerceAtLeast(1) }, { rounds += 1 }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        val total = if (mode == WorkoutMode.EMOM) work * rounds else work * rounds + rest * (rounds - 1)
        Text(
            "Total: ${total / 60} min ${total % 60}s",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { onStart(mode, work, rest, rounds) },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            Icon(Icons.Rounded.PlayArrow, null)
            Text(" Começar", fontWeight = FontWeight.Bold)
        }
    }
}

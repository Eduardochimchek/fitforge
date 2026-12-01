package app.fitforge.ui.screens.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.fitforge.domain.model.Equipment
import app.fitforge.domain.plan.Experience
import app.fitforge.domain.plan.Goal
import app.fitforge.domain.plan.Sex
import app.fitforge.domain.plan.TrainPlace
import app.fitforge.domain.plan.bmiLabel
import app.fitforge.ui.components.SelectChip
import app.fitforge.ui.components.Stepper
import app.fitforge.ui.components.bounceClick
import app.fitforge.ui.components.formatKg
import app.fitforge.ui.components.formatMinutes
import app.fitforge.ui.screens.library.toggle
import app.fitforge.ui.screens.progress.Flame
import app.fitforge.ui.screens.workouts.templateIcon
import app.fitforge.ui.theme.NumberStyle

val WEEKDAY_SHORT = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
val WEEKDAY_LONG = listOf("Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado", "Domingo")

@Composable
fun OnboardingScreen(edit: Boolean, onDone: () -> Unit, vm: OnboardingViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(edit) { vm.init(edit) }
    LaunchedEffect(s.finished) { if (s.finished) onDone() }
    if (!s.loaded) return Box(Modifier.fillMaxSize())
    BackHandler(enabled = s.step > s.firstStep) { vm.back() }
    val progress by animateFloatAsState((s.step - s.firstStep + 1f) / (LAST_STEP - s.firstStep + 1f), tween(400), label = "p")

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (s.step > s.firstStep) vm.back() else onDone() }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Voltar")
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(50)),
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            TextButton(onClick = { if (edit) onDone() else vm.skipAll() }) { Text(if (edit) "Fechar" else "Pular") }
        }
        AnimatedContent(
            targetState = s.step,
            transitionSpec = {
                val fwd = targetState > initialState
                (slideInHorizontally(tween(320)) { if (fwd) it / 2 else -it / 2 } + fadeIn(tween(320))) togetherWith
                    (slideOutHorizontally(tween(250)) { if (fwd) -it / 3 else it / 3 } + fadeOut(tween(200)))
            },
            label = "step",
            modifier = Modifier.weight(1f),
        ) { step ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp),
            ) {
                when (step) {
                    0 -> Welcome()
                    1 -> GoalStep(s, vm)
                    2 -> BodyStep(s, vm)
                    3 -> ExperienceStep(s, vm)
                    4 -> PlaceStep(s, vm)
                    5 -> RoutineStep(s, vm)
                    else -> SummaryStep(s, vm)
                }
            }
        }
        Box(Modifier.padding(20.dp)) {
            if (s.step < LAST_STEP) {
                Button(
                    onClick = vm::next,
                    enabled = s.canAdvance,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) { Text(if (s.step == 0) "Vamos lá" else if (s.step == LAST_STEP - 1) "Gerar meu plano" else "Continuar", fontWeight = FontWeight.Bold) }
            } else {
                Column {
                    Button(
                        onClick = vm::save,
                        enabled = !s.saving && s.plan != null,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) {
                        if (s.saving) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                        else Text("Salvar plano e começar", fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = vm::saveProfileOnly, enabled = !s.saving, modifier = Modifier.fillMaxWidth()) {
                        Text("Só salvar o perfil, sem trocar meus treinos")
                    }
                }
            }
        }
    }
}

@Composable
private fun Title(title: String, subtitle: String? = null) {
    Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 12.dp))
    if (subtitle != null) {
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
    Spacer(Modifier.height(20.dp))
}

@Composable
private fun Welcome() {
    Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Flame(active = true, modifier = Modifier.size(140.dp))
        Spacer(Modifier.height(24.dp))
        Text("Bem-vindo ao FitForge", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(
            "Umas perguntas rápidas para montar um plano semanal do seu jeito: em casa, na academia ou nos dois. " +
                "Depois dá para editar tudo.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun OptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val border by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, label = "b")
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        label = "bg",
    )
    Row(
        Modifier
            .padding(bottom = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(bg)
            .border(2.dp, border, RoundedCornerShape(22.dp))
            .bounceClick(onClick = onClick)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = if (selected) 1f else 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = if (selected) Color.White else MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun GoalStep(s: OnboardingState, vm: OnboardingViewModel) {
    Title("Qual é o seu objetivo agora?", "O plano muda conforme o objetivo: repetições, descanso e quanto HIIT entra na semana.")
    Goal.entries.forEach { g ->
        OptionCard(
            g.label, g.description,
            when (g) {
                Goal.EMAGRECER -> Icons.Rounded.TrendingDown
                Goal.MASSA -> Icons.Rounded.TrendingUp
                Goal.CONDICIONAMENTO -> Icons.Rounded.Bolt
            },
            s.profile.goal == g,
        ) { vm.update { it.copy(goal = g) } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BodyStep(s: OnboardingState, vm: OnboardingViewModel) {
    val p = s.profile
    Title("Sobre você", "Usado para o IMC e a estimativa de gasto calórico. É informativo, não substitui orientação profissional.")
    Text("Sexo", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Sex.entries.forEach { x -> SelectChip(x.label, p.sex == x, { vm.update { it.copy(sex = x) } }) }
    }
    Spacer(Modifier.height(16.dp))
    Stepper(
        "Idade", p.age?.toString() ?: "—",
        { vm.update { it.copy(age = ((it.age ?: 30) - 1).coerceAtLeast(14)) } },
        { vm.update { it.copy(age = ((it.age ?: 30) + 1).coerceAtMost(90)) } },
        onEdit = { v -> vm.update { it.copy(age = v.toDoubleOrNull()?.toInt()) } },
        modifier = Modifier.fillMaxWidth(),
        big = true,
    )
    Spacer(Modifier.height(10.dp))
    Stepper(
        "Altura (cm)", p.heightCm?.toString() ?: "—",
        { vm.update { it.copy(heightCm = ((it.heightCm ?: 170) - 1).coerceAtLeast(120)) } },
        { vm.update { it.copy(heightCm = ((it.heightCm ?: 170) + 1).coerceAtMost(230)) } },
        onEdit = { v -> vm.update { it.copy(heightCm = v.toDoubleOrNull()?.toInt()) } },
        modifier = Modifier.fillMaxWidth(),
        big = true,
    )
    Spacer(Modifier.height(10.dp))
    Stepper(
        "Peso (kg)", formatKg(p.weightKg),
        { vm.update { it.copy(weightKg = ((it.weightKg ?: 80.0) - 0.5).coerceAtLeast(35.0)) } },
        { vm.update { it.copy(weightKg = ((it.weightKg ?: 80.0) + 0.5).coerceAtMost(250.0)) } },
        onEdit = { v -> vm.update { it.copy(weightKg = v.toDoubleOrNull()) } },
        keyboardType = KeyboardType.Decimal,
        modifier = Modifier.fillMaxWidth(),
        big = true,
    )
}

@Composable
private fun ExperienceStep(s: OnboardingState, vm: OnboardingViewModel) {
    Title("Qual é a sua experiência?", "Define a escolha dos exercícios, o número de séries e o descanso.")
    Experience.entries.forEach { e ->
        OptionCard(e.label, e.description, Icons.Rounded.FitnessCenter, s.profile.experience == e) {
            vm.update { it.copy(experience = e) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaceStep(s: OnboardingState, vm: OnboardingViewModel) {
    Title("Onde você vai treinar?", "Com \"Os dois\", força fica na academia e HIIT/circuito em casa.")
    TrainPlace.entries.forEach { p ->
        OptionCard(
            p.label,
            when (p) {
                TrainPlace.CASA -> "Só com o que tenho em casa"
                TrainPlace.ACADEMIA -> "Máquinas, barras e halteres"
                TrainPlace.AMBOS -> "Academia em alguns dias, casa nos outros"
            },
            when (p) {
                TrainPlace.CASA -> Icons.Rounded.Home
                TrainPlace.ACADEMIA -> Icons.Rounded.FitnessCenter
                TrainPlace.AMBOS -> Icons.Rounded.SwapHoriz
            },
            s.profile.place == p,
        ) { vm.update { it.copy(place = p) } }
    }
    if (s.profile.place != TrainPlace.ACADEMIA) {
        Text(
            "O que você tem em casa?",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectChip("Nada, só o corpo", s.homeEquipment == setOf("nenhum"), { vm.setEquipment(setOf("nenhum")) })
            Equipment.entries.filter { it.homeFriendly && it != Equipment.NENHUM }.forEach { e ->
                SelectChip(e.label, e.code in s.homeEquipment, { vm.setEquipment(s.homeEquipment.toggle(e.code) + "nenhum") })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineStep(s: OnboardingState, vm: OnboardingViewModel) {
    val p = s.profile
    Title("Sua rotina", "Seja realista: constância vale mais que intensidade.")
    Text("Quantos dias por semana?", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..7).forEach { d -> SelectChip("$d", p.daysPerWeek == d, { vm.setDays(d) }) }
    }
    Spacer(Modifier.height(18.dp))
    Text("Quais dias?", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..7).forEach { d ->
            SelectChip(WEEKDAY_SHORT[d - 1], d in p.weekdays, { vm.toggleWeekday(d) })
        }
    }
    if (p.weekdays.size != p.daysPerWeek) {
        Text(
            "Escolha ${p.daysPerWeek} dia${if (p.daysPerWeek > 1) "s" else ""} (marcados: ${p.weekdays.size}).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
    Spacer(Modifier.height(18.dp))
    Text("Tempo por treino", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(20, 30, 45, 60, 75).forEach { m ->
            SelectChip(formatMinutes(m), p.minutes == m, { vm.update { it.copy(minutes = m) } })
        }
    }
}

@Composable
private fun SummaryStep(s: OnboardingState, vm: OnboardingViewModel) {
    val p = s.profile
    Title("Seu plano", "${p.goal.label} · ${p.daysPerWeek}x por semana · ${formatMinutes(p.minutes)}")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        p.bmi?.let { bmi ->
            InfoTile("IMC", String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f", bmi), bmiLabel(bmi), Modifier.weight(1f))
        }
        p.tdee?.let { InfoTile("Gasto diário", "$it kcal", "estimativa", Modifier.weight(1f)) }
    }
    p.suggestedKcal?.let { kcal ->
        Text(
            when (p.goal) {
                Goal.EMAGRECER -> "Para perder cerca de 0,5 kg por semana, algo perto de $kcal kcal por dia."
                Goal.MASSA -> "Para ganhar massa com pouca gordura, algo perto de $kcal kcal por dia."
                Goal.CONDICIONAMENTO -> "Para manter o peso, algo perto de $kcal kcal por dia."
            } + " Valores estimados (Mifflin-St Jeor); é só referência.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
    Spacer(Modifier.height(18.dp))
    val plan = s.plan
    if (plan == null) {
        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    plan.workouts.zip(plan.weekdays).forEach { (w, d) ->
        Row(
            Modifier
                .padding(bottom = 10.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.width(56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(WEEKDAY_SHORT[d - 1].uppercase(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f)) {
                Text(w.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    "${if (w.place == "casa") "Casa" else "Academia"} · ${w.items.size} exercícios · ~${formatMinutes(w.minutes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    w.items.take(4).joinToString(" · ") { it.name } + if (w.items.size > 4) "…" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            Icon(
                when (w.type.name) {
                    "HIIT" -> templateIcon("bolt")
                    "MOBILITY" -> templateIcon("yoga")
                    "CIRCUIT" -> Icons.Rounded.LocalFireDepartment
                    else -> Icons.Rounded.FitnessCenter
                },
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (s.hasGenerated) {
        Text(
            "Seus treinos de um plano gerado antes serão substituídos. Treinos que você montou não mudam.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InfoTile(label: String, value: String, hint: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(14.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = NumberStyle.copy(fontSize = MaterialTheme.typography.headlineSmall.fontSize))
        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

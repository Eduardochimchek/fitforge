package app.fitforge.ui.screens.session

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.fitforge.domain.model.Category
import app.fitforge.domain.model.Step
import app.fitforge.domain.model.StepKind
import app.fitforge.session.ActiveSession
import app.fitforge.session.TimerKind
import app.fitforge.ui.components.ExerciseImage
import app.fitforge.ui.components.ProgressRing
import app.fitforge.ui.components.RoundButton
import app.fitforge.ui.components.Stepper
import app.fitforge.ui.components.Tag
import app.fitforge.ui.components.bounceClick
import app.fitforge.ui.components.formatClock
import app.fitforge.ui.components.formatKg
import app.fitforge.ui.components.formatSetShort
import app.fitforge.ui.theme.NumberStyle
import app.fitforge.ui.theme.Sky
import kotlinx.coroutines.delay
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import app.fitforge.session.SessionEvent
import app.fitforge.ui.components.Confetti
import app.fitforge.ui.theme.Ember
import app.fitforge.ui.theme.Lime
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle

@Composable
fun SessionScreen(
    onFinished: (Long) -> Unit,
    onClose: () -> Unit,
    vm: SessionViewModel = hiltViewModel(),
) {
    val session by vm.session.collectAsStateWithLifecycle()
    val restored by vm.restored.collectAsStateWithLifecycle()
    val drafts by vm.drafts.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showExit by rememberSaveable { mutableStateOf(false) }
    var showList by rememberSaveable { mutableStateOf(false) }
    var showSound by rememberSaveable { mutableStateOf(false) }
    var swapItem by rememberSaveable { mutableStateOf<Int?>(null) }
    var bannerClosed by rememberSaveable { mutableStateOf(false) }
    val message by vm.message.collectAsStateWithLifecycle()
    LaunchedEffect(message) {
        if (message != null) {
            delay(5000)
            vm.clearMessage()
        }
    }

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                now = System.currentTimeMillis()
                vm.tick()
                delay(200)
            }
        }
    }

    var record by remember { mutableStateOf<SessionEvent.Record?>(null) }
    val hapticRecord = LocalHapticFeedback.current
    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            if (e is SessionEvent.Record) {
                record = e
                hapticRecord.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }
    }
    LaunchedEffect(record) {
        if (record != null) {
            delay(4000)
            record = null
        }
    }

    val s = session
    if (s == null) {
        LaunchedEffect(restored) { if (restored) onClose() }
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }

    BackHandler { showExit = true }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            TopBar(
                s, now,
                onClose = { showExit = true },
                onList = { showList = true },
                onSound = { showSound = true },
                soundOn = settings.sound,
                onNoEquipment = { vm.noEquipment(s) },
            )
            if (!bannerClosed && s.done.isEmpty() && s.plan.place == "casa" && vm.hasEquipmentPending(s)) {
                NoEquipmentBanner(onSwap = { vm.noEquipment(s); bannerClosed = true }, onClose = { bannerClosed = true })
            }
            if (s.timedMode) {
                IntervalBody(s, now, vm, onSwap = { swapItem = it })
            } else {
                SetBody(s, now, drafts, vm, onFinish = { vm.finish(onFinished) }, onSwap = { swapItem = it })
            }
        }

        val t = s.timer
        AnimatedVisibility(
            visible = t?.kind == TimerKind.REST,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            if (t != null) RestOverlay(s, t.remainingMs(now), t.totalSec, vm)
        }

        AnimatedVisibility(
            visible = message != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Text(
                message.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(16.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.inverseSurface)
                    .padding(16.dp),
            )
        }
        AnimatedVisibility(
            visible = record != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            record?.let { RecordBanner(it) }
        }
        record?.let {
            Confetti(
                colors = listOf(Ember, Lime, Sky, Color(0xFFFFD166)),
                modifier = Modifier.fillMaxSize(),
                count = 70,
                durationSec = 3f,
                key = it,
            )
        }
    }

    if (showExit) {
        ExitDialog(
            allDone = s.allDone,
            anyDone = s.done.isNotEmpty(),
            onContinue = { showExit = false },
            onFinish = { showExit = false; vm.finish(onFinished) },
            onDiscard = { showExit = false; vm.discard(onClose) },
            onLeave = { showExit = false; onClose() },
        )
    }
    swapItem?.let { idx ->
        SwapSheet(s, idx, vm, onDismiss = { swapItem = null })
    }
    if (showList) StepsSheet(s, onDismiss = { showList = false }, onGo = { vm.goTo(it); showList = false }, onUndo = vm::undo)
    if (showSound) SoundSheet(settings.sound, settings.vibration, settings.countdownBeeps, vm, onDismiss = { showSound = false })
}

@Composable
private fun TopBar(
    s: ActiveSession,
    now: Long,
    onClose: () -> Unit,
    onList: () -> Unit,
    onSound: () -> Unit,
    soundOn: Boolean,
    onNoEquipment: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val doneCount = s.done.size
    val total = s.countableSteps.coerceAtLeast(1)
    val progress by animateFloatAsState(doneCount / total.toFloat(), tween(500), label = "p")
    Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Sair") }
            Column(Modifier.weight(1f)) {
                Text(s.plan.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Timer, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        formatClock((now - s.startedAt) / 1000) + "  ·  $doneCount/$total",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onSound) { Icon(if (soundOn) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff, "Som") }
            IconButton(onClick = onList) { Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, "Lista de séries") }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Mais opções") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Sem equipamento hoje") },
                        leadingIcon = { Icon(Icons.Rounded.SwapHoriz, null) },
                        onClick = { menu = false; onNoEquipment() },
                    )
                }
            }
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

@Composable
private fun SetBody(
    s: ActiveSession,
    now: Long,
    drafts: Map<Int, app.fitforge.session.SetResult>,
    vm: SessionViewModel,
    onFinish: () -> Unit,
    onSwap: (Int) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    if (s.allDone) {
        AllDone(s, onFinish)
        return
    }
    val step = s.current ?: return
    AnimatedContent(
        targetState = step.index,
        transitionSpec = {
            val fwd = targetState > initialState
            (slideInHorizontally { if (fwd) it / 3 else -it / 3 } + fadeIn()) togetherWith
                (slideOutHorizontally { if (fwd) -it / 3 else it / 3 } + fadeOut())
        },
        label = "step",
        modifier = Modifier.fillMaxSize(),
    ) { idx ->
        val st = s.steps.getOrNull(idx) ?: return@AnimatedContent
        val item = s.plan.items[st.itemIndex]
        val ex = s.exerciseOf(st)
        val draft = drafts[st.index] ?: s.prefill(st)
        val prev = s.previousFor(st)
        val doneHere = s.done[st.index]
        val workTimer = s.timer?.takeIf { it.kind == TimerKind.WORK }
        val grouped = item.groupKey != null && s.plan.items.count { it.groupKey == item.groupKey } > 1

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(10.dp))
            val cfg = LocalConfiguration.current
            val imgHeight = minOf((cfg.screenWidthDp - 40) / 1.35f, cfg.screenHeightDp * 0.42f).dp
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(imgHeight)
                    .clip(RoundedCornerShape(28.dp)),
                contentAlignment = Alignment.Center,
            ) {
                ExerciseImage(
                    images = ex?.images.orEmpty(),
                    category = ex?.category ?: Category.MUSCULACAO,
                    pictogram = ex?.pictogram,
                    iconSize = 64.dp,
                    modifier = Modifier.fillMaxSize(),
                )
                if (workTimer != null) {
                    val rem = workTimer.remainingMs(now)
                    Box(
                        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        ProgressRing(rem / (workTimer.totalSec * 1000f), MaterialTheme.colorScheme.primary, Modifier.size(170.dp))
                        Text(formatClock((rem + 999) / 1000), style = NumberStyle.copy(fontSize = 48.sp), color = Color.White)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "SÉRIE ${st.setIndex + 1} DE ${st.totalSets}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                if (grouped) Tag("Bi-set", icon = Icons.Rounded.Link, color = MaterialTheme.colorScheme.tertiary, filled = true)
                if (doneHere != null) {
                    Spacer(Modifier.width(6.dp))
                    Tag("Feita", icon = Icons.Rounded.Check, color = MaterialTheme.colorScheme.secondary, filled = true)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(item.name, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                IconButton(onClick = { onSwap(st.itemIndex) }) { Icon(Icons.Rounded.SwapHoriz, "Trocar exercício", tint = MaterialTheme.colorScheme.primary) }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Tag("Meta: " + formatSetShort(item.reps, item.weightKg, item.durationSec))
                if (prev != null) {
                    Tag(
                        "Anterior: " + formatSetShort(prev.reps, prev.weightKg, prev.durationSec),
                        icon = Icons.Rounded.History,
                        color = MaterialTheme.colorScheme.tertiary,
                        filled = true,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))

            val timeBased = item.durationSec != null
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (timeBased) {
                    Stepper(
                        "Tempo (s)", "${draft.durationSec ?: item.durationSec}",
                        onMinus = { vm.editDraft(s, st) { it.copy(durationSec = ((it.durationSec ?: 0) - 5).coerceAtLeast(5)) } },
                        onPlus = { vm.editDraft(s, st) { it.copy(durationSec = (it.durationSec ?: 0) + 5) } },
                        modifier = Modifier.weight(1f),
                        big = true,
                    )
                } else {
                    Stepper(
                        "Repetições", draft.reps?.toString() ?: "—",
                        onMinus = { vm.editDraft(s, st) { it.copy(reps = ((it.reps ?: 0) - 1).coerceAtLeast(0)) } },
                        onPlus = { vm.editDraft(s, st) { it.copy(reps = (it.reps ?: 0) + 1) } },
                        onEdit = { v -> vm.editDraft(s, st) { it.copy(reps = v.toDoubleOrNull()?.toInt()) } },
                        modifier = Modifier.weight(1f),
                        big = true,
                    )
                }
                Stepper(
                    "Carga (kg)", formatKg(draft.weightKg),
                    onMinus = { vm.editDraft(s, st) { it.copy(weightKg = ((it.weightKg ?: 0.0) - 2.5).coerceAtLeast(0.0).takeIf { w -> w > 0 }) } },
                    onPlus = { vm.editDraft(s, st) { it.copy(weightKg = (it.weightKg ?: 0.0) + 2.5) } },
                    onEdit = { v -> vm.editDraft(s, st) { it.copy(weightKg = v.toDoubleOrNull()) } },
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                    big = true,
                )
            }
            Spacer(Modifier.height(18.dp))

            if (timeBased && workTimer == null && doneHere == null) {
                BigButton("Iniciar ${draft.durationSec ?: item.durationSec}s", Icons.Rounded.PlayArrow) {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    vm.editDraft(s, st) { it }
                    vm.startWork()
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { vm.complete(s, st) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Já fiz, só registrar")
                }
            } else if (workTimer != null) {
                BigButton("Terminei antes", Icons.Rounded.Check) { vm.skipTimer() }
                TextButton(onClick = vm::cancelWork, modifier = Modifier.fillMaxWidth()) { Text("Cancelar timer") }
            } else {
                BigButton(if (doneHere != null) "Atualizar série" else "Concluir série", Icons.Rounded.Check) {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    vm.complete(s, st)
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { vm.previous(s) }, enabled = s.cursor > 0) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, Modifier.size(18.dp))
                    Text(" Anterior")
                }
                TextButton(onClick = { vm.next(s) }) {
                    Text("Pular ")
                    Icon(Icons.Rounded.SkipNext, null, Modifier.size(18.dp))
                }
            }
            s.nextSetStep(st.index)?.let { n ->
                NextUp(s, n)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun NextUp(s: ActiveSession, n: Step) {
    val item = s.plan.items[n.itemIndex]
    val ex = s.exerciseOf(n)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExerciseImage(
            images = ex?.images.orEmpty(),
            category = ex?.category ?: Category.MUSCULACAO,
            pictogram = ex?.pictogram,
            animate = false,
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("A seguir", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            if (n.kind == StepKind.SET) "série ${n.setIndex + 1}/${n.totalSets}" else "volta ${n.round + 1}/${n.totalRounds}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BigButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color = MaterialTheme.colorScheme.primary, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = color),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth().height(62.dp),
    ) {
        Icon(icon, null)
        Spacer(Modifier.width(8.dp))
        Text(text, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun RestOverlay(s: ActiveSession, remainingMs: Long, totalSec: Int, vm: SessionViewModel) {
    val next = s.current
    val nextItem = next?.let { s.plan.items[it.itemIndex] }
    val ex = next?.let { s.exerciseOf(it) }
    val progress = remainingMs / (totalSec * 1000f)
    val ringColor by animateColorAsState(
        if (remainingMs <= 3000) MaterialTheme.colorScheme.secondary else Sky,
        label = "ring",
    )
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("DESCANSO", style = MaterialTheme.typography.titleMedium, color = Sky, modifier = Modifier.padding(top = 16.dp))
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(270.dp), contentAlignment = Alignment.Center) {
            ProgressRing(progress, ringColor, Modifier.fillMaxSize(), stroke = 16.dp)
            Text(formatClock((remainingMs + 999) / 1000), style = NumberStyle.copy(fontSize = 76.sp))
        }
        Spacer(Modifier.height(28.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            PillButton("−15s") { vm.adjust(-15) }
            PillButton("+15s") { vm.adjust(15) }
        }
        Spacer(Modifier.weight(1f))
        if (nextItem != null && next != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ExerciseImage(
                    images = ex?.images.orEmpty(),
                    category = ex?.category ?: Category.MUSCULACAO,
                    pictogram = ex?.pictogram,
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Próximo · série ${next.setIndex + 1} de ${next.totalSets}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(nextItem.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val pf = s.prefill(next)
                    Text(formatSetShort(pf.reps, pf.weightKg, pf.durationSec), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        BigButton("Pular descanso", Icons.Rounded.SkipNext, color = Sky) { vm.skipTimer() }
    }
}

@Composable
private fun PillButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .bounceClick(onClick = onClick)
            .padding(horizontal = 26.dp, vertical = 14.dp),
    ) { Text(text, style = MaterialTheme.typography.titleMedium) }
}

@Composable
private fun IntervalBody(s: ActiveSession, now: Long, vm: SessionViewModel, onSwap: (Int) -> Unit) {
    val step = s.current
    val t = s.timer
    if (step == null || t == null) {
        AllDone(s) { vm.finish { } }
        return
    }
    val work = step.kind == StepKind.WORK
    val color = when (step.kind) {
        StepKind.WORK -> MaterialTheme.colorScheme.primary
        StepKind.REST -> Sky
        else -> MaterialTheme.colorScheme.secondary
    }
    val item = s.plan.items.getOrNull(step.itemIndex)
    val ex = s.exerciseOf(step)
    val rem = t.remainingMs(now)
    val label = when (step.kind) {
        StepKind.WORK -> if (s.plan.workoutMode == app.fitforge.domain.model.WorkoutMode.EMOM) "FAÇA ${item?.reps ?: ""} REPS" else "ESFORÇO"
        StepKind.REST -> "PAUSA"
        else -> "PREPARE-SE"
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(12.dp))
        AnimatedContent(targetState = label, label = "lbl", transitionSpec = { scaleIn() + fadeIn() togetherWith fadeOut() }) {
            Text(it, style = MaterialTheme.typography.headlineSmall, color = color, fontWeight = FontWeight.ExtraBold)
        }
        Text(
            "Volta ${step.round + 1} de ${step.totalRounds}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))
        Box(Modifier.size(250.dp), contentAlignment = Alignment.Center) {
            ProgressRing(rem / (t.totalSec * 1000f), color, Modifier.fillMaxSize(), stroke = 16.dp)
            Text(formatClock((rem + 999) / 1000), style = NumberStyle.copy(fontSize = 72.sp))
        }
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExerciseImage(
                images = ex?.images.orEmpty(),
                category = ex?.category ?: Category.HIIT,
                pictogram = ex?.pictogram,
                modifier = Modifier.size(120.dp).clip(RoundedCornerShape(18.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (work) "Agora" else "Próximo", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(item?.name ?: "Esforço", style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (item != null && ex != null) {
                IconButton(onClick = { onSwap(step.itemIndex) }) { Icon(Icons.Rounded.SwapHoriz, "Trocar exercício", tint = MaterialTheme.colorScheme.primary) }
            }
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            PillButton("−15s") { vm.adjust(-15) }
            RoundButton(
                if (t.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                if (t.paused) "Continuar" else "Pausar",
                vm::togglePause,
                size = 76.dp,
                container = color,
                tint = Color.White,
            )
            PillButton("+15s") { vm.adjust(15) }
        }
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = vm::skipTimer) {
            Text("Pular fase ")
            Icon(Icons.Rounded.SkipNext, null, Modifier.size(18.dp))
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun AllDone(s: ActiveSession, onFinish: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(110.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.EmojiEvents, null, Modifier.size(58.dp), tint = MaterialTheme.colorScheme.secondary)
        }
        Spacer(Modifier.height(16.dp))
        Text("Tudo feito!", style = MaterialTheme.typography.headlineMedium)
        Text(
            "${s.done.size} séries concluídas. Salve o treino para registrar no histórico.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        BigButton("Finalizar treino", Icons.Rounded.CheckCircle, color = MaterialTheme.colorScheme.primary, onClick = onFinish)
    }
}

@Composable
private fun ExitDialog(
    allDone: Boolean,
    anyDone: Boolean,
    onContinue: () -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit,
    onLeave: () -> Unit,
) {
    var confirmDiscard by remember { mutableStateOf(false) }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = onContinue,
            title = { Text("Descartar o treino?") },
            text = { Text("As séries registradas nesta sessão serão apagadas.") },
            confirmButton = { TextButton(onClick = onDiscard) { Text("Descartar") } },
            dismissButton = { TextButton(onClick = onContinue) { Text("Voltar") } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onContinue,
        title = { Text(if (allDone) "Finalizar treino?" else "Sair do treino?") },
        text = {
            Text(
                when {
                    allDone -> "Tudo concluído. Bora salvar?"
                    anyDone -> "Dá para salvar como treino parcial ou sair e continuar depois. A sessão fica guardada."
                    else -> "Nenhuma série registrada ainda."
                },
            )
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (anyDone) TextButton(onClick = onFinish) { Text(if (allDone) "Salvar treino" else "Salvar como parcial") }
                TextButton(onClick = onContinue) { Text("Continuar treinando") }
                TextButton(onClick = onLeave) { Text("Sair e continuar depois") }
                TextButton(onClick = { confirmDiscard = true }) {
                    Text("Descartar", color = MaterialTheme.colorScheme.error)
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StepsSheet(s: ActiveSession, onDismiss: () -> Unit, onGo: (Int) -> Unit, onUndo: (Int) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)) {
        Text("Séries", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp))
        LazyColumn(Modifier.heightIn(max = 560.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
            val visible = s.steps.filter { it.kind == StepKind.SET || it.kind == StepKind.WORK }
            items(visible, key = { it.index }) { st ->
                val item = s.plan.items[st.itemIndex]
                val r = s.done[st.index]
                val current = st.index == s.cursor
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(if (current) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent)
                        .bounceClick(enabled = !s.timedMode, pressedScale = 0.99f) { onGo(st.index) }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(if (r != null) MaterialTheme.colorScheme.secondary else Color.Transparent)
                            .border(1.5.dp, if (r != null) Color.Transparent else MaterialTheme.colorScheme.outline, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (r != null) Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSecondary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            (if (st.kind == StepKind.SET) "Série ${st.setIndex + 1}/${st.totalSets}" else "Volta ${st.round + 1}/${st.totalRounds}") +
                                (r?.let { " · " + formatSetShort(it.reps, it.weightKg, it.durationSec) } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (r != null && !s.timedMode) {
                        IconButton(onClick = { onUndo(st.index) }) { Icon(Icons.Rounded.Undo, "Desfazer") }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SoundSheet(sound: Boolean, vibration: Boolean, countdown: Boolean, vm: SessionViewModel, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text("Alertas do timer", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            ToggleRow("Som", "Bipe no fim do descanso (sai no fone se estiver conectado)", sound, vm::setSound)
            ToggleRow("Vibração", "Vibra no fim do descanso", vibration, vm::setVibration)
            ToggleRow("Contagem 3-2-1", "Bipes curtos nos últimos 3 segundos", countdown, vm::setCountdown)
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun RecordBanner(r: SessionEvent.Record) {
    val trophy = remember(r) { Animatable(0.4f) }
    LaunchedEffect(r) { trophy.animateTo(1f, spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessLow)) }
    Row(
        Modifier
            .statusBarsPadding()
            .padding(16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFFFFB020), Ember)))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Rounded.EmojiEvents,
            null,
            tint = Color.White,
            modifier = Modifier.size(44.dp).graphicsLayer { scaleX = trophy.value; scaleY = trophy.value; rotationZ = (1f - trophy.value) * 60f },
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("NOVO RECORDE!", style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
            Text(r.exercise, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${r.record.kind.label}: ${r.record.value}", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
        }
    }
}

@Composable
private fun NoEquipmentBanner(onSwap: () -> Unit, onClose: () -> Unit) {
    Row(
        Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Sem equipamento hoje?", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(
                "Troco os exercícios com halter, elástico ou barra por versões com o peso do corpo, só nesta sessão.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        TextButton(onClick = onSwap) { Text("Trocar") }
        IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Fechar", tint = MaterialTheme.colorScheme.onSecondaryContainer) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwapSheet(s: ActiveSession, itemIndex: Int, vm: SessionViewModel, onDismiss: () -> Unit) {
    val item = s.plan.items.getOrNull(itemIndex) ?: return
    val settings by vm.settings.collectAsStateWithLifecycle()
    val all by vm.allExercises.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(0) }
    val options = remember(item.exerciseId, all) { vm.alternatives(s, itemIndex) }
    val home = settings.homeEquipment + app.fitforge.domain.plan.Alternatives.NO_EQUIPMENT
    val shown = when (filter) {
        1 -> options.filter { !app.fitforge.domain.plan.Alternatives.needsEquipment(it) }
        2 -> options.filter { it.equipment.code in home }
        else -> options
    }.take(40)
    val doneHere = s.steps.count { it.itemIndex == itemIndex && it.index in s.done }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text("Trocar ${item.name}", style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                if (doneHere > 0) "As $doneHere séries já feitas continuam registradas como ${item.name}. Vale só para esta sessão."
                else "Vale só para esta sessão; o treino salvo não muda.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 12.dp)) {
                app.fitforge.ui.components.SelectChip("Todos", filter == 0, { filter = 0 })
                app.fitforge.ui.components.SelectChip("Sem equipamento", filter == 1, { filter = 1 })
                app.fitforge.ui.components.SelectChip("Tenho em casa", filter == 2, { filter = 2 })
            }
        }
        LazyColumn(Modifier.heightIn(max = 520.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
            if (shown.isEmpty()) {
                item {
                    Text(
                        "Nenhuma alternativa com esse filtro.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
            items(shown, key = { it.id }) { e ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .bounceClick(pressedScale = 0.98f) {
                            vm.swap(s, itemIndex, e.id)
                            onDismiss()
                        }
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ExerciseImage(
                        images = e.images,
                        category = e.category,
                        pictogram = e.pictogram,
                        animate = false,
                        iconSize = 18.dp,
                        modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(e.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            e.equipment.label + " · " + e.level.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!app.fitforge.domain.plan.Alternatives.needsEquipment(e)) {
                        Tag("sem equip.", color = MaterialTheme.colorScheme.secondary, filled = true)
                    }
                }
            }
        }
    }
}

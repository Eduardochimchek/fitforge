package app.fitforge.ui.screens.setup

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect

data class Reliability(
    val notifications: Boolean,
    val battery: Boolean,
    val background: Boolean,
) {
    val okCount: Int get() = listOf(notifications, battery, background).count { it }
    val allOk: Boolean get() = okCount == 3
}

fun readReliability(context: Context): Reliability {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val battery = pm.isIgnoringBatteryOptimizations(context.packageName)
    val restricted = Build.VERSION.SDK_INT >= 28 && am.isBackgroundRestricted
    return Reliability(
        notifications = NotificationManagerCompat.from(context).areNotificationsEnabled(),
        battery = battery,
        background = battery && !restricted,
    )
}

class SessionGate {
    var needsSetup: () -> Boolean = { false }
    var openSetup: () -> Unit = {}
    var pending: (() -> Unit)? = null

    fun run(start: () -> Unit) {
        if (needsSetup()) {
            pending = start
            openSetup()
        } else {
            start()
        }
    }

    fun consume(): (() -> Unit)? = pending.also { pending = null }
}

val LocalSessionGate = staticCompositionLocalOf { SessionGate() }

@Composable
fun rememberSessionGate(): (() -> Unit) -> Unit {
    val gate = LocalSessionGate.current
    return remember(gate) { { start -> gate.run(start) } }
}

private val isSamsung: Boolean = Build.MANUFACTURER.equals("samsung", ignoreCase = true)

@Composable
fun TimerSetupScreen(
    fromSession: Boolean,
    onBack: () -> Unit,
    onContinue: () -> Unit,
) {
    val context = LocalContext.current
    var status by remember { mutableStateOf(readReliability(context)) }
    LifecycleResumeEffect(Unit) {
        status = readReliability(context)
        onPauseOrDispose { }
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        status = readReliability(context)
        if (!granted) context.openSafely(notificationSettings(context))
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        if (!fromSession) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Voltar") }
        } else {
            Spacer(Modifier.height(24.dp))
        }
        Box(
            Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Schedule, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp)) }
        Spacer(Modifier.height(14.dp))
        Text("Deixar o timer confiável", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Para o descanso apitar e vibrar mesmo com a tela bloqueada, o Android precisa liberar estes três itens.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "${status.okCount} de 3 ok",
            style = MaterialTheme.typography.labelLarge,
            color = if (status.allOk) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
        )

        Item(
            icon = Icons.Rounded.NotificationsActive,
            title = "Notificações",
            text = "Mostra o timer na tela bloqueada e avisa quando o descanso acaba.",
            ok = status.notifications,
            action = "Permitir",
        ) {
            if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else context.openSafely(notificationSettings(context))
        }
        Item(
            icon = Icons.Rounded.BatteryChargingFull,
            title = "Sem otimização de bateria",
            text = "Impede o Android de pausar o timer para economizar bateria.",
            ok = status.battery,
            action = "Liberar",
        ) {
            context.openSafely(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:${context.packageName}".toUri()),
                fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            )
        }
        Item(
            icon = Icons.Rounded.Bedtime,
            title = if (isSamsung) "Fora de \"apps em suspensão\"" else "Uso em segundo plano liberado",
            text = if (isSamsung) {
                "Em Bateria do app, escolha \"Sem restrições\"; isso tira o FitForge dos apps em suspensão."
            } else {
                "Em Bateria do app, escolha \"Sem restrições\"."
            },
            ok = status.background,
            action = "Abrir bateria do app",
        ) {
            context.openSafely(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()),
            )
        }
        if (isSamsung) {
            Text(
                "O Android não informa a lista de suspensão da Samsung; o item fica ok quando a bateria do app está sem restrições.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        Spacer(Modifier.height(24.dp))
        if (fromSession) {
            Button(
                onClick = onContinue,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Icon(Icons.Rounded.PlayArrow, null)
                Text(if (status.allOk) " Começar treino" else " Começar assim mesmo", fontWeight = FontWeight.Bold)
            }
            Text(
                "Dá para rever isso depois em Perfil.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp).align(Alignment.CenterHorizontally),
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Item(
    icon: ImageVector,
    title: String,
    text: String,
    ok: Boolean,
    action: String,
    onAction: () -> Unit,
) {
    val badge by animateColorAsState(
        if (ok) MaterialTheme.colorScheme.secondary else Color(0xFFFFB020),
        label = "badge",
    )
    Column(
        Modifier
            .padding(top = 14.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(badge.copy(alpha = 0.18f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (ok) Icon(Icons.Rounded.CheckCircle, null, tint = badge, modifier = Modifier.size(14.dp))
                Text(if (ok) "ok" else "pendente", style = MaterialTheme.typography.labelMedium, color = badge)
            }
        }
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (!ok) {
            FilledTonalButton(onClick = onAction, modifier = Modifier.padding(top = 10.dp)) { Text(action) }
        } else {
            TextButton(onClick = onAction, modifier = Modifier.padding(top = 2.dp)) { Text("Abrir ajuste") }
        }
    }
}

private fun notificationSettings(context: Context): Intent =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

private fun Context.openSafely(intent: Intent, fallback: Intent? = null) {
    val ok = runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    if (!ok && fallback != null) runCatching { startActivity(fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

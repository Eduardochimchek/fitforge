package app.fitforge.session

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import app.fitforge.MainActivity
import app.fitforge.R
import app.fitforge.domain.model.StepKind
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class WorkoutService : LifecycleService() {
    @Inject lateinit var manager: ActiveSessionManager

    private var wakeLock: PowerManager.WakeLock? = null
    private var started = false

    override fun onCreate() {
        super.onCreate()
        createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_ADD -> manager.adjustTimer(15)
            ACTION_SKIP -> manager.skipTimer()
        }
        ServiceCompat.startForeground(
            this,
            NOTIF_ID,
            build(manager.state.value),
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
        )
        if (!started) {
            started = true
            lifecycleScope.launch {
                manager.events.collect { e ->
                    if (e !is SessionEvent.CountdownTick && e !is SessionEvent.Record && !isAppVisible()) postAlert(listOf(e))
                }
            }
            lifecycleScope.launch {
                manager.state.collectLatest { s ->
                    if (s == null) {
                        release()
                        stopSelf()
                        return@collectLatest
                    }
                    notify(build(s))
                    val t = s.timer
                    if (t == null || t.paused) {
                        release()
                        return@collectLatest
                    }
                    acquire(t.remainingMs(System.currentTimeMillis()) + 15_000)
                    while (isActive) {
                        val remaining = t.endsAt - System.currentTimeMillis()
                        delay(if (remaining > 4_000) remaining - 3_600 else 150)
                        val events = manager.tick()
                        if (events.any { it !is SessionEvent.CountdownTick }) break
                    }
                }
            }
        }
        return START_STICKY
    }

    private fun isAppVisible(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val km = getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
        return MainActivity.visible && pm.isInteractive && !km.isKeyguardLocked
    }

    private fun postAlert(events: List<SessionEvent>) {
        val s = manager.state.value ?: return
        val text = when {
            events.any { it is SessionEvent.Finished } -> "Treino concluído! Abra para salvar."
            events.any { it is SessionEvent.RestEnded } -> "Descanso acabou · " + describe(s)
            events.any { it is SessionEvent.WorkEnded } -> "Tempo! Série registrada."
            else -> describe(s)
        }
        val n = NotificationCompat.Builder(this, CHANNEL_ALERT)
            .setSmallIcon(R.drawable.ic_stat_flame)
            .setContentTitle(s.plan.name)
            .setContentText(text)
            .setContentIntent(openApp())
            .setAutoCancel(true)
            .setTimeoutAfter(20_000)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
        runCatching { getSystemService(NotificationManager::class.java).notify(ALERT_ID, n) }
    }

    private fun describe(s: ActiveSession): String {
        val step = s.current ?: return "Treino em andamento"
        val ex = s.plan.items.getOrNull(step.itemIndex)?.name ?: ""
        return when (step.kind) {
            StepKind.SET -> "$ex · série ${step.setIndex + 1}/${step.totalSets}"
            StepKind.WORK -> "$ex · volta ${step.round + 1}/${step.totalRounds}"
            StepKind.REST -> "Pausa · próximo: $ex"
            StepKind.PREP -> "Prepare-se · $ex"
        }
    }

    private fun build(s: ActiveSession?): Notification {
        val b = NotificationCompat.Builder(this, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_stat_flame)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openApp())
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (s == null) return b.setContentTitle("FitForge").setContentText("Treino em andamento").build()
        val t = s.timer
        b.setContentTitle(s.plan.name)
        if (t != null && !t.paused) {
            val label = when (t.kind) {
                TimerKind.REST -> "Descanso"
                TimerKind.WORK -> "Em execução"
                TimerKind.PHASE -> when (s.current?.kind) {
                    StepKind.WORK -> "Esforço"
                    StepKind.PREP -> "Prepare-se"
                    else -> "Pausa"
                }
            }
            val simple = t.kind == TimerKind.PHASE && s.current?.kind != StepKind.WORK
            b.setContentText(if (simple) describe(s) else "$label · ${describe(s)}")
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setWhen(t.endsAt)
                .setShowWhen(true)
            b.addAction(0, "+15s", serviceIntent(ACTION_ADD, 1))
            b.addAction(0, if (t.kind == TimerKind.REST) "Pular descanso" else "Pular", serviceIntent(ACTION_SKIP, 2))
        } else {
            b.setContentText(if (t?.paused == true) "Pausado · ${describe(s)}" else describe(s))
                .setUsesChronometer(true)
                .setWhen(s.startedAt)
                .setShowWhen(true)
        }
        return b.build()
    }

    private fun notify(n: Notification) {
        runCatching { getSystemService(NotificationManager::class.java).notify(NOTIF_ID, n) }
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        this, 0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(MainActivity.EXTRA_OPEN_SESSION, true),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun serviceIntent(action: String, code: Int): PendingIntent = PendingIntent.getService(
        this, code, Intent(this, WorkoutService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun acquire(timeoutMs: Long) {
        release()
        wakeLock = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FitForge:timer")
            .apply { acquire(timeoutMs.coerceIn(5_000, 20 * 60_000)) }
    }

    private fun release() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    override fun onDestroy() {
        release()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ONGOING = "treino_em_andamento"
        const val CHANNEL_ALERT = "treino_alerta"
        const val NOTIF_ID = 42
        const val ALERT_ID = 43
        const val ACTION_ADD = "app.fitforge.ADD15"
        const val ACTION_SKIP = "app.fitforge.SKIP"

        fun createChannels(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.deleteNotificationChannel("treino_ativo")
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ONGOING, "Treino em andamento", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Cronômetro e timer de descanso durante o treino"
                    setShowBadge(false)
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                },
            )
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ALERT, "Fim do descanso", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Aviso quando o descanso ou o intervalo acaba"
                    setSound(null, null)
                    enableVibration(false)
                },
            )
        }
    }
}

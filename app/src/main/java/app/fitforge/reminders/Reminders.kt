package app.fitforge.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.fitforge.MainActivity
import app.fitforge.R
import app.fitforge.data.db.SessionDao
import app.fitforge.data.db.WorkoutDao
import app.fitforge.data.prefs.UserPrefsRepository
import app.fitforge.di.ApplicationScope
import app.fitforge.domain.stats.Stats
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

fun nextReminder(now: LocalDateTime, minuteOfDay: Int, days: Set<Int>): LocalDateTime? {
    if (days.isEmpty()) return null
    val time = LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
    for (i in 0..7) {
        val d = now.toLocalDate().plusDays(i.toLong())
        val t = d.atTime(time)
        if (d.dayOfWeek.value in days && t.isAfter(now)) return t
    }
    return null
}

data class ReminderSettings(
    val enabled: Boolean = false,
    val minuteOfDay: Int = 18 * 60,
    val followPlan: Boolean = true,
    val days: Set<Int> = setOf(1, 2, 3, 4, 5),
)

@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: UserPrefsRepository,
    private val sessionDao: SessionDao,
    private val workoutDao: WorkoutDao,
) {
    suspend fun effectiveDays(s: ReminderSettings): Set<Int> {
        if (!s.followPlan) return s.days
        val plan = prefs.schedule.first().keys
        return plan.ifEmpty { s.days }
    }

    fun nextTrigger(now: LocalDateTime, minuteOfDay: Int, days: Set<Int>): LocalDateTime? = nextReminder(now, minuteOfDay, days)

    suspend fun reschedule() {
        val s = prefs.reminders.first()
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = pending()
        am.cancel(pi)
        if (!s.enabled) return
        val next = nextTrigger(LocalDateTime.now(), s.minuteOfDay, effectiveDays(s)) ?: return
        val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (android.os.Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        } else {
            am.setWindow(AlarmManager.RTC_WAKEUP, millis, 10 * 60_000L, pi)
        }
    }

    private fun pending(): PendingIntent = PendingIntent.getBroadcast(
        context, 7, Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    suspend fun fire(force: Boolean = false) {
        val s = prefs.reminders.first()
        if (!force && !s.enabled) return
        val today = LocalDate.now()
        val trainedToday = sessionDao.observeHistory().first().any { it.status != "pulado" && Stats.day(it.startedAt) == today }
        if (!force && trainedToday) return
        val plannedId = prefs.schedule.first()[today.dayOfWeek.value]
        val name = plannedId?.let { workoutDao.get(it)?.workout?.name }
        val (title, text) = when {
            name != null -> "Hoje tem $name" to "Bora manter a sequência? Toque para começar."
            else -> "Hora de treinar" to "Um treino rápido em casa já conta para a semana."
        }
        notify(title, text)
    }

    private fun notify(title: String, text: String) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Lembretes de treino", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Aviso nos dias e horários que você escolheu"
            },
        )
        val open = PendingIntent.getActivity(
            context, 8, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_flame)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIF_ID, n) }
    }

    companion object {
        const val CHANNEL = "lembretes"
        const val NOTIF_ID = 50
        const val ACTION_FIRE = "app.fitforge.REMINDER"
    }
}

@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: ReminderScheduler
    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        scope.launch {
            try {
                if (intent.action == ReminderScheduler.ACTION_FIRE) scheduler.fire()
                scheduler.reschedule()
            } finally {
                result.finish()
            }
        }
    }
}

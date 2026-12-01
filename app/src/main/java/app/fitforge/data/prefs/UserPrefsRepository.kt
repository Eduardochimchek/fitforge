package app.fitforge.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "prefs")

@kotlinx.serialization.Serializable
data class PrefValue(val key: String, val type: String, val value: String? = null, val values: List<String> = emptyList())

enum class ThemeMode(val label: String) { ESCURO("Escuro"), CLARO("Claro"), SISTEMA("Seguir o sistema") }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.ESCURO,
    val homeEquipment: Set<String> = setOf("nenhum"),
    val sound: Boolean = true,
    val vibration: Boolean = true,
    val countdownBeeps: Boolean = true,
    val timerSetupDone: Boolean = false,
    val weeklyGoal: Int = 3,
)

@Singleton
class UserPrefsRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private object Keys {
        val SEED_VERSION = intPreferencesKey("seed_version")
        val THEME = stringPreferencesKey("theme")
        val HOME_EQUIPMENT = stringSetPreferencesKey("home_equipment")
        val SOUND = booleanPreferencesKey("sound")
        val VIBRATION = booleanPreferencesKey("vibration")
        val COUNTDOWN = booleanPreferencesKey("countdown_beeps")
        val TIMER_SETUP = booleanPreferencesKey("timer_setup_done")
        val WEEKLY_GOAL = intPreferencesKey("weekly_goal")
        val GOAL_HISTORY = stringPreferencesKey("goal_history")
        val REM_ON = booleanPreferencesKey("reminders_enabled")
        val REM_TIME = intPreferencesKey("reminders_minute")
        val REM_FOLLOW = booleanPreferencesKey("reminders_follow_plan")
        val REM_DAYS = stringSetPreferencesKey("reminders_days")
        val PROFILE = stringPreferencesKey("profile")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val SCHEDULE = stringPreferencesKey("plan_schedule")
        val LAST_BACKUP = androidx.datastore.preferences.core.longPreferencesKey("last_backup_at")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            themeMode = p[Keys.THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.ESCURO,
            homeEquipment = p[Keys.HOME_EQUIPMENT] ?: setOf("nenhum"),
            sound = p[Keys.SOUND] ?: true,
            vibration = p[Keys.VIBRATION] ?: true,
            countdownBeeps = p[Keys.COUNTDOWN] ?: true,
            timerSetupDone = p[Keys.TIMER_SETUP] ?: false,
            weeklyGoal = p[Keys.WEEKLY_GOAL] ?: 3,
        )
    }

    suspend fun exportAll(): List<PrefValue> = context.dataStore.data.first().asMap().mapNotNull { (k, v) ->
        if (k.name == "seed_version") return@mapNotNull null
        when (v) {
            is Boolean -> PrefValue(k.name, "bool", v.toString())
            is Int -> PrefValue(k.name, "int", v.toString())
            is Long -> PrefValue(k.name, "long", v.toString())
            is Float -> PrefValue(k.name, "float", v.toString())
            is Double -> PrefValue(k.name, "double", v.toString())
            is String -> PrefValue(k.name, "string", v)
            is Set<*> -> PrefValue(k.name, "set", null, v.map { it.toString() })
            else -> null
        }
    }

    suspend fun importAll(values: List<PrefValue>) {
        context.dataStore.edit { p ->
            val seed = p[Keys.SEED_VERSION]
            p.clear()
            if (seed != null) p[Keys.SEED_VERSION] = seed
            values.forEach { v ->
                when (v.type) {
                    "bool" -> p[booleanPreferencesKey(v.key)] = v.value.toBoolean()
                    "int" -> v.value?.toIntOrNull()?.let { p[intPreferencesKey(v.key)] = it }
                    "long" -> v.value?.toLongOrNull()?.let { p[androidx.datastore.preferences.core.longPreferencesKey(v.key)] = it }
                    "float" -> v.value?.toFloatOrNull()?.let { p[androidx.datastore.preferences.core.floatPreferencesKey(v.key)] = it }
                    "double" -> v.value?.toDoubleOrNull()?.let { p[androidx.datastore.preferences.core.doublePreferencesKey(v.key)] = it }
                    "string" -> v.value?.let { p[stringPreferencesKey(v.key)] = it }
                    "set" -> p[stringSetPreferencesKey(v.key)] = v.values.toSet()
                }
            }
        }
    }

    suspend fun seedVersion(): Int = context.dataStore.data.first()[Keys.SEED_VERSION] ?: 0

    suspend fun setSeedVersion(v: Int) {
        context.dataStore.edit { it[Keys.SEED_VERSION] = v }
    }

    suspend fun setTheme(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME] = mode.name }
    }

    suspend fun setSound(v: Boolean) {
        context.dataStore.edit { it[Keys.SOUND] = v }
    }

    suspend fun setVibration(v: Boolean) {
        context.dataStore.edit { it[Keys.VIBRATION] = v }
    }

    suspend fun setCountdownBeeps(v: Boolean) {
        context.dataStore.edit { it[Keys.COUNTDOWN] = v }
    }

    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

    val profile: Flow<app.fitforge.domain.plan.UserProfile?> = context.dataStore.data.map { p ->
        p[Keys.PROFILE]?.let { runCatching { json.decodeFromString<app.fitforge.domain.plan.UserProfile>(it) }.getOrNull() }
    }

    val onboardingDone: Flow<Boolean> = context.dataStore.data.map { it[Keys.ONBOARDING_DONE] ?: false }

    val schedule: Flow<Map<Int, Long>> = context.dataStore.data.map { p ->
        p[Keys.SCHEDULE]?.let { runCatching { json.decodeFromString<Map<Int, Long>>(it) }.getOrNull() } ?: emptyMap()
    }

    suspend fun setProfile(profile: app.fitforge.domain.plan.UserProfile) {
        context.dataStore.edit { it[Keys.PROFILE] = json.encodeToString(profile) }
    }

    suspend fun setOnboardingDone() {
        context.dataStore.edit { it[Keys.ONBOARDING_DONE] = true }
    }

    suspend fun setSchedule(map: Map<Int, Long>) {
        context.dataStore.edit { it[Keys.SCHEDULE] = json.encodeToString(map) }
    }

    val lastBackupAt: Flow<Long?> = context.dataStore.data.map { it[Keys.LAST_BACKUP] }

    suspend fun setLastBackupAt(t: Long) {
        context.dataStore.edit { it[Keys.LAST_BACKUP] = t }
    }

    val reminders: Flow<app.fitforge.reminders.ReminderSettings> = context.dataStore.data.map { p ->
        app.fitforge.reminders.ReminderSettings(
            enabled = p[Keys.REM_ON] ?: false,
            minuteOfDay = p[Keys.REM_TIME] ?: (18 * 60),
            followPlan = p[Keys.REM_FOLLOW] ?: true,
            days = p[Keys.REM_DAYS]?.mapNotNull { it.toIntOrNull() }?.toSet() ?: setOf(1, 2, 3, 4, 5),
        )
    }

    suspend fun setReminders(r: app.fitforge.reminders.ReminderSettings) {
        context.dataStore.edit {
            it[Keys.REM_ON] = r.enabled
            it[Keys.REM_TIME] = r.minuteOfDay
            it[Keys.REM_FOLLOW] = r.followPlan
            it[Keys.REM_DAYS] = r.days.map { d -> d.toString() }.toSet()
        }
    }

    val goalHistory: Flow<Map<Long, Int>> = context.dataStore.data.map { p ->
        p[Keys.GOAL_HISTORY]?.let { runCatching { json.decodeFromString<Map<Long, Int>>(it) }.getOrNull() } ?: emptyMap()
    }

    suspend fun setWeeklyGoal(v: Int) {
        context.dataStore.edit { p ->
            val old = p[Keys.WEEKLY_GOAL] ?: 3
            val newGoal = v.coerceIn(1, 7)
            val hist = p[Keys.GOAL_HISTORY]?.let { runCatching { json.decodeFromString<Map<Long, Int>>(it) }.getOrNull() }.orEmpty().toMutableMap()
            val thisWeek = java.time.LocalDate.now().with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)).toEpochDay()
            if (hist.isEmpty()) hist[0L] = old
            hist[thisWeek] = newGoal
            p[Keys.GOAL_HISTORY] = json.encodeToString(hist)
            p[Keys.WEEKLY_GOAL] = newGoal
        }
    }

    suspend fun setTimerSetupDone() {
        context.dataStore.edit { it[Keys.TIMER_SETUP] = true }
    }

    suspend fun setHomeEquipment(codes: Set<String>) {
        context.dataStore.edit { it[Keys.HOME_EQUIPMENT] = codes + "nenhum" }
    }
}

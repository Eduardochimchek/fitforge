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

    suspend fun setWeeklyGoal(v: Int) {
        context.dataStore.edit { it[Keys.WEEKLY_GOAL] = v.coerceIn(1, 7) }
    }

    suspend fun setTimerSetupDone() {
        context.dataStore.edit { it[Keys.TIMER_SETUP] = true }
    }

    suspend fun setHomeEquipment(codes: Set<String>) {
        context.dataStore.edit { it[Keys.HOME_EQUIPMENT] = codes + "nenhum" }
    }
}

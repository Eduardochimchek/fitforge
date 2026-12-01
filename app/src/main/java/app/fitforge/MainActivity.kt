package app.fitforge

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.fitforge.data.images.ExerciseImageStore
import app.fitforge.data.prefs.AppSettings
import app.fitforge.data.prefs.UserPrefsRepository
import app.fitforge.data.repo.WorkoutRepository
import app.fitforge.data.seed.ExerciseSeeder
import app.fitforge.session.ActiveSessionManager
import app.fitforge.ui.components.LocalImageStore
import app.fitforge.ui.navigation.AppShell
import app.fitforge.ui.theme.FitForgeTheme
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val prefs: UserPrefsRepository,
    seeder: ExerciseSeeder,
    sessions: ActiveSessionManager,
    workouts: WorkoutRepository,
    reminders: app.fitforge.reminders.ReminderScheduler,
) : ViewModel() {
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready

    private val openSession = Channel<Unit>(Channel.CONFLATED)
    val openSessionEvents = openSession.receiveAsFlow()
    private val openOnboarding = Channel<Unit>(Channel.CONFLATED)
    val openOnboardingEvents = openOnboarding.receiveAsFlow()

    val settings: StateFlow<AppSettings?> = prefs.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            runCatching { seeder.seedIfNeeded() }
            runCatching { sessions.restore() }
            if (sessions.state.value != null) openSession.trySend(Unit)
            else if (!prefs.onboardingDone.first()) openOnboarding.trySend(Unit)
            _ready.value = true
            workouts.prefetchAllUsed()
            runCatching { reminders.reschedule() }
        }
    }

    fun markTimerSetupDone() {
        viewModelScope.launch { prefs.setTimerSetupDone() }
    }

    fun requestOpenSession() {
        openSession.trySend(Unit)
    }
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    @Inject lateinit var imageStore: ExerciseImageStore

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { !vm.ready.value || vm.settings.value == null }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        handle(intent)
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val s = settings ?: AppSettings()
            FitForgeTheme(mode = s.themeMode) {
                CompositionLocalProvider(LocalImageStore provides imageStore) {
                    AppShell(
                        openSessionEvents = vm.openSessionEvents,
                        openOnboardingEvents = vm.openOnboardingEvents,
                        timerSetupDone = s.timerSetupDone,
                        onTimerSetupDone = vm::markTimerSetupDone,
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_SESSION, false) == true) vm.requestOpenSession()
    }

    override fun onResume() {
        super.onResume()
        visible = true
    }

    override fun onPause() {
        visible = false
        super.onPause()
    }

    companion object {
        const val EXTRA_OPEN_SESSION = "open_session"
        @Volatile var visible: Boolean = false
    }
}

package app.fitforge.session

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.media.AudioAttributes
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import app.fitforge.data.prefs.AppSettings
import app.fitforge.data.prefs.UserPrefsRepository
import app.fitforge.di.ApplicationScope
import app.fitforge.domain.model.StepKind
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class Alerts @Inject constructor(
    @ApplicationContext private val context: Context,
    prefs: UserPrefsRepository,
    @ApplicationScope scope: CoroutineScope,
) {
    private val settings = prefs.settings.stateIn(scope, SharingStarted.Eagerly, AppSettings())
    private val tone: ToneGenerator? by lazy { runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 100) }.getOrNull() }

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= 31) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun countdown() {
        val s = settings.value
        if (s.sound && s.countdownBeeps) beep(ToneGenerator.TONE_PROP_BEEP, 150)
        if (s.vibration && s.countdownBeeps) vibrate(longArrayOf(0, 60))
    }

    fun restEnded() {
        val s = settings.value
        if (s.sound) beep(ToneGenerator.TONE_PROP_BEEP2, 600)
        if (s.vibration) vibrate(longArrayOf(0, 400, 150, 400))
    }

    fun phase(kind: StepKind) {
        val s = settings.value
        if (s.sound) beep(if (kind == StepKind.WORK) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_ACK, 500)
        if (s.vibration) vibrate(if (kind == StepKind.WORK) longArrayOf(0, 300, 100, 300) else longArrayOf(0, 500))
    }

    fun finished() {
        val s = settings.value
        if (s.sound) beep(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 900)
        if (s.vibration) vibrate(longArrayOf(0, 200, 100, 200, 100, 600))
    }

    fun record() {
        val s = settings.value
        if (s.sound) beep(ToneGenerator.TONE_PROP_PROMPT, 400)
        if (s.vibration) vibrate(longArrayOf(0, 80, 60, 80, 60, 200))
    }

    fun test() = restEnded()

    private fun beep(type: Int, ms: Int) {
        runCatching { tone?.startTone(type, ms) }
    }

    private fun vibrate(pattern: LongArray) {
        val effect = VibrationEffect.createWaveform(pattern, -1)
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                vibrator?.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
            }
        }
    }
}

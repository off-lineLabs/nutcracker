package com.offlinelabs.nutcracker.workout

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.offlinelabs.nutcracker.util.logger.AppLogger

/**
 * The rest-over alert: a distinctive vibration and/or a short beep. Played only by
 * [WorkoutTimerService]. The beep asks for transient-may-duck focus, so music (Spotify, ...)
 * ducks for a moment instead of pausing, then the focus is abandoned.
 */
object WorkoutAlerts {
    private const val TAG = "WorkoutAlerts"

    /** Wait, buzz, pause, buzz, pause, long buzz (ms). */
    val VIBRATION_PATTERN = longArrayOf(0, 400, 200, 400, 200, 600)

    private const val BEEP_RELEASE_MILLIS = 1500L
    private const val BEEP_VOLUME_PERCENT = 70

    /** The beep only plays with the setting on, the ringer on NORMAL and DND not filtering. */
    fun shouldPlaySound(ringerMode: Int, interruptionFilter: Int, setting: Boolean): Boolean {
        if (!setting) return false
        if (ringerMode != AudioManager.RINGER_MODE_NORMAL) return false
        // UNKNOWN (0) means the filter couldn't be read: treat as not filtering
        return interruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL ||
            interruptionFilter == NotificationManager.INTERRUPTION_FILTER_UNKNOWN
    }

    fun playRestOver(context: Context, sound: Boolean, vibrate: Boolean) {
        val appContext = context.applicationContext
        if (vibrate) {
            try {
                vibrate(appContext)
            } catch (e: Exception) {
                AppLogger.e(TAG, "Vibration failed", e)
            }
        }
        if (sound) {
            try {
                beep(appContext)
            } catch (e: Exception) {
                AppLogger.e(TAG, "Beep failed", e)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrate(context: Context) {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator == null || !vibrator.hasVibrator()) return
        val effect = VibrationEffect.createWaveform(VIBRATION_PATTERN, -1)
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        vibrator.vibrate(effect, attributes)
    }

    private fun beep(context: Context) {
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        val filter = context.getSystemService(NotificationManager::class.java)?.currentInterruptionFilter
            ?: NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        if (!shouldPlaySound(audio.ringerMode, filter, true)) return

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { }
            .build()
        audio.requestAudioFocus(focus)
        val tone = try {
            ToneGenerator(AudioManager.STREAM_NOTIFICATION, BEEP_VOLUME_PERCENT)
        } catch (e: RuntimeException) {
            audio.abandonAudioFocusRequest(focus)
            throw e
        }
        tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 500)
        Handler(Looper.getMainLooper()).postDelayed({
            try {
                tone.release()
            } finally {
                audio.abandonAudioFocusRequest(focus)
            }
        }, BEEP_RELEASE_MILLIS)
    }
}

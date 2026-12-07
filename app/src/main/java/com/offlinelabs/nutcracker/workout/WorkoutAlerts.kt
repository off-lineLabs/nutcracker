package com.offlinelabs.nutcracker.workout

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.offlinelabs.nutcracker.util.logger.AppLogger
import kotlin.math.PI
import kotlin.math.sin

/**
 * The rest-over alert: a distinctive vibration and/or a short beep, played by
 * [WorkoutSessionController] when a rest runs out. The vibration uses the alarm usage, like a
 * clock app's timer: phones drop notification-usage vibrations in silent mode, with notification
 * vibration turned off or from background apps. The beep is generated PCM played with the
 * navigation-guidance usage, so it goes to the headphones only when they're connected, and asks
 * for transient-may-duck focus, so music (Spotify, ...) ducks for a moment instead of pausing.
 * Through the phone speaker it respects silent mode and DND ([shouldPlaySound]).
 */
object WorkoutAlerts {
    private const val TAG = "WorkoutAlerts"

    /** Wait, buzz, pause, buzz, pause, long buzz (ms). */
    val VIBRATION_PATTERN = longArrayOf(0, 400, 200, 400, 200, 600)

    internal const val BEEP_SAMPLE_RATE = 44100
    internal const val BEEP_LEAD_SILENCE_MS = 300
    internal const val BEEP_TONE_MS = 180
    internal const val BEEP_GAP_MS = 120
    private const val BEEP_FADE_MS = 8
    private const val BEEP_FREQUENCY_HZ = 880.0
    private const val BEEP_AMPLITUDE = 0.8
    private const val BEEP_RELEASE_MARGIN_MS = 700L

    /**
     * The beep plays with the setting on and either headphones connected (only the user hears it,
     * like music) or, through the speaker, the ringer on NORMAL and DND not filtering.
     */
    fun shouldPlaySound(ringerMode: Int, interruptionFilter: Int, setting: Boolean, headphones: Boolean = false): Boolean {
        if (!setting) return false
        if (headphones) return true
        if (ringerMode != AudioManager.RINGER_MODE_NORMAL) return false
        // UNKNOWN (0) means the filter couldn't be read: treat as not filtering
        return interruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL ||
            interruptionFilter == NotificationManager.INTERRUPTION_FILTER_UNKNOWN
    }

    fun playRestOver(context: Context, sound: Boolean, vibrate: Boolean) {
        AppLogger.i(TAG, "Rest-over alert: sound=$sound vibrate=$vibrate")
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
        if (vibrator == null || !vibrator.hasVibrator()) {
            AppLogger.w(TAG, "No vibrator")
            return
        }
        val effect = VibrationEffect.createWaveform(VIBRATION_PATTERN, -1)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            vibrator.vibrate(effect, attributes)
        }
    }

    /** Headphones (Bluetooth, wired, USB, hearing aid) are among the current outputs. */
    private fun headphonesConnected(audio: AudioManager): Boolean =
        audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in HEADPHONE_TYPES }

    private val HEADPHONE_TYPES: Set<Int> = buildSet {
        add(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
        add(AudioDeviceInfo.TYPE_WIRED_HEADPHONES)
        add(AudioDeviceInfo.TYPE_WIRED_HEADSET)
        add(AudioDeviceInfo.TYPE_USB_HEADSET)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(AudioDeviceInfo.TYPE_HEARING_AID)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(AudioDeviceInfo.TYPE_BLE_HEADSET)
            add(AudioDeviceInfo.TYPE_BLE_SPEAKER)
        }
    }

    /**
     * Two short sine beeps as 16-bit mono PCM, after [BEEP_LEAD_SILENCE_MS] of silence. The silence
     * gives a sleeping Bluetooth link time to wake up, so the start of the beep isn't cut off.
     */
    internal fun beepPcm(sampleRate: Int = BEEP_SAMPLE_RATE): ShortArray {
        fun samples(ms: Int) = sampleRate * ms / 1000
        val lead = samples(BEEP_LEAD_SILENCE_MS)
        val tone = samples(BEEP_TONE_MS)
        val gap = samples(BEEP_GAP_MS)
        val fade = samples(BEEP_FADE_MS)
        val pcm = ShortArray(lead + tone + gap + tone)
        for (start in intArrayOf(lead, lead + tone + gap)) {
            for (i in 0 until tone) {
                // Short fade in and out, so the beep doesn't click
                val envelope = minOf(1.0, i / fade.toDouble(), (tone - 1 - i) / fade.toDouble())
                val value = sin(2 * PI * BEEP_FREQUENCY_HZ * i / sampleRate) * envelope * Short.MAX_VALUE * BEEP_AMPLITUDE
                pcm[start + i] = value.toInt().toShort()
            }
        }
        return pcm
    }

    private fun beep(context: Context) {
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        val filter = context.getSystemService(NotificationManager::class.java)?.currentInterruptionFilter
            ?: NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        val headphones = headphonesConnected(audio)
        if (!shouldPlaySound(audio.ringerMode, filter, true, headphones)) {
            AppLogger.i(TAG, "Beep skipped: ringerMode=${audio.ringerMode} filter=$filter")
            return
        }

        // Navigation-guidance usage, like a maps voice prompt: it goes only to the current media
        // output (the headphones when connected; alarm usage also plays on the phone speaker) and
        // follows the media volume. Music ducks for a moment thanks to the transient focus.
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val pcm = beepPcm()
        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(BEEP_SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { }
            .build()
        try {
            track.write(pcm, 0, pcm.size)
            audio.requestAudioFocus(focus)
            track.play()
            AppLogger.i(TAG, "Beep playing (headphones=$headphones)")
        } catch (e: RuntimeException) {
            track.release()
            audio.abandonAudioFocusRequest(focus)
            throw e
        }
        val durationMs = pcm.size * 1000L / BEEP_SAMPLE_RATE
        Handler(Looper.getMainLooper()).postDelayed({
            try {
                track.release()
            } finally {
                audio.abandonAudioFocusRequest(focus)
            }
        }, durationMs + BEEP_RELEASE_MARGIN_MS)
    }
}

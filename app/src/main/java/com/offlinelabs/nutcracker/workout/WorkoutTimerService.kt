package com.offlinelabs.nutcracker.workout

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.offlinelabs.nutcracker.FoodLogApplication
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.util.logger.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Foreground service that lives while a workout session is active: it shows the ongoing timer
 * notification (rebuilt on every state change, the system chronometer does the ticking), plays the
 * rest-over alert, holds a short bounded wake lock during rest countdowns and keeps the process
 * alive so the rest timeout and auto-start fire with the screen off.
 *
 * Must only be started from the foreground ([ensureRunning]). Deliberately a plain notification:
 * no MediaSession/MediaStyle, so it never competes with a music app's media controls.
 */
class WorkoutTimerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collectJob: Job? = null
    private var alertJob: Job? = null
    private var foregroundStarted = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var wakeLockRestOverAt: Long? = null

    private val controller: WorkoutSessionController
        get() = (application as FoodLogApplication).workoutSessionController

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val controller = controller
        // startForeground must follow quickly; with no state yet (restart after process death) a
        // placeholder is shown until the session is restored
        if (!foregroundStarted) {
            val state = controller.state.value
            val notification = if (state != null) {
                WorkoutNotifications.build(this, state)
            } else {
                placeholderNotification()
            }
            if (!enterForeground(notification)) return START_NOT_STICKY
        } else if (intent != null && intent.action == null) {
            // A plain start while running (e.g. right after the notification permission was granted):
            // re-post, since a notification blocked earlier isn't shown until the next post
            controller.state.value?.let { enterForeground(WorkoutNotifications.build(this, it)) }
        }
        startCollectors()

        val action = intent?.action
        scope.launch {
            // A null intent is a system restart; actions can also arrive before the restore finished
            if (!controller.restored.value) controller.restore()
            when (action) {
                ACTION_DONE -> controller.done()
                ACTION_REST -> controller.restNow()
                ACTION_START -> controller.startNow()
                ACTION_ADD_15 -> controller.adjustRest(15)
                else -> Unit // unknown or none
            }
        }
        return START_STICKY
    }

    private fun startCollectors() {
        if (collectJob == null) {
            collectJob = scope.launch {
                combine(controller.state, controller.restored) { state, restored -> state to restored }
                    .collect { (state, restored) ->
                        if (state == null) {
                            if (restored) stopWorkoutService()
                        } else {
                            updateWakeLock(state)
                            enterForeground(WorkoutNotifications.build(this@WorkoutTimerService, state))
                        }
                    }
            }
        }
        if (alertJob == null) {
            alertJob = scope.launch {
                controller.alerts.collect {
                    val settings = (application as FoodLogApplication).settingsManager
                    WorkoutAlerts.playRestOver(this@WorkoutTimerService, settings.workoutSound, settings.workoutVibrate)
                }
            }
        }
    }

    /** startForeground (or an update of the notification); false when the system refused. */
    private fun enterForeground(notification: Notification): Boolean {
        return try {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST
            }
            ServiceCompat.startForeground(this, WorkoutNotifications.NOTIFICATION_ID, notification, type)
            foregroundStarted = true
            true
        } catch (e: Exception) {
            // ForegroundServiceStartNotAllowedException (API 31+) or a SecurityException: never crash
            AppLogger.e(TAG, "Couldn't start the workout service in the foreground", e)
            stopWorkoutService()
            false
        }
    }

    private fun placeholderNotification(): Notification =
        NotificationCompat.Builder(this, WorkoutNotifications.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_workout)
            .setContentTitle(getString(R.string.notification_channel_workout))
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setContentIntent(WorkoutNotifications.contentIntent(this))
            .build()

    private fun stopWorkoutService() {
        releaseWakeLock()
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (e: Exception) {
            AppLogger.e(TAG, "stopForeground failed", e)
        }
        stopSelf()
    }

    /** A partial wake lock only while a rest counts down, with a timeout of the remaining rest + 5 s. */
    private fun updateWakeLock(state: WorkoutState) {
        val overAt = if (state.phase == WorkoutPhaseKind.REST && !state.isExtraRest) state.restOverAt else null
        if (overAt == null) {
            releaseWakeLock()
            return
        }
        if (wakeLockRestOverAt == overAt && wakeLock?.isHeld == true) return
        releaseWakeLock()
        val timeout = overAt - System.currentTimeMillis() + WAKE_LOCK_SLACK_MILLIS
        if (timeout <= 0) return
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG).apply {
                setReferenceCounted(false)
                acquire(timeout)
            }
            wakeLockRestOverAt = overAt
        } catch (e: Exception) {
            AppLogger.e(TAG, "Couldn't acquire the rest wake lock", e)
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.takeIf { it.isHeld }?.release()
        } catch (e: Exception) {
            AppLogger.e(TAG, "Couldn't release the rest wake lock", e)
        }
        wakeLock = null
        wakeLockRestOverAt = null
    }

    override fun onDestroy() {
        releaseWakeLock()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "WorkoutTimerService"
        private const val WAKE_LOCK_TAG = "nutcracker:workoutRest"
        private const val WAKE_LOCK_SLACK_MILLIS = 5_000L

        const val ACTION_DONE = "com.offlinelabs.nutcracker.workout.DONE"
        const val ACTION_REST = "com.offlinelabs.nutcracker.workout.REST"
        const val ACTION_START = "com.offlinelabs.nutcracker.workout.START"
        const val ACTION_ADD_15 = "com.offlinelabs.nutcracker.workout.ADD_15"

        /**
         * Starts the service (safe to call repeatedly). Call only while the app is in the
         * foreground with an active session; never from Application.onCreate or receivers.
         */
        fun ensureRunning(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, WorkoutTimerService::class.java))
            } catch (e: Exception) {
                AppLogger.e(TAG, "Couldn't start the workout service", e)
            }
        }
    }
}

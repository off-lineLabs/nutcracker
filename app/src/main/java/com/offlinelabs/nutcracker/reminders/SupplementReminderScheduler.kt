package com.offlinelabs.nutcracker.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.offlinelabs.nutcracker.FoodLogApplication
import com.offlinelabs.nutcracker.data.model.Pill
import com.offlinelabs.nutcracker.util.logger.AppLogger
import java.time.ZoneId

/**
 * Schedules one approximate daily alarm per supplement (no exact-alarm permission needed).
 * The ids of pills that currently have an alarm are remembered in SharedPreferences so stale
 * alarms can be cancelled after a pill disappears (delete, database import/restore).
 */
class SupplementReminderScheduler(context: Context) {

    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Schedules the next reminder for [pill], or cancels it when it has no reminder. */
    fun schedule(pill: Pill) {
        val minutes = pill.reminderMinutes
        if (minutes == null || pill.id == 0L) {
            cancel(pill.id)
            return
        }
        val triggerAt = nextTriggerMillis(minutes, System.currentTimeMillis(), ZoneId.systemDefault())
        try {
            alarmManager.setWindow(
                AlarmManager.RTC_WAKEUP, triggerAt, WINDOW_MILLIS, alarmIntent(pill.id)
            )
            remember(pill.id, true)
        } catch (e: Exception) {
            AppLogger.e(TAG, "Failed to schedule reminder for pill ${pill.id}", e)
        }
    }

    fun cancel(pillId: Long) {
        alarmManager.cancel(alarmIntent(pillId))
        remember(pillId, false)
    }

    /** Re-creates every alarm from the database and cancels alarms of pills that no longer exist. */
    suspend fun scheduleAll() {
        val app = appContext as? FoodLogApplication ?: return
        try {
            val pills = app.database.pillDao().getAllPillsSync()
            val currentIds = pills.map { it.id }.toSet()
            knownIds().filterNot { it in currentIds }.forEach { cancel(it) }
            pills.forEach { schedule(it) }
        } catch (e: Exception) {
            AppLogger.e(TAG, "Failed to reschedule supplement reminders", e)
        }
    }

    private fun alarmIntent(pillId: Long): PendingIntent {
        val intent = Intent(appContext, SupplementReminderReceiver::class.java)
            .setAction(ACTION_REMIND)
            .putExtra(EXTRA_PILL_ID, pillId)
        return PendingIntent.getBroadcast(
            appContext, requestCode(pillId), intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun knownIds(): Set<Long> =
        prefs.getStringSet(KEY_IDS, emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

    private fun remember(pillId: Long, scheduled: Boolean) {
        val ids = knownIds().map { it.toString() }.toMutableSet()
        val changed = if (scheduled) ids.add(pillId.toString()) else ids.remove(pillId.toString())
        if (changed) prefs.edit().putStringSet(KEY_IDS, ids).apply()
    }

    companion object {
        private const val TAG = "SupplementReminders"
        private const val PREFS_NAME = "supplement_reminders"
        private const val KEY_IDS = "scheduled_pill_ids"
        private const val WINDOW_MILLIS = 10 * 60_000L

        const val ACTION_REMIND = "com.offlinelabs.nutcracker.action.SUPPLEMENT_REMINDER"
        const val ACTION_MARK_TAKEN = "com.offlinelabs.nutcracker.action.SUPPLEMENT_MARK_TAKEN"
        const val EXTRA_PILL_ID = "pill_id"

        fun requestCode(pillId: Long): Int = pillId.toInt()
        fun notificationId(pillId: Long): Int = pillId.toInt()
    }
}

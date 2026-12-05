package com.offlinelabs.nutcracker.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.offlinelabs.nutcracker.FoodLogApplication
import com.offlinelabs.nutcracker.util.logger.AppLogger
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Fires at the reminder time: notifies unless the supplement was already taken today, then reschedules. */
class SupplementReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != SupplementReminderScheduler.ACTION_REMIND) return
        val pillId = intent.getLongExtra(SupplementReminderScheduler.EXTRA_PILL_ID, 0L)
        if (pillId == 0L) return
        val app = context.applicationContext as? FoodLogApplication ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val pill = app.database.pillDao().getPillById(pillId).first()
                if (pill == null || pill.reminderMinutes == null) {
                    SupplementReminderScheduler(app).cancel(pillId)
                    return@launch
                }
                val today = LocalDate.now().toString()
                val taken = app.database.pillCheckInDao().getPillCheckInByPillIdAndDate(pillId, today).first()
                if (taken == null) SupplementNotifications.post(app, pill)
                SupplementReminderScheduler(app).schedule(pill)
            } catch (e: Exception) {
                AppLogger.e("SupplementReminders", "Reminder failed for pill $pillId", e)
            } finally {
                pending.finish()
            }
        }
    }
}

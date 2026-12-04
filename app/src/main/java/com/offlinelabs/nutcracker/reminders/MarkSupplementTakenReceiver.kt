package com.offlinelabs.nutcracker.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.offlinelabs.nutcracker.FoodLogApplication
import com.offlinelabs.nutcracker.data.model.PillCheckIn
import com.offlinelabs.nutcracker.util.logger.AppLogger
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** "Mark as taken" notification action: logs the supplement once for today and dismisses the notification. */
class MarkSupplementTakenReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != SupplementReminderScheduler.ACTION_MARK_TAKEN) return
        val pillId = intent.getLongExtra(SupplementReminderScheduler.EXTRA_PILL_ID, 0L)
        if (pillId == 0L) return
        val app = context.applicationContext as? FoodLogApplication ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = app.database.pillCheckInDao()
                val today = LocalDate.now().toString()
                if (dao.getPillCheckInByPillIdAndDate(pillId, today).first() == null &&
                    app.database.pillDao().getPillById(pillId).first() != null
                ) {
                    dao.insertPillCheckIn(PillCheckIn(pillId = pillId, timestamp = LocalDateTime.now()))
                }
            } catch (e: Exception) {
                AppLogger.e("SupplementReminders", "Mark as taken failed for pill $pillId", e)
            } finally {
                SupplementNotifications.cancel(app, pillId)
                pending.finish()
            }
        }
    }
}

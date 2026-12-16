package com.offlinelabs.nutcracker.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** "Remind me in 30 min" notification action: dismisses the notification and schedules a one-off re-post. */
class SnoozeSupplementReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != SupplementReminderScheduler.ACTION_SNOOZE) return
        val pillId = intent.getLongExtra(SupplementReminderScheduler.EXTRA_PILL_ID, 0L)
        if (pillId == 0L) return
        SupplementReminderScheduler(context).snooze(pillId)
        SupplementNotifications.cancel(context, pillId)
    }
}

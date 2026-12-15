package com.offlinelabs.nutcracker.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.offlinelabs.nutcracker.MainActivity
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.model.Pill

object SupplementNotifications {

    const val CHANNEL_ID = "supplement_reminders"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_supplements),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_channel_supplements_description)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun post(context: Context, pill: Pill) {
        // POST_NOTIFICATIONS only exists from API 33 (older platforms report it as denied)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return

        val openApp = PendingIntent.getActivity(
            context,
            SupplementReminderScheduler.requestCode(pill.id),
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val markTaken = PendingIntent.getBroadcast(
            context,
            SupplementReminderScheduler.requestCode(pill.id),
            Intent(context, MarkSupplementTakenReceiver::class.java)
                .setAction(SupplementReminderScheduler.ACTION_MARK_TAKEN)
                .putExtra(SupplementReminderScheduler.EXTRA_PILL_ID, pill.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val snooze = PendingIntent.getBroadcast(
            context,
            SupplementReminderScheduler.requestCode(pill.id),
            Intent(context, SnoozeSupplementReceiver::class.java)
                .setAction(SupplementReminderScheduler.ACTION_SNOOZE)
                .putExtra(SupplementReminderScheduler.EXTRA_PILL_ID, pill.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_supplement)
            .setContentTitle(context.getString(R.string.notification_supplement_title, pill.name))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .addAction(0, context.getString(R.string.notification_taken), markTaken)
            .addAction(0, context.getString(R.string.notification_snooze), snooze)
            .build()
        NotificationManagerCompat.from(context)
            .notify(SupplementReminderScheduler.notificationId(pill.id), notification)
    }

    fun cancel(context: Context, pillId: Long) {
        NotificationManagerCompat.from(context).cancel(SupplementReminderScheduler.notificationId(pillId))
    }
}

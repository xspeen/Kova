package com.kova.app.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

private const val CHANNEL_ID = "kova_reminders"

/**
 * Local reminder plumbing: schedules AlarmManager intents and posts local
 * notifications. No network, no third-party services.
 */
object ReminderScheduler {

    const val EXTRA_NOTE_ID = "noteId"
    const val EXTRA_TITLE = "title"
    const val EXTRA_BODY = "body"

    fun schedule(context: Context, noteId: Long, title: String, body: String, reminderAt: Long) {
        if (reminderAt <= 0L || noteId <= 0L) return
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = PendingIntent.getBroadcast(
            context,
            noteId.toInt(),
            intentFor(context, noteId, title, body),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            val exactAllowed =
                Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarm.canScheduleExactAlarms()
            if (exactAllowed) {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminderAt, pending)
            } else {
                alarm.setWindow(AlarmManager.RTC_WAKEUP, reminderAt, 60_000L, pending)
            }
        }
    }

    fun cancel(context: Context, noteId: Long) {
        if (noteId <= 0L) return
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = PendingIntent.getBroadcast(
            context,
            noteId.toInt(),
            Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching { alarm.cancel(pending) }
    }

    private fun intentFor(context: Context, noteId: Long, title: String, body: String): Intent =
        Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_NOTE_ID, noteId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
        }
}

/** Fires when a note reminder time is reached and posts a local notification. */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val noteId = intent.getLongExtra(ReminderScheduler.EXTRA_NOTE_ID, -1L)
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE)
            .orEmpty()
            .ifBlank { "Kova reminder" }
        val body = intent.getStringExtra(ReminderScheduler.EXTRA_BODY).orEmpty()

        val manager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_HIGH)
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(noteId.toInt(), notification) }
    }
}

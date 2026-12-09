package com.mylife.ai.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.mylife.ai.MainActivity
import com.mylife.ai.R

class PreSessionReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val sessionId = intent.getLongExtra(EXTRA_SESSION_ID, 0L)
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Study Session" }
        val subject = intent.getStringExtra(EXTRA_SUBJECT).orEmpty()
        val startTimeText = intent.getStringExtra(EXTRA_START_TIME_TEXT).orEmpty()
        val reminderMinutes = intent.getIntExtra(EXTRA_REMINDER_MINUTES, 5)

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(manager)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            sessionId.toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val details = buildString {
            append(title)
            if (subject.isNotBlank()) append(" • $subject")
            if (startTimeText.isNotBlank()) append(" ($startTimeText)")
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Your next session starts in $reminderMinutes minutes.")
            .setContentText(details)
            .setStyle(NotificationCompat.BigTextStyle().bigText(details))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        manager.notify(NOTIFICATION_BASE_ID + (sessionId.toInt() and 0x7FFF), notification)
    }

    private fun ensureChannel(manager: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pre-Session Study Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts 5 minutes before a scheduled MYLIFE AI session starts"
            }
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "mylife_pre_session_reminder_channel"
        const val NOTIFICATION_BASE_ID = 7000
        const val EXTRA_SESSION_ID = "extra_session_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_SUBJECT = "extra_subject"
        const val EXTRA_START_TIME_TEXT = "extra_start_time_text"
        const val EXTRA_REMINDER_MINUTES = "extra_reminder_minutes"
    }
}

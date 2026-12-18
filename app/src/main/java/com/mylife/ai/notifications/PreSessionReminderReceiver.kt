package com.mylife.ai.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.mylife.ai.MainActivity
import com.mylife.ai.MyLifeApplication
import com.mylife.ai.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class PreSessionReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val sessionId = intent.getLongExtra(EXTRA_SESSION_ID, 0L)
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Study Session" }
        val subject = intent.getStringExtra(EXTRA_SUBJECT).orEmpty()
        val startTimeText = intent.getStringExtra(EXTRA_START_TIME_TEXT).orEmpty()
        val reminderMinutes = intent.getIntExtra(EXTRA_REMINDER_MINUTES, 5)

        // Handle +5m / +10m / +20m "Ready ho raha hoon" Snooze actions
        if (intent.action == ACTION_SNOOZE_5 || intent.action == ACTION_SNOOZE_10 || intent.action == ACTION_SNOOZE_20) {
            val snoozeMins = when (intent.action) {
                ACTION_SNOOZE_5 -> 5
                ACTION_SNOOZE_10 -> 10
                else -> 20
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.cancel(NOTIFICATION_BASE_ID + (sessionId.toInt() and 0x7FFF))

            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val repo = (context.applicationContext as MyLifeApplication).container.repository
                    val result = repo.shiftSessionSafely(
                        sessionId = sessionId,
                        shiftMinutes = snoozeMins,
                        allowConflictOverride = true
                    )
                    result.onSuccess { updated ->
                        PreSessionReminderScheduler.schedulePreSessionReminder(
                            context = context.applicationContext,
                            sessionId = updated.id,
                            title = updated.title,
                            subjectName = subject.ifBlank { null },
                            plannedStartMillis = updated.plannedStartMillis,
                            reminderMinutesBefore = 1
                        )
                    }
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        // Play short Beep-Beep alert sound
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val tone = ToneGenerator(AudioManager.STREAM_ALARM, 90)
                repeat(3) {
                    tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 300)
                    delay(450L)
                }
                tone.release()
            }
        }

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

        fun buildSnoozeIntent(action: String, reqOffset: Int): PendingIntent {
            val sIntent = Intent(context, PreSessionReminderReceiver::class.java).apply {
                this.action = action
                putExtra(EXTRA_SESSION_ID, sessionId)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBJECT, subject)
            }
            return PendingIntent.getBroadcast(
                context,
                (sessionId.toInt() and 0x7FFF) + reqOffset,
                sIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Ready in $reminderMinutes min: $title")
            .setContentText(details)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$details\nBusy ho toh niche se +5m / +10m / +20m tap karein."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .addAction(0, "+5m Ready", buildSnoozeIntent(ACTION_SNOOZE_5, 11000))
            .addAction(0, "+10m Ready", buildSnoozeIntent(ACTION_SNOOZE_10, 12000))
            .addAction(0, "+20m Ready", buildSnoozeIntent(ACTION_SNOOZE_20, 13000))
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
                description = "Beep-beep alerts before a scheduled MYLIFE AI session starts with quick snooze"
                enableVibration(true)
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
        const val ACTION_SNOOZE_5 = "com.mylife.ai.action.SNOOZE_5"
        const val ACTION_SNOOZE_10 = "com.mylife.ai.action.SNOOZE_10"
        const val ACTION_SNOOZE_20 = "com.mylife.ai.action.SNOOZE_20"
    }
}

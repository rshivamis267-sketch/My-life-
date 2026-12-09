package com.mylife.ai.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.mylife.ai.utils.DateTimeUtils

object PreSessionReminderScheduler {

    /**
     * Schedules a notification BEFORE the session starts (default: 5 minutes prior),
     * never at the end of the session.
     */
    fun schedulePreSessionReminder(
        context: Context,
        sessionId: Long,
        title: String,
        subjectName: String?,
        plannedStartMillis: Long,
        reminderMinutesBefore: Int = 5
    ) {
        val safeMinutes = reminderMinutesBefore.coerceIn(1, 60)
        val triggerAtMillis = plannedStartMillis - (safeMinutes * 60_000L)
        if (triggerAtMillis <= System.currentTimeMillis()) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildPendingIntent(
            context = context,
            sessionId = sessionId,
            title = title,
            subjectName = subjectName,
            startTimeText = DateTimeUtils.formatMillisAsTime(plannedStartMillis),
            reminderMinutes = safeMinutes
        )

        runCatching {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        }
    }

    fun cancelReminder(context: Context, sessionId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildPendingIntent(
            context = context,
            sessionId = sessionId,
            title = "",
            subjectName = null,
            startTimeText = "",
            reminderMinutes = 5
        )
        runCatching { alarmManager.cancel(pendingIntent) }
    }

    private fun buildPendingIntent(
        context: Context,
        sessionId: Long,
        title: String,
        subjectName: String?,
        startTimeText: String,
        reminderMinutes: Int
    ): PendingIntent {
        val intent = Intent(context, PreSessionReminderReceiver::class.java).apply {
            putExtra(PreSessionReminderReceiver.EXTRA_SESSION_ID, sessionId)
            putExtra(PreSessionReminderReceiver.EXTRA_TITLE, title)
            putExtra(PreSessionReminderReceiver.EXTRA_SUBJECT, subjectName.orEmpty())
            putExtra(PreSessionReminderReceiver.EXTRA_START_TIME_TEXT, startTimeText)
            putExtra(PreSessionReminderReceiver.EXTRA_REMINDER_MINUTES, reminderMinutes)
        }
        return PendingIntent.getBroadcast(
            context,
            (sessionId.toInt() and 0x7FFF) + 9000,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

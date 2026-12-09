package com.mylife.ai.focus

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
import com.mylife.ai.R
import com.mylife.ai.data.database.MyLifeDatabase
import com.mylife.ai.utils.DateTimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Restores active Focus Mode status after a device restart using reliable
 * Room timestamps without duplicating sessions or counting paused time.
 */
class FocusBootRecoveryReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val activeFocus = MyLifeDatabase
                    .getInstance(context.applicationContext)
                    .trackingDao()
                    .getActiveFocusSessionOnce()

                if (activeFocus != null) {
                    val metrics = FocusTimerEngine.computeLiveMetrics(
                        focus = activeFocus,
                        nowMillis = System.currentTimeMillis()
                    )
                    // Try restarting foreground timer if allowed by OS; always post safe recovery alert
                    val startedFgs = runCatching {
                        FocusTimerService.start(context.applicationContext)
                    }.isSuccess

                    if (!startedFgs) {
                        postRecoveryNotification(
                            context = context.applicationContext,
                            title = activeFocus.title,
                            remainingSeconds = metrics.remainingSeconds,
                            percent = metrics.completionPercent,
                            isPrivate = FocusTimerEngine.isLockScreenPrivacyEnabled(activeFocus.objective)
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postRecoveryNotification(
        context: Context,
        title: String,
        remainingSeconds: Long,
        percent: Int,
        isPrivate: Boolean
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                RECOVERY_CHANNEL_ID,
                "Focus Mode Recovery",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts to restore an active Focus Mode session after device restart"
            }
            manager.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, FocusModeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            6099,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bodyText = if (isPrivate) {
            "Active focus session recovered ($percent% • Remaining ${DateTimeUtils.formatDurationSeconds(remainingSeconds)}). Tap to reopen."
        } else {
            "$title recovered ($percent% • Remaining ${DateTimeUtils.formatDurationSeconds(remainingSeconds)}). Tap to reopen."
        }

        val notification = NotificationCompat.Builder(context, RECOVERY_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("MYLIFE AI | Focus Session Recovered")
            .setContentText(bodyText)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        manager.notify(RECOVERY_NOTIFICATION_ID, notification)
    }

    companion object {
        private const val RECOVERY_CHANNEL_ID = "mylife_focus_recovery_channel"
        private const val RECOVERY_NOTIFICATION_ID = 6099
    }
}

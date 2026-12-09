package com.mylife.ai.focus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.mylife.ai.MyLifeApplication
import com.mylife.ai.R
import com.mylife.ai.data.database.entity.FocusSessionEntity
import com.mylife.ai.domain.model.FocusState
import com.mylife.ai.utils.DateTimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class FocusTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tickerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val repository = (application as MyLifeApplication).container.repository

        when (intent?.action) {
            ACTION_STOP -> {
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                serviceScope.launch { repository.pauseActiveFocus() }
            }
            ACTION_RESUME -> {
                serviceScope.launch { repository.resumeActiveFocus() }
            }
        }

        val initialNotification = buildNotification(null)
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, initialNotification, fgType)
        startTicker()
        return START_STICKY
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        val repository = (application as MyLifeApplication).container.repository
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        tickerJob = serviceScope.launch {
            while (isActive) {
                val activeFocus = repository.observeActiveFocusSession().first()
                if (activeFocus == null) {
                    stopForegroundAndSelf()
                    break
                }
                manager.notify(NOTIFICATION_ID, buildNotification(activeFocus))
                delay(1_000L)
            }
        }
    }

    private fun buildNotification(focus: FocusSessionEntity?): Notification {
        val openIntent = Intent(this, FocusModeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (focus == null) {
            return NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("MYLIFE AI | Focus Mode")
                .setContentText("Preparing focus session...")
                .setOngoing(true)
                .setSilent(true)
                .setOnlyAlertOnce(true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(openPendingIntent)
                .build()
        }

        val metrics = FocusTimerEngine.computeLiveMetrics(focus, System.currentTimeMillis())
        val statusLabel = if (focus.status == FocusState.PAUSED) "PAUSED" else "ACTIVE"
        val toggleAction = if (focus.status == FocusState.PAUSED) ACTION_RESUME else ACTION_PAUSE
        val toggleLabel = if (focus.status == FocusState.PAUSED) "Resume" else "Pause"

        val toggleIntent = Intent(this, FocusTimerService::class.java).apply { action = toggleAction }
        val togglePendingIntent = PendingIntent.getService(
            this,
            101,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val hidePrivateOnLockScreen = FocusTimerEngine.isLockScreenPrivacyEnabled(focus.objective)
        val nextBreakLine = if (metrics.nextBreakCountdownMinutes > 0) {
            "\nNext Break: ${metrics.nextBreakCountdownMinutes} min"
        } else ""

        val summaryLine = "${focus.title} • Remaining ${DateTimeUtils.formatDurationSeconds(metrics.remainingSeconds)} (${metrics.completionPercent}%)"
        val detailedText = buildString {
            append("Focus: ${focus.title}\n")
            append("Total: ${DateTimeUtils.formatDurationSeconds(metrics.totalPlannedSeconds)}  |  Progress: ${metrics.completionPercent}%\n")
            append("Elapsed: ${DateTimeUtils.formatDurationSeconds(metrics.elapsedActiveSeconds)}  |  Remaining: ${DateTimeUtils.formatDurationSeconds(metrics.remainingSeconds)}")
            append(nextBreakLine)
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("MYLIFE AI | Focus Mode $statusLabel")
            .setContentText(summaryLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detailedText))
            .setProgress(100, metrics.completionPercent, false)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPendingIntent)
            .addAction(0, toggleLabel, togglePendingIntent)
            .addAction(0, "Open / Unlock", openPendingIntent)

        if (hidePrivateOnLockScreen) {
            val publicSafe = NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("MYLIFE AI | Focus Mode $statusLabel")
                .setContentText(
                    "Remaining ${DateTimeUtils.formatDurationSeconds(metrics.remainingSeconds)} • ${metrics.completionPercent}% completed"
                )
                .setProgress(100, metrics.completionPercent, false)
                .setSilent(true)
                .setOnlyAlertOnce(true)
                .build()

            builder
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicSafe)
        } else {
            builder.setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        }

        return builder.build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "MYLIFE AI Focus Mode",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Live Focus Mode timer and progress on lock screen and notification shade"
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(false)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun stopForegroundAndSelf() {
        tickerJob?.cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "mylife_focus_mode_channel"
        const val NOTIFICATION_ID = 6001
        const val ACTION_START = "com.mylife.ai.focus.START"
        const val ACTION_PAUSE = "com.mylife.ai.focus.PAUSE"
        const val ACTION_RESUME = "com.mylife.ai.focus.RESUME"
        const val ACTION_STOP = "com.mylife.ai.focus.STOP"

        fun start(context: Context) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }
}

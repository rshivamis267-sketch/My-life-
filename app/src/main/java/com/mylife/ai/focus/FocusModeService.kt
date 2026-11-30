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
import com.mylife.ai.domain.model.ActiveFocusSummary
import com.mylife.ai.domain.model.FocusState
import com.mylife.ai.utils.DateTimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class FocusModeService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tickerJob: Job? = null
    private var observerJob: Job? = null

    private val repository by lazy {
        (application as MyLifeApplication).container.repository
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> {
                serviceScope.launch { repository.pauseActiveFocus() }
                return START_STICKY
            }
            ACTION_RESUME -> {
                serviceScope.launch { repository.resumeActiveFocus() }
                return START_STICKY
            }
            ACTION_STOP -> {
                stopFocusForeground()
                return START_NOT_STICKY
            }
        }

        startForegroundCompat(
            buildNotification(
                title = "MYLIFE AI | Focus Mode ACTIVE",
                summary = "Preparing live focus session...",
                bigText = "Your full-screen Focus Mode session is active.",
                progressPercent = 0,
                isPaused = false
            )
        )

        startObservingSession()
        return START_STICKY
    }

    private fun startObservingSession() {
        if (observerJob?.isActive == true) return
        observerJob = serviceScope.launch {
            repository.observeActiveFocusSummary().collectLatest { session ->
                tickerJob?.cancel()
                if (session == null) {
                    stopFocusForeground()
                    return@collectLatest
                }

                updateNotificationFor(session)

                if (session.status == FocusState.ACTIVE) {
                    tickerJob = launch {
                        while (isActive) {
                            delay(1_000L)
                            updateNotificationFor(session)
                        }
                    }
                }
            }
        }
    }

    private fun updateNotificationFor(session: ActiveFocusSummary) {
        val now = System.currentTimeMillis()
        val runningDelta = if (session.status == FocusState.ACTIVE) {
            ((now - session.startedAtMillis).coerceAtLeast(0L)) / 1000L
        } else {
            0L
        }
        val elapsedSec = session.activeDurationSeconds + runningDelta
        val remainingSec = (session.plannedDurationSeconds - elapsedSec).coerceAtLeast(0L)
        val percent = if (session.plannedDurationSeconds > 0L) {
            ((elapsedSec.toFloat() / session.plannedDurationSeconds.toFloat()) * 100f)
                .toInt()
                .coerceIn(0, 100)
        } else {
            0
        }

        val statusLabel = if (session.status == FocusState.PAUSED) "PAUSED" else "ACTIVE"
        val breakMinutesRemaining = ((45 - ((elapsedSec / 60L) % 45)).coerceAtLeast(1L))
        val summaryLine = "${session.title} • Remaining ${DateTimeUtils.formatDurationSeconds(remainingSec)} ($percent%)"
        val bigText = buildString {
            append("Topic: ${session.title}\n")
            append("Total: ${DateTimeUtils.formatDurationSeconds(session.plannedDurationSeconds)}  |  ")
            append("Completed: ${DateTimeUtils.formatDurationSeconds(elapsedSec)}\n")
            append("Remaining: ${DateTimeUtils.formatDurationSeconds(remainingSec)}  |  Progress: $percent%\n")
            append("Next Break: ~$breakMinutesRemaining min")
        }

        val notification = buildNotification(
            title = "MYLIFE AI | Focus Mode $statusLabel",
            summary = summaryLine,
            bigText = bigText,
            progressPercent = percent,
            isPaused = session.status == FocusState.PAUSED
        )

        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(
        title: String,
        summary: String,
        bigText: String,
        progressPercent: Int,
        isPaused: Boolean
    ): Notification {
        val openFocusIntent = Intent(this, FocusModeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            100,
            openFocusIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = Intent(this, FocusModeService::class.java).apply {
            action = if (isPaused) ACTION_RESUME else ACTION_PAUSE
        }
        val togglePendingIntent = PendingIntent.getService(
            this,
            101,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setProgress(100, progressPercent, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPendingIntent)
            .addAction(
                0,
                if (isPaused) "Resume" else "Pause",
                togglePendingIntent
            )
            .addAction(
                0,
                "Open / Unlock",
                openPendingIntent
            )
            .build()
    }

    private fun startForegroundCompat(notification: Notification) {
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
    }

    private fun stopFocusForeground() {
        tickerJob?.cancel()
        observerJob?.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "MYLIFE AI Focus Mode",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Live Focus Mode timer and lock-screen study progress"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "mylife_focus_channel"
        private const val NOTIFICATION_ID = 6001
        private const val ACTION_START = "com.mylife.ai.focus.START"
        private const val ACTION_PAUSE = "com.mylife.ai.focus.PAUSE"
        private const val ACTION_RESUME = "com.mylife.ai.focus.RESUME"
        private const val ACTION_STOP = "com.mylife.ai.focus.STOP"

        fun start(context: Context) {
            val intent = Intent(context, FocusModeService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, FocusModeService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching {
                context.startService(intent)
            }
        }
    }
}

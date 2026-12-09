package com.mylife.ai.ui.screens.home

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mylife.ai.domain.model.DailyProgressSummary
import com.mylife.ai.domain.model.EnrichedSessionItem
import com.mylife.ai.domain.model.FocusState
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.focus.FocusModeActivity
import com.mylife.ai.focus.FocusTimerEngine
import com.mylife.ai.focus.FocusTimerService
import com.mylife.ai.ui.components.AmoledCard
import com.mylife.ai.ui.components.EmptyStateCard
import com.mylife.ai.ui.components.MetricTile
import com.mylife.ai.ui.components.SectionHeader
import com.mylife.ai.ui.components.StatusPill
import com.mylife.ai.ui.navigation.TopLevelDestination
import com.mylife.ai.ui.theme.PurpleAccent
import com.mylife.ai.ui.theme.PurpleContainer
import com.mylife.ai.ui.theme.StatusError
import com.mylife.ai.ui.theme.StatusSuccess
import com.mylife.ai.ui.theme.StatusWarning
import com.mylife.ai.ui.theme.SurfaceBorder
import com.mylife.ai.ui.theme.SurfacePrimary
import com.mylife.ai.ui.theme.SurfaceSecondary
import com.mylife.ai.ui.theme.TextMuted
import com.mylife.ai.ui.theme.TextPrimary
import com.mylife.ai.ui.theme.TextSecondary
import com.mylife.ai.utils.DateTimeUtils
import kotlinx.coroutines.delay

private data class PendingFocusLaunch(
    val title: String,
    val objective: String,
    val durationMinutes: Int,
    val studySessionId: Long?,
    val pinScreen: Boolean
)

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenSettings: () -> Unit,
    onNavigateToTab: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dashboard = state.dashboard
    val settings = state.settings

    var showAddSessionDialog by remember { mutableStateOf(false) }
    var showAddTopicDialog by remember { mutableStateOf(false) }
    var topicDialogDefaultRevOffset by remember { mutableStateOf<Int?>(0) }
    var showRevisionQueueDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showFocusSetupDialog by remember { mutableStateOf(false) }
    var showFocusHistoryDialog by remember { mutableStateOf(false) }
    var selectedSessionId by remember { mutableStateOf<Long?>(null) }
    var pendingFocusLaunch by remember { mutableStateOf<PendingFocusLaunch?>(null) }

    fun executeFocusLaunch(request: PendingFocusLaunch) {
        viewModel.startFocus(
            title = request.title,
            objective = request.objective,
            durationMinutes = request.durationMinutes,
            studySessionId = request.studySessionId,
            onStarted = {
                FocusTimerService.start(context)
                FocusModeActivity.launch(context, pinScreen = request.pinScreen)
            }
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        pendingFocusLaunch?.let { req ->
            pendingFocusLaunch = null
            executeFocusLaunch(req)
        }
    }

    fun startFocusWithPermissionCheck(request: PendingFocusLaunch) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingFocusLaunch = request
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        executeFocusLaunch(request)
    }

    fun openFocusOrSetup() {
        if (dashboard.activeFocus != null) {
            FocusTimerService.start(context)
            FocusModeActivity.launch(context, pinScreen = false)
        } else {
            showFocusSetupDialog = true
        }
    }

    val selectedSession = remember(selectedSessionId, dashboard.todaySessions) {
        dashboard.todaySessions.firstOrNull { it.id == selectedSessionId }
    }

    val needsLiveClock = dashboard.activeSession?.status == SessionStatus.RUNNING ||
        dashboard.activeFocus?.status == FocusState.ACTIVE
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(
        needsLiveClock,
        dashboard.activeSession?.id,
        dashboard.activeSession?.status,
        dashboard.activeSession?.actualStartMillis,
        dashboard.activeFocus?.id,
        dashboard.activeFocus?.status
    ) {
        if (needsLiveClock) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                delay(1_000L)
            }
        } else {
            nowMillis = System.currentTimeMillis()
        }
    }

    val alertBadgeCount = dashboard.revisionAlert.overdueCount +
        dashboard.revisionAlert.dueTodayCount +
        (if (dashboard.activeFocus != null) 1 else 0)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. TOP HEADER
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MYLIFE AI",
                        style = MaterialTheme.typography.labelLarge,
                        color = PurpleAccent
                    )
                    if (settings.greetingsEnabled) {
                        Text(
                            text = DateTimeUtils.greetingForHour(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = DateTimeUtils.formattedTodayDisplay(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showNotificationsDialog = true }) {
                        BadgedBox(
                            badge = {
                                if (alertBadgeCount > 0) {
                                    Badge(containerColor = PurpleAccent, contentColor = TextPrimary) {
                                        Text(alertBadgeCount.coerceAtMost(99).toString())
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = "Notifications",
                                tint = TextPrimary
                            )
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = TextPrimary
                        )
                    }
                }
            }
        }

        // ACTIVE FOCUS BANNER
        if (dashboard.activeFocus != null) {
            item {
                val focus = dashboard.activeFocus
                val runningDelta = if (focus.status == FocusState.ACTIVE) {
                    ((nowMillis - focus.startedAtMillis).coerceAtLeast(0L)) / 1000L
                } else {
                    0L
                }
                val elapsed = focus.activeDurationSeconds + runningDelta
                val remaining = (focus.plannedDurationSeconds - elapsed).coerceAtLeast(0L)
                AmoledCard(
                    containerColor = PurpleContainer,
                    borderColor = PurpleAccent,
                    modifier = Modifier.clickable {
                        FocusTimerService.start(context)
                        FocusModeActivity.launch(context, pinScreen = false)
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "FOCUS MODE ${if (focus.status == FocusState.PAUSED) "PAUSED" else "ACTIVE"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PurpleAccent
                            )
                            Text(
                                text = focus.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Elapsed ${DateTimeUtils.formatDurationSeconds(elapsed)} • Remaining ${DateTimeUtils.formatDurationSeconds(remaining)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        StatusPill(text = "Full Screen")
                    }
                }
            }
        }

        // 2. DAILY PROGRESS CARD
        item {
            DailyProgressCard(progress = dashboard.progress)
        }

        // 3. CURRENT SESSION OR NEXT SCHEDULED SESSION CARD
        item {
            CurrentOrNextSessionCard(
                activeSession = dashboard.activeSession,
                nextSession = dashboard.nextSession,
                nowMillis = nowMillis,
                onStartSession = { id -> viewModel.startSession(id, onShowMessage) },
                onPauseSession = { id -> viewModel.pauseSession(id, onShowMessage) },
                onResumeSession = { id -> viewModel.resumeSession(id, onShowMessage) },
                onCompleteSession = { id -> viewModel.completeSession(id, null, onShowMessage) },
                onOpenFocus = { openFocusOrSetup() },
                onCreateFirstSchedule = { showAddSessionDialog = true }
            )
        }

        // 7. QUICK ACTIONS
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "Quick Actions",
                    actionLabel = "Focus History",
                    onActionClick = { showFocusHistoryDialog = true }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionTile(
                        icon = Icons.Rounded.Add,
                        label = "Add Session",
                        modifier = Modifier.weight(1f),
                        onClick = { showAddSessionDialog = true }
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.MenuBook,
                        label = "Add Topic",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            topicDialogDefaultRevOffset = 0
                            showAddTopicDialog = true
                        }
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.CenterFocusStrong,
                        label = "Focus Mode",
                        modifier = Modifier.weight(1f),
                        onClick = { openFocusOrSetup() }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionTile(
                        icon = Icons.Rounded.History,
                        label = "Quick Revision",
                        modifier = Modifier.weight(1f),
                        onClick = { showRevisionQueueDialog = true }
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.Refresh,
                        label = "Rescue Day",
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.rescueMyDay(onShowMessage) }
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.CalendarMonth,
                        label = "Weekly Plan",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToTab(TopLevelDestination.TIMETABLE.route) }
                    )
                }
            }
        }

        // 5. AI DAILY RECOMMENDATION
        item {
            val rec = dashboard.nextBestAction
            AmoledCard {
                SectionHeader(
                    title = "Your Next Best Action",
                    actionLabel = "AI Mentor",
                    onActionClick = { onNavigateToTab(TopLevelDestination.MENTOR.route) }
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (rec != null) {
                    StatusPill(text = rec.actionTag)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = rec.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = rec.subtitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = PurpleAccent
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = rec.reason,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    if (rec.relatedSessionId != null || rec.relatedRevisionId != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                when {
                                    rec.relatedSessionId != null -> selectedSessionId = rec.relatedSessionId
                                    rec.relatedRevisionId != null -> showRevisionQueueDialog = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PurpleAccent,
                                contentColor = TextPrimary
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                            Text("  Act on Recommendation", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                } else {
                    Text(
                        text = "No recommendation yet. MYLIFE AI only recommends actions backed by real study data—add your first session or topic to get started.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        // 6. REVISION ALERT CARD
        item {
            val rev = dashboard.revisionAlert
            AmoledCard(
                modifier = Modifier.clickable { showRevisionQueueDialog = true }
            ) {
                SectionHeader(
                    title = "Revision Alert",
                    subtitle = "${rev.totalWaitingCount} topic(s) waiting in queue",
                    actionLabel = "Open Queue",
                    onActionClick = { showRevisionQueueDialog = true }
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricTile(
                        label = "Overdue",
                        value = rev.overdueCount.toString(),
                        modifier = Modifier.weight(1f),
                        accentColor = if (rev.overdueCount > 0) StatusError else TextPrimary
                    )
                    MetricTile(
                        label = "Due Today",
                        value = rev.dueTodayCount.toString(),
                        modifier = Modifier.weight(1f),
                        accentColor = if (rev.dueTodayCount > 0) StatusWarning else TextPrimary
                    )
                    MetricTile(
                        label = "Upcoming",
                        value = rev.upcomingCount.toString(),
                        modifier = Modifier.weight(1f),
                        accentColor = PurpleAccent
                    )
                }
            }
        }

        // 4. TODAY'S TIMETABLE TIMELINE
        item {
            SectionHeader(
                title = "Today's Timetable",
                subtitle = if (dashboard.todaySessions.isEmpty()) {
                    "No blocks scheduled yet"
                } else {
                    "${dashboard.todaySessions.size} block(s) • Tap any block for details"
                },
                actionLabel = "+ Add",
                onActionClick = { showAddSessionDialog = true }
            )
        }

        if (dashboard.todaySessions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Schedule,
                    title = "Build Your First Study Schedule",
                    description = "Plan realistic study blocks for today using 12-hour time so MYLIFE AI can track actual vs planned hours and guide your focus.",
                    actionLabel = "Add First Session",
                    onActionClick = { showAddSessionDialog = true }
                )
            }
        } else {
            items(dashboard.todaySessions, key = { it.id }) { session ->
                TimelineSessionCard(
                    session = session,
                    onClick = { selectedSessionId = session.id }
                )
            }
        }

        // 8. DAILY INSIGHT CARD
        item {
            AmoledCard {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Insights,
                        contentDescription = null,
                        tint = PurpleAccent
                    )
                    Text(
                        text = "Daily Insight",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (dashboard.dailyInsights.isEmpty()) {
                    Text(
                        text = if (dashboard.hasAnyStudyData) {
                            "Complete your first session today to generate factual daily insights."
                        } else {
                            "Step 1: Add a study session or topic. Insights are calculated strictly from your real recorded study logs."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        dashboard.dailyInsights.forEach { insight ->
                            Text(
                                text = "• $insight",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }

    // DIALOGS
    if (showAddSessionDialog) {
        QuickAddSessionDialog(
            onDismiss = { showAddSessionDialog = false },
            onConfirm = { title, subject, startMillis, durationMin, priority ->
                showAddSessionDialog = false
                viewModel.addQuickSession(
                    title = title,
                    subjectName = subject,
                    startMillis = startMillis,
                    durationMinutes = durationMin,
                    priorityScore = priority,
                    onDone = onShowMessage
                )
            }
        )
    }

    if (showAddTopicDialog) {
        QuickAddTopicDialog(
            defaultRevisionOffsetDays = topicDialogDefaultRevOffset,
            onDismiss = { showAddTopicDialog = false },
            onConfirm = { subject, chapter, topic, revisionOffset ->
                showAddTopicDialog = false
                viewModel.addQuickTopic(
                    subjectName = subject,
                    chapterName = chapter,
                    topicTitle = topic,
                    revisionDueOffsetDays = revisionOffset,
                    onDone = onShowMessage
                )
            }
        )
    }

    if (selectedSession != null) {
        SessionDetailDialog(
            session = selectedSession,
            onDismiss = { selectedSessionId = null },
            onStart = {
                selectedSessionId = null
                viewModel.startSession(selectedSession.id, onShowMessage)
            },
            onPause = {
                selectedSessionId = null
                viewModel.pauseSession(selectedSession.id, onShowMessage)
            },
            onResume = {
                selectedSessionId = null
                viewModel.resumeSession(selectedSession.id, onShowMessage)
            },
            onComplete = {
                selectedSessionId = null
                viewModel.completeSession(selectedSession.id, null, onShowMessage)
            },
            onPartialComplete = { mins ->
                selectedSessionId = null
                viewModel.completeSession(selectedSession.id, mins, onShowMessage)
            },
            onReschedule = { shift ->
                selectedSessionId = null
                viewModel.rescheduleSession(selectedSession.id, shift, onShowMessage)
            },
            onSkip = {
                selectedSessionId = null
                viewModel.skipSession(selectedSession.id, onShowMessage)
            },
            onStartFocus = {
                val encoded = FocusTimerEngine.encodeSessionObjective(
                    userObjective = selectedSession.subjectName?.let { "Focused study on $it" }
                        ?: "Deep uninterrupted study",
                    breakIntervalMinutes = 25,
                    interruptionPolicy = "Emergency Only",
                    hideDetailsOnLockScreen = false
                )
                val req = PendingFocusLaunch(
                    title = selectedSession.title,
                    objective = encoded,
                    durationMinutes = selectedSession.plannedDurationMinutes,
                    studySessionId = selectedSession.id,
                    pinScreen = true
                )
                selectedSessionId = null
                startFocusWithPermissionCheck(req)
            },
            onDelete = {
                selectedSessionId = null
                viewModel.deleteSession(selectedSession.id, onShowMessage)
            }
        )
    }

    if (showRevisionQueueDialog) {
        RevisionQueueDialog(
            revisions = dashboard.pendingRevisions,
            onAddRevisionTopic = {
                showRevisionQueueDialog = false
                topicDialogDefaultRevOffset = 0
                showAddTopicDialog = true
            },
            onCompleteRevision = { id -> viewModel.completeRevision(id, onShowMessage) },
            onDismiss = { showRevisionQueueDialog = false }
        )
    }

    if (showNotificationsDialog) {
        NotificationCenterDialog(
            overdueRevisions = dashboard.revisionAlert.overdueCount,
            dueTodayRevisions = dashboard.revisionAlert.dueTodayCount,
            upcomingSessionTitle = dashboard.nextSession?.title,
            upcomingSessionTime = dashboard.nextSession?.let { DateTimeUtils.formatMillisAsTime(it.plannedStartMillis) },
            activeFocusTitle = dashboard.activeFocus?.title,
            remindersEnabled = settings.notificationsEnabled,
            onDismiss = { showNotificationsDialog = false }
        )
    }

    if (showFocusSetupDialog) {
        val defaultTitle = dashboard.activeSession?.title
            ?: dashboard.nextSession?.title
            ?: "Deep Study Session"
        FocusSetupDialog(
            defaultTitle = defaultTitle,
            subjectNames = dashboard.subjectNames,
            focusHistoryCount = state.focusHistory.size,
            defaultSilenceAlerts = settings.focusSilenceNotifications,
            onOpenHistory = {
                showFocusSetupDialog = false
                showFocusHistoryDialog = true
            },
            onLaunchFocus = { title, encodedObjective, durationMin, pinScreen ->
                showFocusSetupDialog = false
                startFocusWithPermissionCheck(
                    PendingFocusLaunch(
                        title = title,
                        objective = encodedObjective,
                        durationMinutes = durationMin,
                        studySessionId = dashboard.activeSession?.id,
                        pinScreen = pinScreen
                    )
                )
            },
            onDismiss = { showFocusSetupDialog = false }
        )
    }

    if (showFocusHistoryDialog) {
        FocusHistoryDialog(
            history = state.focusHistory,
            onDismiss = { showFocusHistoryDialog = false }
        )
    }
}

@Composable
private fun DailyProgressCard(progress: DailyProgressSummary) {
    val sweepFraction = (progress.completionPercent / 100f).coerceIn(0f, 1f)

    AmoledCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(96.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(92.dp)) {
                    val strokeWidth = 10.dp.toPx()
                    val inset = strokeWidth / 2f
                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                    drawArc(
                        color = SurfaceSecondary,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = PurpleAccent,
                        startAngle = -90f,
                        sweepAngle = 360f * sweepFraction,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${progress.completionPercent}%",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "Done",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Daily Progress",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Planned: ${DateTimeUtils.formatMinutes(progress.plannedMinutes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Text(
                    text = "Studied: ${DateTimeUtils.formatMinutes(progress.actualMinutes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PurpleAccent,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Remaining: ${DateTimeUtils.formatMinutes(progress.remainingMinutes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Text(
                    text = "Sessions: ${progress.completedSessions} / ${progress.totalSessions} completed",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusSuccess
                )
            }
        }
    }
}

@Composable
private fun CurrentOrNextSessionCard(
    activeSession: EnrichedSessionItem?,
    nextSession: EnrichedSessionItem?,
    nowMillis: Long,
    onStartSession: (Long) -> Unit,
    onPauseSession: (Long) -> Unit,
    onResumeSession: (Long) -> Unit,
    onCompleteSession: (Long) -> Unit,
    onOpenFocus: () -> Unit,
    onCreateFirstSchedule: () -> Unit
) {
    if (activeSession != null) {
        val baseSec = if (activeSession.actualDurationSeconds > 0L) {
            activeSession.actualDurationSeconds
        } else {
            activeSession.actualDurationMinutes * 60L
        }
        val runningDelta = if (activeSession.status == SessionStatus.RUNNING && activeSession.actualStartMillis != null) {
            ((nowMillis - activeSession.actualStartMillis).coerceAtLeast(0L)) / 1000L
        } else {
            0L
        }
        val elapsedSec = baseSec + runningDelta
        val remainingSec = (activeSession.plannedDurationMinutes * 60L - elapsedSec).coerceAtLeast(0L)

        AmoledCard(borderColor = PurpleAccent) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Current Session",
                    style = MaterialTheme.typography.labelLarge,
                    color = PurpleAccent
                )
                StatusPill(
                    text = activeSession.status.name,
                    accentColor = if (activeSession.status == SessionStatus.RUNNING) StatusSuccess else StatusWarning
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = activeSession.title,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            val hierarchyText = listOfNotNull(
                activeSession.subjectName,
                activeSession.chapterName,
                activeSession.topicTitle
            ).joinToString(" • ")
            if (hierarchyText.isNotBlank()) {
                Text(
                    text = hierarchyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Planned: ${DateTimeUtils.formatMillisAsTime(activeSession.plannedStartMillis)} - " +
                    DateTimeUtils.formatMillisAsTime(activeSession.plannedEndMillis),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = "Elapsed",
                    value = DateTimeUtils.formatDurationSeconds(elapsedSec),
                    modifier = Modifier.weight(1f),
                    accentColor = PurpleAccent
                )
                MetricTile(
                    label = "Remaining",
                    value = DateTimeUtils.formatDurationSeconds(remainingSec),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (activeSession.status == SessionStatus.RUNNING) {
                    OutlinedButton(
                        onClick = { onPauseSession(activeSession.id) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Pause, contentDescription = null, tint = StatusWarning)
                        Text(" Pause", color = TextPrimary)
                    }
                } else {
                    Button(
                        onClick = { onResumeSession(activeSession.id) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Text(" Resume")
                    }
                }
                Button(
                    onClick = { onCompleteSession(activeSession.id) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess, contentColor = TextPrimary)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                    Text(" Complete")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onOpenFocus,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, tint = PurpleAccent)
                Text("  Open Full-Screen Focus Mode", color = PurpleAccent)
            }
        }
    } else if (nextSession != null) {
        AmoledCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Next Scheduled Session",
                    style = MaterialTheme.typography.labelLarge,
                    color = PurpleAccent
                )
                StatusPill(text = DateTimeUtils.formatMillisAsTime(nextSession.plannedStartMillis))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = nextSession.title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            if (nextSession.subjectName != null) {
                Text(
                    text = nextSession.subjectName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onStartSession(nextSession.id) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Text(" Start Session")
                }
                OutlinedButton(
                    onClick = onOpenFocus,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Focus Mode", color = TextPrimary) }
            }
        }
    } else {
        AmoledCard {
            Text(
                text = "Current Session",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "No active or upcoming session scheduled for today yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onCreateFirstSchedule,
                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Text("  Schedule Session Now")
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = SurfacePrimary,
        border = BorderStroke(1.dp, SurfaceBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = PurpleAccent)
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TimelineSessionCard(
    session: EnrichedSessionItem,
    onClick: () -> Unit
) {
    val (statusColor, borderColor) = sessionVisualStyle(session.status)

    AmoledCard(
        borderColor = borderColor,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${DateTimeUtils.formatMillisAsTime(session.plannedStartMillis)} - " +
                    DateTimeUtils.formatMillisAsTime(session.plannedEndMillis),
                style = MaterialTheme.typography.labelLarge,
                color = statusColor
            )
            StatusPill(
                text = session.status.name.replace("_", " "),
                accentColor = statusColor,
                backgroundColor = statusColor.copy(alpha = 0.14f)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = session.title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary
        )
        val details = listOfNotNull(
            session.subjectName,
            session.topicTitle,
            "Priority ${session.priorityScore}"
        ).joinToString(" • ")
        Text(
            text = details,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Planned: ${DateTimeUtils.formatMinutes(session.plannedDurationMinutes)}  |  Actual: ${DateTimeUtils.formatMinutes(session.actualDurationMinutes)}",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
    }
}

private fun sessionVisualStyle(status: SessionStatus): Pair<Color, Color> = when (status) {
    SessionStatus.UPCOMING -> TextSecondary to SurfaceBorder
    SessionStatus.READY -> PurpleAccent to PurpleAccent.copy(alpha = 0.45f)
    SessionStatus.RUNNING -> StatusSuccess to PurpleAccent
    SessionStatus.PAUSED -> StatusWarning to StatusWarning.copy(alpha = 0.55f)
    SessionStatus.COMPLETED -> StatusSuccess to StatusSuccess.copy(alpha = 0.45f)
    SessionStatus.PARTIALLY_COMPLETED -> StatusWarning to StatusWarning.copy(alpha = 0.40f)
    SessionStatus.MISSED -> StatusError to StatusError.copy(alpha = 0.55f)
    SessionStatus.RESCHEDULED -> Color(0xFF38BDF8) to Color(0xFF38BDF8).copy(alpha = 0.45f)
    SessionStatus.SKIPPED -> TextMuted to SurfaceBorder
}

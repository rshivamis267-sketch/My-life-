package com.mylife.ai.focus

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mylife.ai.MyLifeApplication
import com.mylife.ai.data.database.entity.FocusSessionEntity
import com.mylife.ai.domain.model.FocusState
import com.mylife.ai.ui.components.AmoledCard
import com.mylife.ai.ui.components.MetricTile
import com.mylife.ai.ui.components.StatusPill
import com.mylife.ai.ui.theme.AmoledBlack
import com.mylife.ai.ui.theme.MyLifeTheme
import com.mylife.ai.ui.theme.PurpleAccent
import com.mylife.ai.ui.theme.PurpleContainer
import com.mylife.ai.ui.theme.StatusError
import com.mylife.ai.ui.theme.StatusSuccess
import com.mylife.ai.ui.theme.StatusWarning
import com.mylife.ai.ui.theme.SurfaceBorder
import com.mylife.ai.ui.theme.SurfacePrimary
import com.mylife.ai.ui.theme.SurfaceSecondary
import com.mylife.ai.ui.theme.TextPrimary
import com.mylife.ai.ui.theme.TextSecondary
import com.mylife.ai.utils.DateTimeUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class FocusCompletionSummary(
    val title: String,
    val plannedSeconds: Long,
    val activeSeconds: Long,
    val pausedSeconds: Long,
    val completionPercent: Int,
    val completedGoal: Boolean,
    val exitReason: String
)

class FocusModeActivity : FragmentActivity() {

    private var screenPinRequested = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )
        hideSystemBars()

        screenPinRequested = intent.getBooleanExtra(EXTRA_PIN_SCREEN, false)
        val repository = (application as MyLifeApplication).container.repository

        setContent {
            MyLifeTheme {
                val activeFocus by repository
                    .observeActiveFocusSession()
                    .collectAsStateWithLifecycle(initialValue = null)
                val scope = rememberCoroutineScope()

                var showUnlockOptions by remember { mutableStateOf(false) }
                var showLockInfoDialog by remember { mutableStateOf(false) }
                var breakEndMillis by remember { mutableStateOf<Long?>(null) }
                var completionSummary by remember { mutableStateOf<FocusCompletionSummary?>(null) }
                var capability by remember { mutableStateOf(FocusRestrictionManager.inspectCapabilities(this)) }

                LaunchedEffect(screenPinRequested) {
                    if (screenPinRequested && !isInLockTaskMode()) {
                        runCatching { startLockTask() }
                        delay(400L)
                        capability = FocusRestrictionManager.inspectCapabilities(this@FocusModeActivity)
                    }
                }

                // Prevent accidental Back press while focusing
                BackHandler(enabled = completionSummary == null) {
                    requestUnlockAuthentication {
                        showUnlockOptions = true
                    }
                }

                if (completionSummary != null) {
                    FocusCompletionScreen(
                        summary = completionSummary!!,
                        onFinish = { finish() }
                    )
                } else {
                    FocusModeFullScreenContent(
                        focus = activeFocus,
                        capability = capability,
                        breakEndMillis = breakEndMillis,
                        onShowLockInfo = { showLockInfoDialog = true },
                        onToggleScreenPin = {
                            if (isInLockTaskMode()) {
                                runCatching { stopLockTask() }
                            } else {
                                runCatching { startLockTask() }
                            }
                            capability = FocusRestrictionManager.inspectCapabilities(this@FocusModeActivity)
                        },
                        onPause = {
                            scope.launch { repository.pauseActiveFocus() }
                        },
                        onResume = {
                            breakEndMillis = null
                            scope.launch { repository.resumeActiveFocus() }
                        },
                        onUnlockClick = {
                            requestUnlockAuthentication {
                                showUnlockOptions = true
                            }
                        },
                        onEmergencyExit = {
                            val current = activeFocus
                            val metrics = current?.let { FocusTimerEngine.computeLiveMetrics(it, System.currentTimeMillis()) }
                            scope.launch {
                                repository.endActiveFocus(completed = false, reason = "Emergency Exit")
                                releaseLockAndStopService()
                                if (current != null && metrics != null) {
                                    completionSummary = FocusCompletionSummary(
                                        title = current.title,
                                        plannedSeconds = metrics.totalPlannedSeconds,
                                        activeSeconds = metrics.elapsedActiveSeconds,
                                        pausedSeconds = metrics.pausedSeconds,
                                        completionPercent = metrics.completionPercent,
                                        completedGoal = false,
                                        exitReason = "Emergency Exit"
                                    )
                                } else {
                                    finish()
                                }
                            }
                        }
                    )
                }

                if (showLockInfoDialog) {
                    AlertDialog(
                        onDismissRequest = { showLockInfoDialog = false },
                        containerColor = SurfacePrimary,
                        title = { Text("Focus Lock Capabilities (Mode A / B)", color = TextPrimary) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(capability.summary, style = MaterialTheme.typography.bodyMedium, color = PurpleAccent)
                                Text(
                                    "Mode A (App-Level Lock): Works on every Android phone using full-screen focus lock + Android Screen Pinning.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    "Mode B (Managed Device Kiosk): Full system-wide app restriction requires Android Device Owner provisioning. Emergency calls & exit remain accessible.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showLockInfoDialog = false }) {
                                Text("Got It", color = PurpleAccent)
                            }
                        }
                    )
                }

                if (showUnlockOptions) {
                    UnlockChoiceDialog(
                        onResume = {
                            showUnlockOptions = false
                            breakEndMillis = null
                            scope.launch { repository.resumeActiveFocus() }
                        },
                        onFiveMinBreak = {
                            showUnlockOptions = false
                            breakEndMillis = System.currentTimeMillis() + 5 * 60_000L
                            scope.launch { repository.pauseActiveFocus() }
                        },
                        onExitAndComplete = { completed ->
                            showUnlockOptions = false
                            val current = activeFocus
                            val metrics = current?.let { FocusTimerEngine.computeLiveMetrics(it, System.currentTimeMillis()) }
                            val reason = if (completed) "Completed Focus Session" else "Unlocked & Exited"
                            scope.launch {
                                repository.endActiveFocus(completed = completed, reason = reason)
                                releaseLockAndStopService()
                                if (current != null && metrics != null) {
                                    completionSummary = FocusCompletionSummary(
                                        title = current.title,
                                        plannedSeconds = metrics.totalPlannedSeconds,
                                        activeSeconds = metrics.elapsedActiveSeconds,
                                        pausedSeconds = metrics.pausedSeconds,
                                        completionPercent = metrics.completionPercent,
                                        completedGoal = completed || metrics.isGoalReached,
                                        exitReason = reason
                                    )
                                } else {
                                    finish()
                                }
                            }
                        },
                        onDismiss = { showUnlockOptions = false }
                    )
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    private fun isInLockTaskMode(): Boolean {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
    }

    private fun releaseLockAndStopService() {
        runCatching {
            if (isInLockTaskMode()) stopLockTask()
        }
        FocusTimerService.stop(this)
    }

    private fun requestUnlockAuthentication(onAuthenticated: () -> Unit) {
        val biometricManager = BiometricManager.from(this)
        val executor = ContextCompat.getMainExecutor(this)

        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onAuthenticated()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (errorCode == BiometricPrompt.ERROR_NO_BIOMETRICS ||
                    errorCode == BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL ||
                    errorCode == BiometricPrompt.ERROR_HW_UNAVAILABLE ||
                    errorCode == BiometricPrompt.ERROR_HW_NOT_PRESENT ||
                    errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON
                ) {
                    onAuthenticated()
                }
            }
        }

        val prompt = BiometricPrompt(this, executor, callback)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            if (biometricManager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS) {
                val info = BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Unlock Focus Mode")
                    .setSubtitle("Verify to unlock or exit MYLIFE AI Focus Mode")
                    .setAllowedAuthenticators(authenticators)
                    .build()
                prompt.authenticate(info)
            } else {
                onAuthenticated()
            }
        } else {
            val canBio = biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            if (canBio == BiometricManager.BIOMETRIC_SUCCESS) {
                val info = BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Unlock Focus Mode")
                    .setSubtitle("Verify to unlock MYLIFE AI Focus Mode")
                    .setNegativeButtonText("Confirm Without Biometric")
                    .build()
                prompt.authenticate(info)
            } else {
                onAuthenticated()
            }
        }
    }

    companion object {
        private const val EXTRA_PIN_SCREEN = "extra_pin_screen"

        fun launch(context: Context, pinScreen: Boolean = false) {
            val intent = Intent(context, FocusModeActivity::class.java).apply {
                putExtra(EXTRA_PIN_SCREEN, pinScreen)
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            context.startActivity(intent)
        }
    }
}

@Composable
private fun FocusModeFullScreenContent(
    focus: FocusSessionEntity?,
    capability: FocusLockCapability,
    breakEndMillis: Long?,
    onShowLockInfo: () -> Unit,
    onToggleScreenPin: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onUnlockClick: () -> Unit,
    onEmergencyExit: () -> Unit
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(focus?.id, focus?.status, breakEndMillis) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .padding(horizontal = 20.dp, vertical = 26.dp)
    ) {
        if (focus == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("No Active Focus Session", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Button(
                    onClick = onEmergencyExit,
                    colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
                ) { Text("Return to Home") }
            }
            return
        }

        val metrics = FocusTimerEngine.computeLiveMetrics(focus, nowMillis)
        val cleanObjective = FocusTimerEngine.cleanDisplayObjective(focus.objective)
        val isPrivateLock = FocusTimerEngine.isLockScreenPrivacyEnabled(focus.objective)
        val breakRemainingSec = breakEndMillis?.let { ((it - nowMillis).coerceAtLeast(0L)) / 1000L }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Branding & Mode A/B Status
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = PurpleAccent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "MYLIFE AI  |  FOCUS MODE ${if (focus.status == FocusState.PAUSED) "PAUSED" else "ACTIVE"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = PurpleAccent
                    )
                }
                Text(
                    text = focus.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = cleanObjective,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable(onClick = onShowLockInfo)
                ) {
                    StatusPill(
                        text = if (capability.isCurrentlyPinned) "Mode A: Screen Pinned" else "Mode A: App Focus Lock",
                        accentColor = if (capability.isCurrentlyPinned) StatusSuccess else PurpleAccent
                    )
                    Icon(Icons.Rounded.Info, contentDescription = "Lock Info", tint = TextSecondary, modifier = Modifier.size(16.dp))
                }
            }

            // LIVE 5-MINUTE BREAK CARD (WHEN ON BREAK)
            if (breakRemainingSec != null && focus.status == FocusState.PAUSED) {
                Spacer(modifier = Modifier.height(12.dp))
                AmoledCard(containerColor = PurpleContainer, borderColor = StatusWarning) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, tint = StatusWarning)
                            Column {
                                Text("5-Minute Break Active", style = MaterialTheme.typography.titleMedium, color = StatusWarning)
                                Text(
                                    text = if (breakRemainingSec > 0L) {
                                        "Break ends in ${DateTimeUtils.formatDurationSeconds(breakRemainingSec)}"
                                    } else {
                                        "Break complete! Ready to resume."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                        TextButton(onClick = onResume) {
                            Text("Resume", color = StatusSuccess, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Large High-Contrast AMOLED Progress Ring
            Box(
                modifier = Modifier.size(224.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(214.dp)) {
                    val strokeWidth = 14.dp.toPx()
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
                        color = when {
                            metrics.isGoalReached -> StatusSuccess
                            focus.status == FocusState.PAUSED -> StatusWarning
                            else -> PurpleAccent
                        },
                        startAngle = -90f,
                        sweepAngle = 360f * metrics.progressFraction,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = DateTimeUtils.formatDurationSeconds(metrics.remainingSeconds),
                        fontSize = 33.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = if (metrics.isGoalReached) "GOAL REACHED" else "REMAINING",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (metrics.isGoalReached) StatusSuccess else TextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${metrics.completionPercent}% Completed",
                        style = MaterialTheme.typography.labelLarge,
                        color = PurpleAccent
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Detailed Live Progress Card
            AmoledCard {
                LinearProgressIndicator(
                    progress = { metrics.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    color = if (metrics.isGoalReached) StatusSuccess else PurpleAccent,
                    trackColor = SurfaceSecondary,
                    strokeCap = StrokeCap.Round
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricTile(
                        label = "Total Planned",
                        value = DateTimeUtils.formatDurationSeconds(metrics.totalPlannedSeconds),
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Active Focus",
                        value = DateTimeUtils.formatDurationSeconds(metrics.elapsedActiveSeconds),
                        modifier = Modifier.weight(1f),
                        accentColor = PurpleAccent
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Start: ${DateTimeUtils.formatMillisAsTime(focus.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "Est. End: ${DateTimeUtils.formatMillisAsTime(metrics.estimatedEndMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = buildString {
                        if (metrics.nextBreakCountdownMinutes > 0) {
                            append("Next Break: ${metrics.nextBreakCountdownMinutes}m  •  ")
                        }
                        append("Paused: ${DateTimeUtils.formatDurationSeconds(metrics.pausedSeconds)}  •  ")
                        append(if (isPrivateLock) "Lock Privacy: ON" else "Lock Screen: Public")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusSuccess
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Controls
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (focus.status == FocusState.PAUSED) {
                        Button(
                            onClick = onResume,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Text(" Resume")
                        }
                    } else {
                        OutlinedButton(
                            onClick = onPause,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, SurfaceBorder)
                        ) {
                            Icon(Icons.Rounded.Pause, contentDescription = null, tint = StatusWarning)
                            Text(" Pause", color = TextPrimary)
                        }
                    }

                    OutlinedButton(
                        onClick = onToggleScreenPin,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, PurpleAccent.copy(alpha = 0.6f))
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = PurpleAccent)
                        Text(
                            text = if (capability.isCurrentlyPinned) " Unpin" else " Pin Lock",
                            color = TextPrimary
                        )
                    }
                }

                Button(
                    onClick = onUnlockClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PurpleAccent,
                        contentColor = TextPrimary
                    )
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null)
                    Text("  Unlock & Exit Focus Mode", style = MaterialTheme.typography.titleMedium)
                }

                TextButton(
                    onClick = onEmergencyExit,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = "Emergency Exit",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusError.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

@Composable
private fun FocusCompletionScreen(
    summary: FocusCompletionSummary,
    onFinish: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        AmoledCard(borderColor = if (summary.completedGoal) StatusSuccess else PurpleAccent) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = if (summary.completedGoal) StatusSuccess else PurpleAccent,
                    modifier = Modifier.size(56.dp)
                )
                Text(
                    text = if (summary.completedGoal) "Focus Session Completed" else "Focus Session Saved",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = summary.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = PurpleAccent,
                    textAlign = TextAlign.Center
                )
                StatusPill(
                    text = "${summary.completionPercent}% Achieved • ${summary.exitReason}",
                    accentColor = if (summary.completedGoal) StatusSuccess else StatusWarning
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricTile(
                        label = "Active Focus",
                        value = DateTimeUtils.formatDurationSeconds(summary.activeSeconds),
                        modifier = Modifier.weight(1f),
                        accentColor = StatusSuccess
                    )
                    MetricTile(
                        label = "Paused Time",
                        value = DateTimeUtils.formatDurationSeconds(summary.pausedSeconds),
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "Planned Goal: ${DateTimeUtils.formatDurationSeconds(summary.plannedSeconds)} • Logged to Focus History",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = onFinish,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
                ) {
                    Text("Done • Back to MYLIFE AI", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun UnlockChoiceDialog(
    onResume: () -> Unit,
    onFiveMinBreak: () -> Unit,
    onExitAndComplete: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text("Focus Mode Unlocked", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Choose how to proceed with your current focus session:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Button(
                    onClick = onResume,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
                ) { Text("A. Resume Focus Mode") }
                OutlinedButton(
                    onClick = onFiveMinBreak,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("B. Take a 5-Minute Break", color = StatusWarning) }
                Button(
                    onClick = { onExitAndComplete(true) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess, contentColor = TextPrimary)
                ) { Text("C. Complete & Exit Focus Mode") }
                TextButton(
                    onClick = { onExitAndComplete(false) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Exit Early (Save Progress)", color = StatusError) }
            }
        },
        confirmButton = {}
    )
}

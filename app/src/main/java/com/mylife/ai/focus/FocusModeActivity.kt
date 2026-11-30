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
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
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

class FocusModeActivity : FragmentActivity() {

    private var screenPinRequested = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Show full Focus Mode details directly over the lock screen without unlocking the phone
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
                var isPinned by remember { mutableStateOf(isInLockTaskMode()) }

                // Optional Screen Pinning (official Android app-level lock)
                LaunchedEffect(screenPinRequested) {
                    if (screenPinRequested && !isInLockTaskMode()) {
                        runCatching { startLockTask() }
                        delay(400L)
                        isPinned = isInLockTaskMode()
                    }
                }

                // Prevent accidental Back press from exiting Focus Mode
                BackHandler(enabled = true) {
                    requestUnlockAuthentication {
                        showUnlockOptions = true
                    }
                }

                FocusModeFullScreenContent(
                    focus = activeFocus,
                    isScreenPinned = isPinned,
                    onToggleScreenPin = {
                        if (isInLockTaskMode()) {
                            runCatching { stopLockTask() }
                        } else {
                            runCatching { startLockTask() }
                        }
                        isPinned = isInLockTaskMode()
                    },
                    onPause = {
                        scope.launch { repository.pauseActiveFocus() }
                    },
                    onResume = {
                        scope.launch { repository.resumeActiveFocus() }
                    },
                    onUnlockClick = {
                        requestUnlockAuthentication {
                            showUnlockOptions = true
                        }
                    },
                    onEmergencyExit = {
                        scope.launch {
                            repository.endActiveFocus(completed = false, reason = "Emergency Exit")
                            releaseLockAndFinish()
                        }
                    }
                )

                if (showUnlockOptions) {
                    UnlockChoiceDialog(
                        onResume = { showUnlockOptions = false },
                        onFiveMinBreak = {
                            showUnlockOptions = false
                            scope.launch { repository.pauseActiveFocus() }
                        },
                        onExitAndComplete = { completed ->
                            showUnlockOptions = false
                            scope.launch {
                                repository.endActiveFocus(
                                    completed = completed,
                                    reason = if (completed) "Completed Focus Session" else "Unlocked & Exited"
                                )
                                releaseLockAndFinish()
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

    private fun releaseLockAndFinish() {
        runCatching {
            if (isInLockTaskMode()) stopLockTask()
        }
        FocusTimerService.stop(this)
        finish()
    }

    private fun requestUnlockAuthentication(onAuthenticated: () -> Unit) {
        val biometricManager = BiometricManager.from(this)
        val executor = ContextCompat.getMainExecutor(this)

        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onAuthenticated()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                // Allow fallback confirmation dialog if user cancels or device has no enrolled lock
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
    isScreenPinned: Boolean,
    onToggleScreenPin: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onUnlockClick: () -> Unit,
    onEmergencyExit: () -> Unit
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(focus?.id, focus?.status) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .padding(horizontal = 20.dp, vertical = 28.dp)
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
                ) {
                    Text("Return to Home")
                }
            }
            return
        }

        val runningDelta = if (focus.status == FocusState.ACTIVE) {
            ((nowMillis - focus.startedAtMillis).coerceAtLeast(0L)) / 1000L
        } else {
            0L
        }
        val elapsedSec = focus.activeDurationSeconds + runningDelta
        val remainingSec = (focus.plannedDurationSeconds - elapsedSec).coerceAtLeast(0L)
        val fraction = if (focus.plannedDurationSeconds > 0L) {
            (elapsedSec.toFloat() / focus.plannedDurationSeconds.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val percent = (fraction * 100f).toInt()
        val plannedEndMillis = focus.createdAt + (focus.plannedDurationSeconds * 1000L)
        val nextBreakMin = ((25 * 60 - (elapsedSec % (25 * 60))) / 60).coerceAtLeast(1)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Branding & Lock Status
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = PurpleAccent,
                        modifier = Modifier.size(18.dp)
                    )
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
                    text = focus.objective,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                StatusPill(
                    text = if (isScreenPinned) "Screen Lock: PINNED" else "Lock-Screen Visible Mode Active",
                    accentColor = if (isScreenPinned) StatusSuccess else PurpleAccent
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Large High-Contrast AMOLED Progress Ring
            Box(
                modifier = Modifier.size(230.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(220.dp)) {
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
                        color = if (focus.status == FocusState.PAUSED) StatusWarning else PurpleAccent,
                        startAngle = -90f,
                        sweepAngle = 360f * fraction,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = DateTimeUtils.formatDurationSeconds(remainingSec),
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "REMAINING",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$percent% Completed",
                        style = MaterialTheme.typography.labelLarge,
                        color = PurpleAccent
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Detailed Live Progress Card
            AmoledCard {
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    color = PurpleAccent,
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
                        value = DateTimeUtils.formatDurationSeconds(focus.plannedDurationSeconds),
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Completed",
                        value = DateTimeUtils.formatDurationSeconds(elapsedSec),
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
                        text = "Target End: ${DateTimeUtils.formatMillisAsTime(plannedEndMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Next Break Countdown: $nextBreakMin min  •  Visible on Lock Screen",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusSuccess
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Controls: Pause/Resume, Screen Pin Lock, Unlock & Exit, Emergency Exit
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
                            text = if (isScreenPinned) " Unpin" else " Lock Screen",
                            color = TextPrimary
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PurpleContainer,
                    border = BorderStroke(1.dp, PurpleAccent),
                    modifier = Modifier.fillMaxWidth()
                ) {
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
                }

                TextButton(
                    onClick = onEmergencyExit,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = "Emergency Exit",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusError.copy(alpha = 0.8f)
                    )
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
                    text = "What would you like to do with your current focus session?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Button(
                    onClick = onResume,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
                ) {
                    Text("A. Resume Focus Mode")
                }
                OutlinedButton(
                    onClick = onFiveMinBreak,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("B. Take a 5-Minute Break (Pause)", color = StatusWarning)
                }
                Button(
                    onClick = { onExitAndComplete(true) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess, contentColor = TextPrimary)
                ) {
                    Text("C. Complete & Exit Focus Mode")
                }
                TextButton(
                    onClick = { onExitAndComplete(false) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Exit Early (Save Progress)", color = StatusError)
                }
            }
        },
        confirmButton = {}
    )
}

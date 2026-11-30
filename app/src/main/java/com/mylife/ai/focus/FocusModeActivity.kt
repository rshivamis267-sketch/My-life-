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
import androidx.compose.material.icons.rounded.PushPin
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
import com.mylife.ai.domain.model.ActiveFocusSummary
import com.mylife.ai.domain.model.FocusState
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

    private val repository by lazy {
        (application as MyLifeApplication).container.repository
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        configureLockScreenVisibility()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )
        applyFullScreenImmersive()
        FocusModeService.start(this)

        setContent {
            MyLifeTheme {
                val activeFocus by repository.observeActiveFocusSummary()
                    .collectAsStateWithLifecycle(initialValue = null)
                val scope = rememberCoroutineScope()

                var showUnlockOptions by remember { mutableStateOf(false) }
                var noticeBanner by remember { mutableStateOf<String?>(null) }
                var isPinned by remember { mutableStateOf(isAppInLockTaskMode()) }

                // Prevent accidental Back navigation while Focus Mode is active
                BackHandler(enabled = true) {
                    noticeBanner = "Focus Lock Active — tap Unlock & Exit button below to leave."
                }

                // Clear notice automatically after 3 seconds
                LaunchedEffect(noticeBanner) {
                    if (noticeBanner != null) {
                        delay(3_000L)
                        noticeBanner = null
                    }
                }

                FullScreenFocusUi(
                    activeFocus = activeFocus,
                    isPinned = isPinned,
                    noticeBanner = noticeBanner,
                    onTogglePause = { session ->
                        scope.launch {
                            if (session.status == FocusState.ACTIVE) {
                                repository.pauseActiveFocus()
                            } else {
                                repository.resumeActiveFocus()
                            }
                        }
                    },
                    onToggleScreenPin = {
                        if (isAppInLockTaskMode()) {
                            runCatching { stopLockTask() }
                            isPinned = false
                            noticeBanner = "Screen unpinned."
                        } else {
                            runCatching { startLockTask() }
                                .onSuccess {
                                    isPinned = true
                                    noticeBanner = "Screen Lock Pinned — Android will keep Focus Mode on top."
                                }
                                .onFailure {
                                    noticeBanner = "Enable Screen Pinning in Android Security Settings for strict app lock."
                                }
                        }
                    },
                    onUnlockRequested = {
                        verifyDeviceAuthThen {
                            showUnlockOptions = true
                        }
                    }
                )

                if (showUnlockOptions) {
                    UnlockChoiceDialog(
                        onResumeFocus = {
                            showUnlockOptions = false
                            scope.launch { repository.resumeActiveFocus() }
                        },
                        onTakeFiveMinuteBreak = {
                            showUnlockOptions = false
                            scope.launch { repository.pauseActiveFocus() }
                            noticeBanner = "Session paused for a 5-minute break."
                        },
                        onExitAndComplete = { completed ->
                            showUnlockOptions = false
                            runCatching { stopLockTask() }
                            scope.launch {
                                repository.endActiveFocus(
                                    completed = completed,
                                    reason = if (completed) "Completed in Full Focus Mode" else "Unlocked & Exited"
                                )
                                FocusModeService.stop(this@FocusModeActivity)
                                finish()
                            }
                        },
                        onDismiss = { showUnlockOptions = false }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyFullScreenImmersive()
    }

    private fun configureLockScreenVisibility() {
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
    }

    private fun applyFullScreenImmersive() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    private fun isAppInLockTaskMode(): Boolean {
        val am = getSystemService(ActivityManager::class.java) ?: return false
        return am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
    }

    private fun verifyDeviceAuthThen(onVerified: () -> Unit) {
        val biometricManager = BiometricManager.from(this)
        val canAuth = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            biometricManager.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            ) == BiometricManager.BIOMETRIC_SUCCESS
        } else {
            @Suppress("DEPRECATION")
            biometricManager.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
        }

        if (!canAuth) {
            onVerified()
            return
        }

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onVerified()
                }
            }
        )

        val promptInfo = runCatching {
            val builder = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock MYLIFE AI Focus Mode")
                .setSubtitle("Verify your identity to unlock or exit Focus Mode")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
            } else {
                @Suppress("DEPRECATION")
                builder.setDeviceCredentialAllowed(true)
            }
            builder.build()
        }.getOrNull()

        if (promptInfo != null) {
            runCatching { prompt.authenticate(promptInfo) }.onFailure { onVerified() }
        } else {
            onVerified()
        }
    }

    companion object {
        fun launch(context: Context) {
            val intent = Intent(context, FocusModeActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            context.startActivity(intent)
        }
    }
}

@Composable
private fun FullScreenFocusUi(
    activeFocus: ActiveFocusSummary?,
    isPinned: Boolean,
    noticeBanner: String?,
    onTogglePause: (ActiveFocusSummary) -> Unit,
    onToggleScreenPin: () -> Unit,
    onUnlockRequested: () -> Unit
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(activeFocus?.status) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val session = activeFocus
    val runningDelta = if (session != null && session.status == FocusState.ACTIVE) {
        ((nowMillis - session.startedAtMillis).coerceAtLeast(0L)) / 1000L
    } else {
        0L
    }
    val totalPlannedSec = session?.plannedDurationSeconds ?: 0L
    val elapsedSec = (session?.activeDurationSeconds ?: 0L) + runningDelta
    val remainingSec = (totalPlannedSec - elapsedSec).coerceAtLeast(0L)
    val progressFraction = if (totalPlannedSec > 0L) {
        (elapsedSec.toFloat() / totalPlannedSec.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val progressPercent = (progressFraction * 100f).toInt()
    val nextBreakMin = (45 - ((elapsedSec / 60L) % 45)).coerceAtLeast(1L)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .padding(horizontal = 20.dp, vertical = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // HEADER
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = PurpleAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "MYLIFE AI",
                        style = MaterialTheme.typography.labelLarge,
                        color = PurpleAccent
                    )
                }

                StatusPill(
                    text = when (session?.status) {
                        FocusState.PAUSED -> "FOCUS MODE PAUSED"
                        FocusState.ACTIVE -> "FOCUS MODE ACTIVE"
                        else -> "FOCUS SESSION ENDED"
                    },
                    accentColor = when (session?.status) {
                        FocusState.PAUSED -> StatusWarning
                        FocusState.ACTIVE -> StatusSuccess
                        else -> TextSecondary
                    }
                )

                Text(
                    text = session?.title ?: "No Active Focus Session",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )

                if (!session?.objective.isNullOrBlank()) {
                    Text(
                        text = session!!.objective,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // LARGE PURPLE PROGRESS RING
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
                        color = PurpleAccent,
                        startAngle = -90f,
                        sweepAngle = 360f * progressFraction,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "REMAINING",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = DateTimeUtils.formatDurationSeconds(remainingSec),
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "$progressPercent% Completed",
                        style = MaterialTheme.typography.labelLarge,
                        color = PurpleAccent
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // HORIZONTAL PROGRESS BAR + LIVE METRICS
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    color = PurpleAccent,
                    trackColor = SurfaceSecondary,
                    strokeCap = StrokeCap.Round
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = "Total Planned",
                        value = DateTimeUtils.formatDurationSeconds(totalPlannedSec),
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Completed",
                        value = DateTimeUtils.formatDurationSeconds(elapsedSec),
                        modifier = Modifier.weight(1f),
                        accentColor = PurpleAccent
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = "Next Break",
                        value = "$nextBreakMin min",
                        modifier = Modifier.weight(1f),
                        accentColor = StatusSuccess
                    )
                    MetricTile(
                        label = "Planned End",
                        value = if (session != null) {
                            DateTimeUtils.formatMillisAsTime(
                                nowMillis + (remainingSec * 1_000L)
                            )
                        } else {
                            "--:--"
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (noticeBanner != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = PurpleContainer,
                        border = BorderStroke(1.dp, PurpleAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = noticeBanner,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // CONTROLS (PAUSE / PIN SCREEN / UNLOCK & EXIT)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (session != null) {
                        OutlinedButton(
                            onClick = { onTogglePause(session) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, SurfaceBorder)
                        ) {
                            Icon(
                                imageVector = if (session.status == FocusState.ACTIVE) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = PurpleAccent
                            )
                            Text(
                                text = if (session.status == FocusState.ACTIVE) " Pause" else " Resume",
                                color = TextPrimary
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onToggleScreenPin,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (isPinned) PurpleAccent else SurfaceBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = null,
                            tint = if (isPinned) StatusSuccess else PurpleAccent
                        )
                        Text(
                            text = if (isPinned) " Locked" else " Lock Screen",
                            color = TextPrimary
                        )
                    }
                }

                Button(
                    onClick = onUnlockRequested,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PurpleAccent,
                        contentColor = TextPrimary
                    )
                ) {
                    Icon(imageVector = Icons.Rounded.LockOpen, contentDescription = null)
                    Text(
                        text = "  Unlock & Exit Focus Mode",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun UnlockChoiceDialog(
    onResumeFocus: () -> Unit,
    onTakeFiveMinuteBreak: () -> Unit,
    onExitAndComplete: (completed: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text("Focus Mode Unlocked", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Choose what you would like to do with your current study session:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Button(
                    onClick = onResumeFocus,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
                ) {
                    Text("A. Resume Focus Mode")
                }
                OutlinedButton(
                    onClick = onTakeFiveMinuteBreak,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("B. Take a 5-Minute Break", color = StatusWarning)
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
                    Text("Emergency / Early Exit", color = StatusError)
                }
            }
        },
        confirmButton = {}
    )
}

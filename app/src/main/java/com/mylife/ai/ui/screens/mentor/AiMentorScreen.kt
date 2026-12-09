package com.mylife.ai.ui.screens.mentor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mylife.ai.notifications.PreSessionReminderScheduler
import com.mylife.ai.ui.components.AmoledCard
import com.mylife.ai.ui.components.StatusPill
import com.mylife.ai.ui.theme.PurpleAccent
import com.mylife.ai.ui.theme.PurpleContainer
import com.mylife.ai.ui.theme.StatusSuccess
import com.mylife.ai.ui.theme.StatusWarning
import com.mylife.ai.ui.theme.SurfaceBorder
import com.mylife.ai.ui.theme.SurfacePrimary
import com.mylife.ai.ui.theme.SurfaceSecondary
import com.mylife.ai.ui.theme.TextPrimary
import com.mylife.ai.ui.theme.TextSecondary
import com.mylife.ai.utils.DateTimeUtils

private val mentorQuickCommands = listOf(
    "Plan my day",
    "Rescue my day",
    "What should I study now?",
    "Why is this topic important?",
    "Reduce today's workload",
    "Prepare my revision",
    "Analyze my weak areas",
    "Optimize next week",
    "Show my missed sessions",
    "Show my weakest topics",
    "I have only 2 hours today",
    "I could not follow yesterday's timetable"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiMentorScreen(
    viewModel: AiMentorViewModel,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val coach by viewModel.coachState.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val actionHistory by viewModel.actionHistory.collectAsStateWithLifecycle()
    var inputText by rememberSaveable { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        // HEADER
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = PurpleAccent)
                Column {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("AI Mentor", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                        StatusPill(
                            text = if (coach.isCloudAiConfigured) "Hybrid AI" else "Offline",
                            accentColor = if (coach.isCloudAiConfigured) StatusSuccess else PurpleAccent
                        )
                    }
                    Text(
                        text = "Deterministic Scheduler • Coach & Recovery Engine",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = TextPrimary)
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // ANTI-OVERPLANNING WARNING BANNER
            if (snapshot.overplanningAudit.isOverplanned) {
                item {
                    AmoledCard(borderColor = StatusWarning.copy(alpha = 0.7f)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(18.dp))
                            Text("Anti-Overplanning Alert", style = MaterialTheme.typography.titleMedium, color = StatusWarning)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        snapshot.overplanningAudit.warnings.forEach { warn ->
                            Text("• $warn", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                    }
                }
            }

            // A. ANTI-PROCRASTINATION 5-MIN PROTOCOL CARD
            if (coach.antiProcrastinationNudges.isNotEmpty()) {
                item {
                    val nudge = coach.antiProcrastinationNudges.first()
                    AmoledCard(borderColor = PurpleAccent.copy(alpha = 0.65f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Anti-Procrastination 5-Min Starter", style = MaterialTheme.typography.labelLarge, color = PurpleAccent)
                            StatusPill(text = "Break Inertia")
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(nudge.fiveMinuteStarter, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Text(nudge.reason, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }

            // B. DOMINO EFFECT PREDICTOR ALERT
            if (coach.dominoSummary != null) {
                item {
                    AmoledCard(borderColor = StatusWarning.copy(alpha = 0.55f)) {
                        Text("Domino Effect Predictor", style = MaterialTheme.typography.labelLarge, color = StatusWarning)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(coach.dominoSummary!!, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                }
            }

            // C. TOMORROW PROTECTION SYSTEM + D. REGRET MINIMIZER
            if (coach.tomorrowProtection != null || coach.regretMinimizer != null) {
                item {
                    AmoledCard {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = PurpleAccent, modifier = Modifier.size(18.dp))
                            Text("Coach Protection & Regret Minimizer", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        coach.tomorrowProtection?.let { tp ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Tomorrow (${tp.tomorrowDateKey}): ${tp.recommendation}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        coach.regretMinimizer?.let { rm ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("If time is tight: ${rm.title}", style = MaterialTheme.typography.labelLarge, color = PurpleAccent)
                            Text(rm.reason, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                }
            }

            // F. INVISIBLE TIME BANK MICRO-SLOTS
            if (snapshot.microTasks.isNotEmpty()) {
                item {
                    val micro = snapshot.microTasks.first()
                    AmoledCard(borderColor = StatusSuccess.copy(alpha = 0.45f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(18.dp))
                                Text("Invisible Time Bank", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            }
                            StatusPill(text = "${micro.availableMinutes}m gap", accentColor = StatusSuccess)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${DateTimeUtils.formatMillisAsTime(micro.startMillis)} • ${micro.title}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                        Text(micro.reason, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                viewModel.confirmScheduleMicroTask(micro) { saved, remMins, enabled ->
                                    if (enabled) {
                                        PreSessionReminderScheduler.schedulePreSessionReminder(
                                            context, saved.id, saved.title, null, saved.plannedStartMillis, remMins
                                        )
                                    }
                                    onShowMessage("Scheduled ${micro.suggestedMinutes}m microtask in Invisible Time Bank.")
                                }
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Fill ${micro.suggestedMinutes}m Gap", color = StatusSuccess, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // ALL 12 MENTOR COMMAND CHIPS
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    mentorQuickCommands.forEach { command ->
                        AssistChip(
                            onClick = { viewModel.sendCommand(command) },
                            label = { Text(command, style = MaterialTheme.typography.labelSmall) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = SurfaceSecondary,
                                labelColor = TextPrimary
                            )
                        )
                    }
                }
            }

            // RECENT CONFIRMED ACTION HISTORY (IF ANY)
            if (actionHistory.isNotEmpty()) {
                item {
                    AmoledCard {
                        Text("Confirmed Mentor Action History (${actionHistory.size})", style = MaterialTheme.typography.labelLarge, color = StatusSuccess)
                        Spacer(modifier = Modifier.height(4.dp))
                        actionHistory.take(3).forEach { entry ->
                            Text("✓ $entry", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                }
            }

            // CHAT TIMELINE WITH CONFIRMED ACTION CARDS
            items(messages, key = { it.id }) { message ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (message.fromUser) PurpleContainer else SurfacePrimary,
                        border = BorderStroke(
                            1.dp,
                            if (message.fromUser) PurpleAccent.copy(alpha = 0.5f) else SurfaceBorder
                        ),
                        modifier = Modifier.fillMaxWidth(0.92f)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )

                            if (message.actionApplied) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(16.dp))
                                    Text("Confirmed & applied safely", style = MaterialTheme.typography.labelSmall, color = StatusSuccess)
                                }
                            } else {
                                if (message.proposedSlots.isNotEmpty()) {
                                    Button(
                                        onClick = {
                                            viewModel.confirmApplyProposals(message.id, message.proposedSlots) { saved, remMins, enabled ->
                                                if (enabled) {
                                                    saved.forEach { s ->
                                                        PreSessionReminderScheduler.schedulePreSessionReminder(
                                                            context, s.id, s.title, null, s.plannedStartMillis, remMins
                                                        )
                                                    }
                                                }
                                                onShowMessage("Added ${saved.size} block(s) to your timetable.")
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
                                    ) {
                                        Text("Confirm & Apply Plan (${message.proposedSlots.size} block(s))")
                                    }
                                }

                                if (message.recoveryOptions.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        message.recoveryOptions.forEach { opt ->
                                            OutlinedButton(
                                                onClick = {
                                                    viewModel.confirmApplyRecovery(message.id, opt) { saved, deferred, remMins, enabled ->
                                                        if (enabled) {
                                                            saved.forEach { s ->
                                                                PreSessionReminderScheduler.schedulePreSessionReminder(
                                                                    context, s.id, s.title, null, s.plannedStartMillis, remMins
                                                                )
                                                            }
                                                        }
                                                        onShowMessage("${opt.type.label}: ${saved.size} moved, $deferred deferred.")
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, PurpleAccent.copy(alpha = 0.6f))
                                            ) {
                                                Text(
                                                    text = "Apply ${opt.type.label}",
                                                    color = PurpleAccent,
                                                    fontWeight = FontWeight.SemiBold,
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // BOTTOM COMMAND INPUT BAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                placeholder = { Text("Ask MYLIFE AI Mentor...", color = TextSecondary) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PurpleAccent,
                    unfocusedBorderColor = SurfaceBorder,
                    focusedContainerColor = SurfacePrimary,
                    unfocusedContainerColor = SurfacePrimary,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
            IconButton(
                onClick = {
                    val cmd = inputText.trim()
                    if (cmd.isNotEmpty()) {
                        viewModel.sendCommand(cmd)
                        inputText = ""
                    }
                }
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = PurpleAccent)
            }
        }
    }
}

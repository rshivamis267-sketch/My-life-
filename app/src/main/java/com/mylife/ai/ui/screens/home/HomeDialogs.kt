package com.mylife.ai.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mylife.ai.domain.model.ActiveFocusSummary
import com.mylife.ai.domain.model.EnrichedRevisionItem
import com.mylife.ai.domain.model.EnrichedSessionItem
import com.mylife.ai.domain.model.FocusState
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.ui.components.StatusPill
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
import java.time.LocalTime

@Composable
fun QuickAddSessionDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, subject: String, startMillis: Long, durationMin: Int, priority: Int) -> Unit
) {
    val defaultTime = remember { LocalTime.now() }
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var startHour by remember { mutableIntStateOf(defaultTime.hour) }
    var startMinute by remember { mutableIntStateOf((defaultTime.minute / 5) * 5) }
    var durationMinutes by remember { mutableIntStateOf(60) }
    var priorityScore by remember { mutableIntStateOf(75) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text("Add Study Session", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        showError = false
                    },
                    label = { Text("Session Title *") },
                    placeholder = { Text("e.g., Fundamental Rights Practice") },
                    singleLine = true,
                    isError = showError,
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject (Optional)") },
                    placeholder = { Text("e.g., Polity, Physics") },
                    singleLine = true,
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Start Time: ${DateTimeUtils.formatMillisAsTime(DateTimeUtils.todayTimeMillis(startHour, startMinute))}",
                    style = MaterialTheme.typography.labelLarge,
                    color = PurpleAccent
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { startHour = (startHour + 23) % 24 }, modifier = Modifier.weight(1f)) {
                        Text("-1 Hr", color = TextPrimary)
                    }
                    OutlinedButton(onClick = { startHour = (startHour + 1) % 24 }, modifier = Modifier.weight(1f)) {
                        Text("+1 Hr", color = TextPrimary)
                    }
                    OutlinedButton(onClick = { startMinute = (startMinute + 15) % 60 }, modifier = Modifier.weight(1f)) {
                        Text("+15m", color = TextPrimary)
                    }
                }

                Text("Duration", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30, 45, 60, 90, 120).forEach { mins ->
                        FilterChip(
                            selected = durationMinutes == mins,
                            onClick = { durationMinutes = mins },
                            label = { Text("${mins}m", style = MaterialTheme.typography.labelSmall) },
                            colors = chipColors()
                        )
                    }
                }

                Text("Priority", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Normal" to 55, "High" to 75, "Critical" to 92).forEach { (label, score) ->
                        FilterChip(
                            selected = priorityScore == score,
                            onClick = { priorityScore = score },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            colors = chipColors()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        showError = true
                    } else {
                        onConfirm(
                            title.trim(),
                            subject.trim(),
                            DateTimeUtils.todayTimeMillis(startHour, startMinute),
                            durationMinutes,
                            priorityScore
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
            ) {
                Text("Save Session")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
fun QuickAddTopicDialog(
    onDismiss: () -> Unit,
    onConfirm: (subject: String, chapter: String, topic: String, scheduleRevision: Boolean) -> Unit
) {
    var subject by remember { mutableStateOf("") }
    var chapter by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("") }
    var scheduleRevision by remember { mutableStateOf(true) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text("Add Topic", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject") },
                    placeholder = { Text("e.g., Indian Polity") },
                    singleLine = true,
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = chapter,
                    onValueChange = { chapter = it },
                    label = { Text("Chapter") },
                    placeholder = { Text("e.g., Fundamental Rights") },
                    singleLine = true,
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = topic,
                    onValueChange = {
                        topic = it
                        showError = false
                    },
                    label = { Text("Topic Title *") },
                    placeholder = { Text("e.g., Article 14 - Right to Equality") },
                    singleLine = true,
                    isError = showError,
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = scheduleRevision,
                        onCheckedChange = { scheduleRevision = it },
                        colors = CheckboxDefaults.colors(checkedColor = PurpleAccent)
                    )
                    Text(
                        text = "Schedule Day+1 revision automatically",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (topic.isBlank()) {
                        showError = true
                    } else {
                        onConfirm(subject.trim(), chapter.trim(), topic.trim(), scheduleRevision)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
            ) {
                Text("Save Topic")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
fun SessionDetailDialog(
    session: EnrichedSessionItem,
    onDismiss: () -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onComplete: () -> Unit,
    onPartialComplete: (Int) -> Unit,
    onReschedule: (Int) -> Unit,
    onSkip: () -> Unit,
    onStartFocus: () -> Unit,
    onDelete: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = SurfacePrimary,
            title = { Text("Delete Session?", color = TextPrimary) },
            text = {
                Text(
                    "Remove \"${session.title}\" permanently from today's timetable? This cannot be undone.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError, contentColor = TextPrimary)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(session.title, color = TextPrimary)
                if (session.subjectName != null) {
                    Text(
                        text = listOfNotNull(session.subjectName, session.chapterName, session.topicTitle).joinToString(" • "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = PurpleAccent
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(text = session.status.name.replace("_", " "))
                    StatusPill(text = "Priority ${session.priorityScore}")
                }
                Text(
                    text = "Planned: ${DateTimeUtils.formatMillisAsTime(session.plannedStartMillis)} - " +
                        "${DateTimeUtils.formatMillisAsTime(session.plannedEndMillis)} (${DateTimeUtils.formatMinutes(session.plannedDurationMinutes)})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Recorded Actual: ${DateTimeUtils.formatMinutes(session.actualDurationMinutes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    when (session.status) {
                        SessionStatus.RUNNING -> {
                            Button(
                                onClick = onPause,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = StatusWarning, contentColor = TextPrimary)
                            ) { Text("Pause") }
                        }
                        SessionStatus.PAUSED -> {
                            Button(
                                onClick = onResume,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
                            ) { Text("Resume") }
                        }
                        SessionStatus.COMPLETED -> Unit
                        else -> {
                            Button(
                                onClick = onStart,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
                            ) { Text("Start") }
                        }
                    }

                    if (session.status != SessionStatus.COMPLETED) {
                        Button(
                            onClick = onComplete,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess, contentColor = TextPrimary)
                        ) { Text("Complete") }
                    }
                }

                if (session.status != SessionStatus.COMPLETED) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onPartialComplete((session.plannedDurationMinutes / 2).coerceAtLeast(10)) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Half Done", color = TextPrimary, style = MaterialTheme.typography.labelSmall) }

                        OutlinedButton(
                            onClick = { onReschedule(30) },
                            modifier = Modifier.weight(1f)
                        ) { Text("+30m Shift", color = TextPrimary, style = MaterialTheme.typography.labelSmall) }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onStartFocus, modifier = Modifier.weight(1f)) {
                            Text("Focus Mode", color = PurpleAccent, style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(onClick = onSkip, modifier = Modifier.weight(1f)) {
                            Text("Skip", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = PurpleAccent)
            }
        },
        dismissButton = {
            TextButton(onClick = { confirmDelete = true }) {
                Text("Delete", color = StatusError)
            }
        }
    )
}

@Composable
fun RevisionQueueDialog(
    revisions: List<EnrichedRevisionItem>,
    onCompleteRevision: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text("Revision Queue (${revisions.size})", color = TextPrimary) },
        text = {
            if (revisions.isEmpty()) {
                Text(
                    "No pending revisions right now. Add a topic with revision enabled to build your spaced repetition queue.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(revisions, key = { it.id }) { rev ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SurfaceSecondary,
                            border = BorderStroke(1.dp, SurfaceBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rev.topicTitle,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "${rev.subjectName} • Step #${rev.revisionStep} • " +
                                            when {
                                                rev.isOverdue -> "Overdue"
                                                rev.isDueToday -> "Due Today"
                                                else -> "Upcoming"
                                            },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (rev.isOverdue) StatusError else TextSecondary
                                    )
                                }
                                TextButton(onClick = { onCompleteRevision(rev.id) }) {
                                    Text("Done", color = StatusSuccess)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = PurpleAccent)
            }
        }
    )
}

@Composable
fun NotificationCenterDialog(
    overdueRevisions: Int,
    dueTodayRevisions: Int,
    upcomingSessionTitle: String?,
    upcomingSessionTime: String?,
    activeFocusTitle: String?,
    remindersEnabled: Boolean,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text("Notifications & Alerts", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StatusPill(
                    text = if (remindersEnabled) "5-Min Pre-Session Reminders: ON" else "Reminders: OFF",
                    accentColor = if (remindersEnabled) StatusSuccess else StatusWarning
                )
                if (activeFocusTitle != null) {
                    AlertItemRow("Focus Mode Active", activeFocusTitle)
                }
                if (overdueRevisions > 0) {
                    AlertItemRow("Overdue Revisions", "$overdueRevisions topic(s) past due date")
                }
                if (dueTodayRevisions > 0) {
                    AlertItemRow("Revisions Due Today", "$dueTodayRevisions topic(s) scheduled today")
                }
                if (upcomingSessionTitle != null) {
                    AlertItemRow(
                        "Next Study Block",
                        "$upcomingSessionTitle${upcomingSessionTime?.let { " at $it" } ?: ""}"
                    )
                }
                if (activeFocusTitle == null && overdueRevisions == 0 && dueTodayRevisions == 0 && upcomingSessionTitle == null) {
                    Text(
                        "All clear. No pending study alerts right now.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = PurpleAccent)
            }
        }
    )
}

@Composable
fun QuickFocusDialog(
    activeFocus: ActiveFocusSummary?,
    nowMillis: Long,
    defaultTitle: String,
    onStartFocus: (title: String, durationMinutes: Int) -> Unit,
    onEndFocus: (completed: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var focusTitle by remember(defaultTitle) { mutableStateOf(defaultTitle) }
    var selectedDuration by remember { mutableIntStateOf(45) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = {
            Text(
                text = if (activeFocus != null) "Focus Mode Active" else "Start Focus Mode",
                color = TextPrimary
            )
        },
        text = {
            if (activeFocus != null) {
                val runningDelta = if (activeFocus.status == FocusState.ACTIVE) {
                    ((nowMillis - activeFocus.startedAtMillis).coerceAtLeast(0L)) / 1000L
                } else {
                    0L
                }
                val elapsed = activeFocus.activeDurationSeconds + runningDelta
                val remaining = (activeFocus.plannedDurationSeconds - elapsed).coerceAtLeast(0L)
                val percent = if (activeFocus.plannedDurationSeconds > 0L) {
                    ((elapsed.toFloat() / activeFocus.plannedDurationSeconds.toFloat()) * 100f).toInt().coerceIn(0, 100)
                } else {
                    0
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(activeFocus.title, style = MaterialTheme.typography.titleMedium, color = PurpleAccent)
                    Text("Elapsed: ${DateTimeUtils.formatDurationSeconds(elapsed)}", color = TextPrimary)
                    Text("Remaining: ${DateTimeUtils.formatDurationSeconds(remaining)}", color = TextSecondary)
                    Text("Progress: $percent%", color = StatusSuccess, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Full-screen AMOLED Focus Lock, Biometric Unlock & Lock-Screen notifications arrive in Phase 6.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = focusTitle,
                        onValueChange = { focusTitle = it },
                        label = { Text("Focus Topic / Session") },
                        singleLine = true,
                        colors = dialogFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Duration", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(25, 45, 60, 90).forEach { mins ->
                            FilterChip(
                                selected = selectedDuration == mins,
                                onClick = { selectedDuration = mins },
                                label = { Text("${mins}m", style = MaterialTheme.typography.labelSmall) },
                                colors = chipColors()
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (activeFocus != null) {
                Button(
                    onClick = { onEndFocus(true) },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess, contentColor = TextPrimary)
                ) {
                    Text("Complete Focus")
                }
            } else {
                Button(
                    onClick = { onStartFocus(focusTitle.ifBlank { "Focused Study" }, selectedDuration) },
                    colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
                ) {
                    Text("Start Focus")
                }
            }
        },
        dismissButton = {
            if (activeFocus != null) {
                TextButton(onClick = { onEndFocus(false) }) {
                    Text("Exit Early", color = StatusError)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        }
    )
}

@Composable
private fun AlertItemRow(title: String, detail: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = SurfaceSecondary,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = PurpleAccent)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        }
    }
}

@Composable
private fun dialogFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = PurpleAccent,
    unfocusedBorderColor = SurfaceBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = PurpleAccent,
    unfocusedLabelColor = TextSecondary
)

@Composable
private fun chipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = PurpleContainer,
    selectedLabelColor = PurpleAccent,
    containerColor = SurfaceSecondary,
    labelColor = TextSecondary
)

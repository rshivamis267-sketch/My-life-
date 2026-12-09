package com.mylife.ai.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mylife.ai.data.database.entity.FocusSessionEntity
import com.mylife.ai.domain.model.EnrichedRevisionItem
import com.mylife.ai.domain.model.EnrichedSessionItem
import com.mylife.ai.domain.model.FocusState
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.focus.FocusTimerEngine
import com.mylife.ai.ui.components.MetricTile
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
import java.util.Locale

@Composable
fun QuickAddSessionDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, subject: String, startMillis: Long, durationMin: Int, priority: Int) -> Unit
) {
    val nowTime = remember { LocalTime.now() }
    val (initialHour12, initialIsPm) = remember { DateTimeUtils.to12HourParts(nowTime.hour) }

    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var hourText by remember { mutableStateOf(String.format(Locale.US, "%02d", initialHour12)) }
    var minuteText by remember { mutableStateOf(String.format(Locale.US, "%02d", nowTime.minute)) }
    var isPm by remember { mutableStateOf(initialIsPm) }
    var durationText by remember { mutableStateOf("60") }
    var priorityScore by remember { mutableIntStateOf(75) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val parsedHour = hourText.toIntOrNull()
    val parsedMinute = minuteText.toIntOrNull()
    val parsedDuration = durationText.toIntOrNull()

    val timePreview = if (
        parsedHour != null && parsedHour in 1..12 &&
        parsedMinute != null && parsedMinute in 0..59 &&
        parsedDuration != null && parsedDuration in 5..480
    ) {
        val hour24 = DateTimeUtils.convert12HourTo24Hour(parsedHour, isPm)
        val startMillis = DateTimeUtils.todayTimeMillis(hour24, parsedMinute)
        val endMillis = startMillis + (parsedDuration * 60_000L)
        "${DateTimeUtils.formatMillisAsTime(startMillis)} — ${DateTimeUtils.formatMillisAsTime(endMillis)} (${DateTimeUtils.formatMinutes(parsedDuration)})"
    } else {
        "Enter valid 12-hour time (1–12 : 00–59) & duration (5–480 min)"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text("Add Study Session", color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorMessage = null
                    },
                    label = { Text("Session Title *") },
                    placeholder = { Text("e.g., Fundamental Rights Practice") },
                    singleLine = true,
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
                    text = "Start Time (12-Hour Format)",
                    style = MaterialTheme.typography.labelLarge,
                    color = PurpleAccent
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = hourText,
                        onValueChange = { raw ->
                            hourText = raw.filter { it.isDigit() }.take(2)
                            errorMessage = null
                        },
                        label = { Text("Hr (1-12)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = dialogFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    Text(":", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    OutlinedTextField(
                        value = minuteText,
                        onValueChange = { raw ->
                            minuteText = raw.filter { it.isDigit() }.take(2)
                            errorMessage = null
                        },
                        label = { Text("Min (00-59)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = dialogFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !isPm,
                        onClick = { isPm = false },
                        label = { Text("AM", style = MaterialTheme.typography.labelLarge) },
                        modifier = Modifier.weight(1f),
                        colors = chipColors()
                    )
                    FilterChip(
                        selected = isPm,
                        onClick = { isPm = true },
                        label = { Text("PM", style = MaterialTheme.typography.labelLarge) },
                        modifier = Modifier.weight(1f),
                        colors = chipColors()
                    )
                }

                OutlinedTextField(
                    value = durationText,
                    onValueChange = { raw ->
                        durationText = raw.filter { it.isDigit() }.take(3)
                        errorMessage = null
                    },
                    label = { Text("Duration (Minutes)") },
                    placeholder = { Text("e.g., 60") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30, 45, 60, 90, 120).forEach { mins ->
                        FilterChip(
                            selected = parsedDuration == mins,
                            onClick = { durationText = mins.toString() },
                            label = { Text("${mins}m", style = MaterialTheme.typography.labelSmall) },
                            colors = chipColors()
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SurfaceSecondary,
                    border = BorderStroke(1.dp, SurfaceBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = timePreview,
                        style = MaterialTheme.typography.labelLarge,
                        color = PurpleAccent,
                        modifier = Modifier.padding(10.dp)
                    )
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

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusError
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val h = hourText.toIntOrNull()
                    val m = minuteText.toIntOrNull()
                    val d = durationText.toIntOrNull()
                    when {
                        title.isBlank() -> errorMessage = "Please enter a session title."
                        h == null || h !in 1..12 -> errorMessage = "Hour must be between 1 and 12."
                        m == null || m !in 0..59 -> errorMessage = "Minute must be between 00 and 59."
                        d == null || d !in 5..480 -> errorMessage = "Duration must be between 5 and 480 minutes."
                        else -> {
                            val hour24 = DateTimeUtils.convert12HourTo24Hour(h, isPm)
                            val startMillis = DateTimeUtils.todayTimeMillis(hour24, m)
                            onConfirm(title.trim(), subject.trim(), startMillis, d, priorityScore)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
            ) { Text("Save Session") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
fun QuickAddTopicDialog(
    defaultRevisionOffsetDays: Int? = 0,
    onDismiss: () -> Unit,
    onConfirm: (subject: String, chapter: String, topic: String, revisionDueOffsetDays: Int?) -> Unit
) {
    var subject by remember { mutableStateOf("") }
    var chapter by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("") }
    var revisionOffset by remember(defaultRevisionOffsetDays) { mutableStateOf(defaultRevisionOffsetDays) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text("Add Topic & Revision", color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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

                Text(
                    text = "Schedule Revision",
                    style = MaterialTheme.typography.labelLarge,
                    color = PurpleAccent
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = revisionOffset == 0,
                        onClick = { revisionOffset = 0 },
                        label = { Text("Due Today", style = MaterialTheme.typography.labelSmall) },
                        colors = chipColors()
                    )
                    FilterChip(
                        selected = revisionOffset == 1,
                        onClick = { revisionOffset = 1 },
                        label = { Text("Tomorrow", style = MaterialTheme.typography.labelSmall) },
                        colors = chipColors()
                    )
                    FilterChip(
                        selected = revisionOffset == null,
                        onClick = { revisionOffset = null },
                        label = { Text("None", style = MaterialTheme.typography.labelSmall) },
                        colors = chipColors()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (topic.isBlank()) showError = true
                    else onConfirm(subject.trim(), chapter.trim(), topic.trim(), revisionOffset)
                },
                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
            ) { Text("Save Topic") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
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
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = TextSecondary) }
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
            TextButton(onClick = onDismiss) { Text("Close", color = PurpleAccent) }
        },
        dismissButton = {
            TextButton(onClick = { confirmDelete = true }) { Text("Delete", color = StatusError) }
        }
    )
}

@Composable
fun RevisionQueueDialog(
    revisions: List<EnrichedRevisionItem>,
    onAddRevisionTopic: () -> Unit,
    onCompleteRevision: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text("Quick Revision Queue (${revisions.size})", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (revisions.isEmpty()) {
                    Text(
                        "Your revision queue is empty because no revision topics have been added yet. Add a topic marked \"Due Today\" to start revising immediately.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Button(
                        onClick = onAddRevisionTopic,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("+ Add Revision Topic (Due Today)") }
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(revisions, key = { it.id }) { rev ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SurfaceSecondary,
                                border = BorderStroke(
                                    1.dp,
                                    if (rev.isOverdue) StatusError.copy(alpha = 0.6f)
                                    else if (rev.isDueToday) PurpleAccent.copy(alpha = 0.6f)
                                    else SurfaceBorder
                                ),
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
                                                    rev.isOverdue -> "Overdue (${DateTimeUtils.formatShortDate(rev.dueAtMillis)})"
                                                    rev.isDueToday -> "Due Today"
                                                    else -> "Upcoming (${DateTimeUtils.formatShortDate(rev.dueAtMillis)})"
                                                },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when {
                                                rev.isOverdue -> StatusError
                                                rev.isDueToday -> StatusWarning
                                                else -> TextSecondary
                                            }
                                        )
                                    }
                                    TextButton(onClick = { onCompleteRevision(rev.id) }) {
                                        Text("Done", color = StatusSuccess, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onAddRevisionTopic,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("+ Add Another Revision Topic", color = PurpleAccent) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = PurpleAccent) }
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
                if (activeFocusTitle != null) AlertItemRow("Focus Mode Active", activeFocusTitle)
                if (overdueRevisions > 0) AlertItemRow("Overdue Revisions", "$overdueRevisions topic(s) past due date")
                if (dueTodayRevisions > 0) AlertItemRow("Revisions Due Today", "$dueTodayRevisions topic(s) scheduled today")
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
            TextButton(onClick = onDismiss) { Text("Close", color = PurpleAccent) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusSetupDialog(
    defaultTitle: String,
    subjectNames: List<String>,
    focusHistoryCount: Int,
    defaultSilenceAlerts: Boolean,
    onOpenHistory: () -> Unit,
    onLaunchFocus: (title: String, encodedObjective: String, durationMinutes: Int, pinScreen: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedSubject by remember { mutableStateOf("") }
    var chapterOrTopic by remember(defaultTitle) { mutableStateOf(defaultTitle) }
    var objective by remember { mutableStateOf("Stay 100% focused without phone distractions") }
    var durationText by remember { mutableStateOf("45") }
    var breakIntervalMin by remember { mutableIntStateOf(25) }
    var interruptionPolicy by remember { mutableStateOf("Emergency Only") }
    var silenceAlerts by remember(defaultSilenceAlerts) { mutableStateOf(defaultSilenceAlerts) }
    var hideTopicOnLockScreen by remember { mutableStateOf(false) }
    var pinScreenLock by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val parsedDuration = durationText.toIntOrNull()
    val composedTitle = buildString {
        if (selectedSubject.isNotBlank()) {
            append(selectedSubject.trim())
            if (chapterOrTopic.isNotBlank()) append(": ")
        }
        append(chapterOrTopic.trim())
    }.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Configure Focus Mode", color = TextPrimary)
                TextButton(onClick = onOpenHistory) {
                    Text("History ($focusHistoryCount)", color = PurpleAccent, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (subjectNames.isNotEmpty()) {
                    Text("Quick Subject Picker", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        subjectNames.take(8).forEach { sub ->
                            FilterChip(
                                selected = selectedSubject == sub,
                                onClick = { selectedSubject = if (selectedSubject == sub) "" else sub },
                                label = { Text(sub, style = MaterialTheme.typography.labelSmall) },
                                colors = chipColors()
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = chapterOrTopic,
                    onValueChange = {
                        chapterOrTopic = it
                        errorMsg = null
                    },
                    label = { Text("Chapter / Topic *") },
                    singleLine = true,
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = objective,
                    onValueChange = { objective = it },
                    label = { Text("Session Objective") },
                    singleLine = true,
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { raw ->
                        durationText = raw.filter { it.isDigit() }.take(3)
                        errorMsg = null
                    },
                    label = { Text("Duration (Minutes)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(25, 45, 60, 90, 120).forEach { mins ->
                        FilterChip(
                            selected = parsedDuration == mins,
                            onClick = { durationText = mins.toString() },
                            label = { Text("${mins}m", style = MaterialTheme.typography.labelSmall) },
                            colors = chipColors()
                        )
                    }
                }

                Text("Break Preference", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("25m" to 25, "50m" to 50, "Off" to 0).forEach { (label, mins) ->
                        FilterChip(
                            selected = breakIntervalMin == mins,
                            onClick = { breakIntervalMin = mins },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            colors = chipColors()
                        )
                    }
                }

                Text("Allowed Interruptions", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Emergency Only", "Calls Only", "None").forEach { policy ->
                        FilterChip(
                            selected = interruptionPolicy == policy,
                            onClick = { interruptionPolicy = policy },
                            label = { Text(policy, style = MaterialTheme.typography.labelSmall) },
                            colors = chipColors()
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = pinScreenLock,
                        onCheckedChange = { pinScreenLock = it },
                        colors = CheckboxDefaults.colors(checkedColor = PurpleAccent)
                    )
                    Text("Mode A: Pin Screen Lock during Focus", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = silenceAlerts,
                        onCheckedChange = { silenceAlerts = it },
                        colors = CheckboxDefaults.colors(checkedColor = PurpleAccent)
                    )
                    Text("Silence non-essential alerts during session", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = hideTopicOnLockScreen,
                        onCheckedChange = { hideTopicOnLockScreen = it },
                        colors = CheckboxDefaults.colors(checkedColor = PurpleAccent)
                    )
                    Text("Hide private topic name on lock-screen alert", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                }

                // PRE-START SESSION SUMMARY CARD
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceSecondary,
                    border = BorderStroke(1.dp, PurpleAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Pre-Start Summary", style = MaterialTheme.typography.labelLarge, color = PurpleAccent)
                        Text(
                            text = "Focus: ${composedTitle.ifBlank { "Untitled" }} • ${parsedDuration?.let { DateTimeUtils.formatMinutes(it) } ?: "--"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Break: ${if (breakIntervalMin > 0) "Every ${breakIntervalMin}m" else "Off"} • Interruptions: $interruptionPolicy • Lock: ${if (pinScreenLock) "Pinned" else "App Lock"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.labelSmall, color = StatusError)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val d = durationText.toIntOrNull()
                    when {
                        composedTitle.isBlank() -> errorMsg = "Enter a subject or topic."
                        d == null || d !in 5..360 -> errorMsg = "Duration must be between 5 and 360 minutes."
                        else -> {
                            val encodedObj = FocusTimerEngine.encodeSessionObjective(
                                userObjective = objective,
                                breakIntervalMinutes = breakIntervalMin,
                                interruptionPolicy = if (silenceAlerts) "$interruptionPolicy (Silenced)" else interruptionPolicy,
                                hideDetailsOnLockScreen = hideTopicOnLockScreen
                            )
                            onLaunchFocus(composedTitle, encodedObj, d, pinScreenLock)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
            ) { Text("Start Full-Screen Focus") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
fun FocusHistoryDialog(
    history: List<FocusSessionEntity>,
    onDismiss: () -> Unit
) {
    val totalActiveMinutes = (history.sumOf { it.activeDurationSeconds } / 60L).toInt()
    val completedCount = history.count { it.status == FocusState.COMPLETED }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text("Focus Session History (${history.size})", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricTile("Total Active", DateTimeUtils.formatMinutes(totalActiveMinutes), Modifier.weight(1f), PurpleAccent)
                    MetricTile("Completed", "$completedCount / ${history.size}", Modifier.weight(1f), StatusSuccess)
                }

                if (history.isEmpty()) {
                    Text(
                        "No past Focus Mode sessions recorded yet. Start a focus block to build your real focus history.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(history, key = { it.id }) { item ->
                            val planned = item.plannedDurationSeconds.coerceAtLeast(1L)
                            val pct = ((item.activeDurationSeconds.toFloat() / planned.toFloat()) * 100f).toInt().coerceIn(0, 100)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SurfaceSecondary,
                                border = BorderStroke(1.dp, SurfaceBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TextPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusPill(
                                            text = item.status.name.replace("_", " "),
                                            accentColor = if (item.status == FocusState.COMPLETED) StatusSuccess else StatusWarning
                                        )
                                    }
                                    Text(
                                        text = "${DateTimeUtils.formatShortDate(item.createdAt)} • Active ${DateTimeUtils.formatDurationSeconds(item.activeDurationSeconds)} / ${DateTimeUtils.formatDurationSeconds(planned)} ($pct%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PurpleAccent
                                    )
                                    Text(
                                        text = "Paused: ${DateTimeUtils.formatDurationSeconds(item.pausedDurationSeconds)}" +
                                            (item.exitReason?.let { " • $it" } ?: ""),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = PurpleAccent) }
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

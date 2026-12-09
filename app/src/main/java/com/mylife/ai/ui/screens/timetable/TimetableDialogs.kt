package com.mylife.ai.ui.screens.timetable

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mylife.ai.domain.model.ConflictSeverity
import com.mylife.ai.domain.model.ElasticityType
import com.mylife.ai.domain.model.ScheduleConflict
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.domain.model.SubTaskDraft
import com.mylife.ai.domain.model.TaskType
import com.mylife.ai.domain.model.TimetableSessionModel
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
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

data class TimetableEditorSubmission(
    val id: Long?,
    val title: String,
    val dateKey: String,
    val subjectName: String,
    val taskType: TaskType,
    val elasticityType: ElasticityType,
    val priorityScore: Int,
    val startMillis: Long,
    val durationMinutes: Int,
    val isHybridMode: Boolean,
    val subTaskDrafts: List<SubTaskDraft>,
    val notes: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimetableSessionEditorDialog(
    dateKey: String,
    existing: TimetableSessionModel?,
    onDismiss: () -> Unit,
    onSubmit: (TimetableEditorSubmission) -> Unit
) {
    val initialTime = remember(existing) {
        if (existing != null) {
            Instant.ofEpochMilli(existing.session.plannedStartMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalTime()
        } else {
            LocalTime.now()
        }
    }
    val (initHour12, initIsPm) = remember(initialTime) { DateTimeUtils.to12HourParts(initialTime.hour) }

    var title by remember(existing) { mutableStateOf(existing?.session?.title ?: "") }
    var subject by remember(existing) { mutableStateOf(existing?.session?.subjectName ?: "") }
    var taskType by remember(existing) { mutableStateOf(existing?.session?.taskType ?: TaskType.STUDY) }
    var elasticity by remember(existing) { mutableStateOf(existing?.session?.elasticityType ?: ElasticityType.FLEXIBLE) }
    var priority by remember(existing) { mutableFloatStateOf((existing?.session?.priorityScore ?: 70).toFloat()) }
    var hourText by remember(existing) { mutableStateOf(String.format(Locale.US, "%02d", initHour12)) }
    var minuteText by remember(existing) { mutableStateOf(String.format(Locale.US, "%02d", initialTime.minute)) }
    var isPm by remember(existing) { mutableStateOf(initIsPm) }
    var durationText by remember(existing) { mutableStateOf((existing?.session?.plannedDurationMinutes ?: 60).toString()) }
    var notes by remember(existing) { mutableStateOf(existing?.session?.notes ?: "") }

    // Hybrid Mode subtasks state
    var isHybridMode by remember(existing) { mutableStateOf(existing?.isHybridMode ?: false) }
    val subTasks = remember(existing) {
        mutableStateListOf<SubTaskDraft>().apply {
            existing?.subTasks?.forEach { sub ->
                val mins = ((sub.plannedEndMillis - sub.plannedStartMillis) / 60_000L).toInt().coerceAtLeast(1)
                add(SubTaskDraft(title = sub.title, durationMinutes = mins, note = sub.note))
            }
        }
    }
    var newSubTitle by remember { mutableStateOf("") }
    var newSubDuration by remember { mutableStateOf("10") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val parsedHour = hourText.toIntOrNull()
    val parsedMinute = minuteText.toIntOrNull()
    val parsedDuration = durationText.toIntOrNull()

    val previewText = if (
        parsedHour != null && parsedHour in 1..12 &&
        parsedMinute != null && parsedMinute in 0..59 &&
        parsedDuration != null && parsedDuration in 5..480
    ) {
        val h24 = DateTimeUtils.convert12HourTo24Hour(parsedHour, isPm)
        val start = DateTimeUtils.timeMillisForDate(dateKey, h24, parsedMinute)
        val end = start + parsedDuration * 60_000L
        "${DateTimeUtils.formatDateKeyDisplay(dateKey)} • ${DateTimeUtils.formatMillisAsTime(start)} - ${DateTimeUtils.formatMillisAsTime(end)}"
    } else {
        "Enter valid 12-hour time (1–12 : 00–59) & duration (5–480m)"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = {
            Text(
                text = if (existing == null) "Schedule Activity" else "Edit Scheduled Activity",
                color = TextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorMsg = null
                    },
                    label = { Text("Activity / Session Title *") },
                    placeholder = { Text("e.g., Morning Routine, Polity Revision") },
                    singleLine = true,
                    colors = ttFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject (Optional)") },
                    placeholder = { Text("e.g., Polity, Math") },
                    singleLine = true,
                    colors = ttFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Task Type", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TaskType.entries.forEach { type ->
                        FilterChip(
                            selected = taskType == type,
                            onClick = { taskType = type },
                            label = {
                                Text(
                                    type.name.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = ttChipColors()
                        )
                    }
                }

                Text("Flexibility (Fixed vs Flexible)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ElasticityType.entries.forEach { el ->
                        FilterChip(
                            selected = elasticity == el,
                            onClick = { elasticity = el },
                            label = {
                                Text(
                                    el.name.lowercase().replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = ttChipColors()
                        )
                    }
                }

                Text("Start Time (12-Hour Format)", style = MaterialTheme.typography.labelLarge, color = PurpleAccent)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = hourText,
                        onValueChange = { raw ->
                            hourText = raw.filter { it.isDigit() }.take(2)
                            errorMsg = null
                        },
                        label = { Text("Hr (1-12)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = ttFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    Text(":", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    OutlinedTextField(
                        value = minuteText,
                        onValueChange = { raw ->
                            minuteText = raw.filter { it.isDigit() }.take(2)
                            errorMsg = null
                        },
                        label = { Text("Min (00-59)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = ttFieldColors(),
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
                        colors = ttChipColors()
                    )
                    FilterChip(
                        selected = isPm,
                        onClick = { isPm = true },
                        label = { Text("PM", style = MaterialTheme.typography.labelLarge) },
                        modifier = Modifier.weight(1f),
                        colors = ttChipColors()
                    )
                }

                OutlinedTextField(
                    value = durationText,
                    onValueChange = { raw ->
                        durationText = raw.filter { it.isDigit() }.take(3)
                        errorMsg = null
                    },
                    label = { Text("Duration (Minutes)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = ttFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30, 45, 60, 90, 120).forEach { mins ->
                        FilterChip(
                            selected = parsedDuration == mins,
                            onClick = { durationText = mins.toString() },
                            label = { Text("${mins}m", style = MaterialTheme.typography.labelSmall) },
                            colors = ttChipColors()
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
                        text = previewText,
                        style = MaterialTheme.typography.labelLarge,
                        color = PurpleAccent,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                // Priority slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Priority Score", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text("${priority.toInt()}/100", style = MaterialTheme.typography.labelLarge, color = PurpleAccent)
                }
                Slider(
                    value = priority,
                    onValueChange = { priority = it },
                    valueRange = 10f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = PurpleAccent,
                        activeTrackColor = PurpleAccent,
                        inactiveTrackColor = SurfaceSecondary
                    )
                )

                // HYBRID MODE SECTION
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = isHybridMode,
                        onCheckedChange = { isHybridMode = it },
                        colors = CheckboxDefaults.colors(checkedColor = PurpleAccent)
                    )
                    Text("Hybrid Mode (Add Actionable Subtasks)", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                }

                if (isHybridMode) {
                    OutlinedButton(
                        onClick = {
                            if (title.isBlank()) title = "Morning Routine"
                            taskType = TaskType.DAILY_ROUTINE
                            durationText = "45"
                            subTasks.clear()
                            subTasks.addAll(
                                listOf(
                                    SubTaskDraft("Wake up", 5),
                                    SubTaskDraft("Drink water", 5),
                                    SubTaskDraft("Brush", 10),
                                    SubTaskDraft("Freshen up", 15),
                                    SubTaskDraft("Prepare for study", 10)
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Load Morning Routine Template (5 Subtasks)", color = PurpleAccent, style = MaterialTheme.typography.labelSmall)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newSubTitle,
                            onValueChange = { newSubTitle = it },
                            label = { Text("Subtask") },
                            singleLine = true,
                            colors = ttFieldColors(),
                            modifier = Modifier.weight(2f)
                        )
                        OutlinedTextField(
                            value = newSubDuration,
                            onValueChange = { newSubDuration = it.filter { c -> c.isDigit() }.take(3) },
                            label = { Text("Min") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = ttFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    TextButton(
                        onClick = {
                            val dur = newSubDuration.toIntOrNull() ?: 10
                            if (newSubTitle.isNotBlank() && dur > 0) {
                                subTasks.add(SubTaskDraft(newSubTitle.trim(), dur))
                                newSubTitle = ""
                                val sumDur = subTasks.sumOf { it.durationMinutes }
                                if ((durationText.toIntOrNull() ?: 0) < sumDur) {
                                    durationText = sumDur.toString()
                                }
                            }
                        }
                    ) {
                        Text("+ Add Subtask to Block", color = PurpleAccent)
                    }

                    subTasks.forEachIndexed { idx, sub ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceSecondary,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${idx + 1}. ${sub.title} (${sub.durationMinutes}m)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { subTasks.removeAt(idx) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = StatusError)
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Optional Note") },
                    singleLine = true,
                    colors = ttFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.labelSmall, color = StatusError)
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
                        title.isBlank() -> errorMsg = "Activity title is required."
                        h == null || h !in 1..12 -> errorMsg = "Hour must be 1–12."
                        m == null || m !in 0..59 -> errorMsg = "Minute must be 00–59."
                        d == null || d !in 5..480 -> errorMsg = "Duration must be 5–480 minutes."
                        else -> {
                            val h24 = DateTimeUtils.convert12HourTo24Hour(h, isPm)
                            val start = DateTimeUtils.timeMillisForDate(dateKey, h24, m)
                            onSubmit(
                                TimetableEditorSubmission(
                                    id = existing?.session?.id,
                                    title = title.trim(),
                                    dateKey = dateKey,
                                    subjectName = subject.trim(),
                                    taskType = taskType,
                                    elasticityType = elasticity,
                                    priorityScore = priority.toInt(),
                                    startMillis = start,
                                    durationMinutes = d,
                                    isHybridMode = isHybridMode,
                                    subTaskDrafts = subTasks.toList(),
                                    notes = notes.trim()
                                )
                            )
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
fun ConflictResolutionDialog(
    conflicts: List<ScheduleConflict>,
    suggestedStartMillis: Long,
    onUseSuggestedSlot: () -> Unit,
    onSaveAnyway: () -> Unit,
    onDismiss: () -> Unit
) {
    val hasBlocking = conflicts.any { it.severity == ConflictSeverity.BLOCKING }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = {
            Text(
                text = if (hasBlocking) "Schedule Conflict Detected" else "Schedule Warning",
                color = if (hasBlocking) StatusError else StatusWarning
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                conflicts.forEach { conflict ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceSecondary,
                        border = BorderStroke(
                            1.dp,
                            if (conflict.severity == ConflictSeverity.BLOCKING) StatusError.copy(alpha = 0.6f)
                            else StatusWarning.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            StatusPill(
                                text = conflict.type,
                                accentColor = if (conflict.severity == ConflictSeverity.BLOCKING) StatusError else StatusWarning
                            )
                            Text(
                                text = conflict.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "Next conflict-free slot: ${DateTimeUtils.formatMillisAsTime(suggestedStartMillis)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = StatusSuccess
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onUseSuggestedSlot,
                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
            ) { Text("Use Free Slot") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onSaveAnyway) {
                    Text("Save Anyway", color = StatusWarning)
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        }
    )
}

@Composable
fun SessionCompletionReviewDialog(
    item: TimetableSessionModel,
    onDismiss: () -> Unit,
    onSubmit: (
        outcome: SessionStatus,
        actualMinutes: Int,
        difficulty: Int,
        understanding: Int,
        reason: String
    ) -> Unit
) {
    val defaultMins = if (item.session.actualDurationMinutes > 0) {
        item.session.actualDurationMinutes
    } else {
        item.session.plannedDurationMinutes
    }

    var outcome by remember(item.session.id) { mutableStateOf(SessionStatus.COMPLETED) }
    var actualMinsText by remember(item.session.id) { mutableStateOf(defaultMins.toString()) }
    var difficulty by remember(item.session.id) { mutableFloatStateOf(50f) }
    var understanding by remember(item.session.id) { mutableFloatStateOf(75f) }
    var reason by remember(item.session.id) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = {
            Column {
                Text("Session Completion Review", color = TextPrimary)
                Text(item.session.title, style = MaterialTheme.typography.bodyMedium, color = PurpleAccent)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "Completed" to SessionStatus.COMPLETED,
                        "Partial" to SessionStatus.PARTIALLY_COMPLETED,
                        "Not Done" to SessionStatus.MISSED
                    ).forEach { (label, status) ->
                        FilterChip(
                            selected = outcome == status,
                            onClick = { outcome = status },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            colors = ttChipColors()
                        )
                    }
                }

                OutlinedTextField(
                    value = actualMinsText,
                    onValueChange = { actualMinsText = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("Actual Duration (Minutes)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = ttFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Understanding Level", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text("${understanding.toInt()}%", style = MaterialTheme.typography.labelLarge, color = PurpleAccent)
                }
                Slider(
                    value = understanding,
                    onValueChange = { understanding = it },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(thumbColor = PurpleAccent, activeTrackColor = PurpleAccent)
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Difficulty", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text("${difficulty.toInt()}%", style = MaterialTheme.typography.labelLarge, color = StatusWarning)
                }
                Slider(
                    value = difficulty,
                    onValueChange = { difficulty = it },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(thumbColor = StatusWarning, activeTrackColor = StatusWarning)
                )

                if (outcome != SessionStatus.COMPLETED) {
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason for incomplete work (Optional)") },
                        placeholder = { Text("e.g., Interrupted, underestimated length") },
                        singleLine = true,
                        colors = ttFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        outcome,
                        actualMinsText.toIntOrNull() ?: defaultMins,
                        difficulty.toInt(),
                        understanding.toInt(),
                        reason.trim()
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess, contentColor = TextPrimary)
            ) { Text("Save Review") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
fun AddSubTaskQuickDialog(
    onDismiss: () -> Unit,
    onAdd: (title: String, durationMinutes: Int, note: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("10") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text("Add Hybrid Subtask", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Subtask Title *") },
                    singleLine = true,
                    colors = ttFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = duration,
                    onValueChange = { duration = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("Duration (Minutes)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = ttFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Optional Note") },
                    singleLine = true,
                    colors = ttFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = { onAdd(title.trim(), duration.toIntOrNull()?.coerceIn(1, 240) ?: 10, note.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
private fun ttFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = PurpleAccent,
    unfocusedBorderColor = SurfaceBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = PurpleAccent,
    unfocusedLabelColor = TextSecondary
)

@Composable
private fun ttChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = PurpleContainer,
    selectedLabelColor = PurpleAccent,
    containerColor = SurfaceSecondary,
    labelColor = TextSecondary
)

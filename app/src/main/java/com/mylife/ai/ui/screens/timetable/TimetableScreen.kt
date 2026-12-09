package com.mylife.ai.ui.screens.timetable

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mylife.ai.domain.model.ElasticityType
import com.mylife.ai.domain.model.ScheduleConflict
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.domain.model.TimetableSessionModel
import com.mylife.ai.notifications.PreSessionReminderScheduler
import com.mylife.ai.ui.components.AmoledCard
import com.mylife.ai.ui.components.EmptyStateCard
import com.mylife.ai.ui.components.MetricTile
import com.mylife.ai.ui.components.SectionHeader
import com.mylife.ai.ui.components.StatusPill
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
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private enum class TimetableViewMode(val label: String) {
    DAY("Day"),
    WEEK("Week"),
    MONTH("Month"),
    PRIORITY("Priority"),
    TIMELINE("Timeline")
}

private data class PendingConflictState(
    val submission: TimetableEditorSubmission,
    val conflicts: List<ScheduleConflict>,
    val suggestedStartMillis: Long
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimetableScreen(
    viewModel: TimetableViewModel,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var selectedView by rememberSaveable { mutableStateOf(TimetableViewMode.DAY) }
    var selectedDateKey by rememberSaveable { mutableStateOf(DateTimeUtils.todayDateKey()) }
    val selectedDate = remember(selectedDateKey) { DateTimeUtils.parseDateKey(selectedDateKey) }

    var showEditorDialog by remember { mutableStateOf(false) }
    var editingSession by remember { mutableStateOf<TimetableSessionModel?>(null) }
    var conflictPrompt by remember { mutableStateOf<PendingConflictState?>(null) }
    var reviewingSession by remember { mutableStateOf<TimetableSessionModel?>(null) }
    var addingSubTaskForSessionId by remember { mutableStateOf<Long?>(null) }
    var deletingSession by remember { mutableStateOf<TimetableSessionModel?>(null) }

    val sessionsByDate = remember(state.allSessions) { state.allSessions.groupBy { it.dateKey } }
    val daySessions = remember(selectedDateKey, sessionsByDate) {
        sessionsByDate[selectedDateKey].orEmpty().sortedBy { it.session.plannedStartMillis }
    }

    fun submitEditor(submission: TimetableEditorSubmission, forceSave: Boolean) {
        viewModel.checkConflictsAndSave(
            id = submission.id,
            title = submission.title,
            dateKey = submission.dateKey,
            subjectName = submission.subjectName,
            taskType = submission.taskType,
            elasticityType = submission.elasticityType,
            priorityScore = submission.priorityScore,
            startMillis = submission.startMillis,
            durationMinutes = submission.durationMinutes,
            isHybridMode = submission.isHybridMode,
            subTaskDrafts = submission.subTaskDrafts,
            notes = submission.notes,
            forceSave = forceSave,
            onConflictsFound = { conflicts, suggestedStart ->
                conflictPrompt = PendingConflictState(submission, conflicts, suggestedStart)
            },
            onSaved = { savedId, savedStart, reminderMins, enabled ->
                if (enabled) {
                    PreSessionReminderScheduler.schedulePreSessionReminder(
                        context = context,
                        sessionId = savedId,
                        title = submission.title,
                        subjectName = submission.subjectName.ifBlank { null },
                        plannedStartMillis = savedStart,
                        reminderMinutesBefore = reminderMins
                    )
                }
                val reminderNote = if (enabled) " (${reminderMins}m pre-session reminder set)" else ""
                onShowMessage("Saved \"${submission.title}\"$reminderNote.")
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // HEADER
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Timetable", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Text(
                        text = "${DateTimeUtils.formatDateKeyDisplay(selectedDateKey)} • ${daySessions.size} block(s)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = TextPrimary)
                }
            }
        }

        // ALL 5 VIEW MODES: DAY | WEEK | MONTH | PRIORITY | TIMELINE
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TimetableViewMode.entries.forEach { mode ->
                    FilterChip(
                        selected = selectedView == mode,
                        onClick = { selectedView = mode },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PurpleContainer,
                            selectedLabelColor = PurpleAccent,
                            containerColor = SurfaceSecondary,
                            labelColor = TextSecondary
                        )
                    )
                }
            }
        }

        // DATE NAVIGATOR & ADD BUTTON
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        val prev = if (selectedView == TimetableViewMode.MONTH) {
                            selectedDate.minusMonths(1)
                        } else {
                            selectedDate.minusDays(1)
                        }
                        selectedDateKey = DateTimeUtils.dateKeyFor(prev)
                    }) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous", tint = TextPrimary)
                    }
                    TextButton(onClick = { selectedDateKey = DateTimeUtils.todayDateKey() }) {
                        Text(
                            text = if (selectedView == TimetableViewMode.MONTH) {
                                DateTimeUtils.formatMonthYear(selectedDate)
                            } else {
                                DateTimeUtils.formatDateKeyDisplay(selectedDateKey)
                            },
                            color = PurpleAccent,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    IconButton(onClick = {
                        val next = if (selectedView == TimetableViewMode.MONTH) {
                            selectedDate.plusMonths(1)
                        } else {
                            selectedDate.plusDays(1)
                        }
                        selectedDateKey = DateTimeUtils.dateKeyFor(next)
                    }) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next", tint = TextPrimary)
                    }
                }

                Button(
                    onClick = {
                        editingSession = null
                        showEditorDialog = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text(" Add", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // VIEW-SPECIFIC HEADER STRIPS (WEEK / MONTH)
        if (selectedView == TimetableViewMode.WEEK) {
            item {
                WeekStripCard(
                    selectedDate = selectedDate,
                    sessionsByDate = sessionsByDate,
                    onSelectDate = { selectedDateKey = DateTimeUtils.dateKeyFor(it) }
                )
            }
        }

        if (selectedView == TimetableViewMode.MONTH) {
            item {
                MonthCalendarCard(
                    selectedDate = selectedDate,
                    sessionsByDate = sessionsByDate,
                    onSelectDate = { selectedDateKey = DateTimeUtils.dateKeyFor(it) }
                )
            }
        }

        // PLANNED VS ACTUAL DAY SUMMARY
        if (selectedView != TimetableViewMode.PRIORITY) {
            item {
                val plannedMins = daySessions.sumOf { it.session.plannedDurationMinutes }
                val actualMins = daySessions.sumOf { it.session.actualDurationMinutes }
                val doneCount = daySessions.count { it.session.status == SessionStatus.COMPLETED }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricTile("Planned", DateTimeUtils.formatMinutes(plannedMins), Modifier.weight(1f))
                    MetricTile("Actual", DateTimeUtils.formatMinutes(actualMins), Modifier.weight(1f), PurpleAccent)
                    MetricTile("Completed", "$doneCount / ${daySessions.size}", Modifier.weight(1f), StatusSuccess)
                }
            }
        }

        // MAIN CONTENT BY VIEW MODE
        when (selectedView) {
            TimetableViewMode.PRIORITY -> {
                val prioritized = state.allSessions
                    .filter { it.session.status != SessionStatus.COMPLETED && it.session.status != SessionStatus.SKIPPED }
                    .sortedWith(compareByDescending<TimetableSessionModel> { it.session.priorityScore }.thenBy { it.session.plannedStartMillis })

                item {
                    SectionHeader(
                        title = "Priority Queue (${prioritized.size})",
                        subtitle = "Sorted by priority score • Fixed commitments protected"
                    )
                }
                if (prioritized.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.CalendarMonth,
                            title = "No Pending Priority Tasks",
                            description = "Add study or Hybrid Mode blocks to see them ranked by priority.",
                            actionLabel = "Schedule Activity",
                            onActionClick = {
                                editingSession = null
                                showEditorDialog = true
                            }
                        )
                    }
                } else {
                    items(prioritized, key = { it.session.id }) { item ->
                        TimetableBlockCard(
                            item = item,
                            showDateBadge = true,
                            onStart = { viewModel.startSession(item.session.id, onShowMessage) },
                            onPause = { viewModel.pauseSession(item.session.id, onShowMessage) },
                            onResume = { viewModel.resumeSession(item.session.id, onShowMessage) },
                            onReviewComplete = { reviewingSession = item },
                            onShift = { delta ->
                                viewModel.shiftSession(
                                    sessionId = item.session.id,
                                    shiftMinutes = delta,
                                    onShifted = { id, title, newStart, remMins, enabled ->
                                        if (enabled) {
                                            PreSessionReminderScheduler.schedulePreSessionReminder(
                                                context, id, title, item.session.subjectName, newStart, remMins
                                            )
                                        }
                                        onShowMessage("Shifted \"$title\" to ${DateTimeUtils.formatMillisAsTime(newStart)}.")
                                    },
                                    onError = onShowMessage
                                )
                            },
                            onToggleSubTask = { subId -> viewModel.toggleSubTask(subId) },
                            onAddSubTask = { addingSubTaskForSessionId = item.session.id },
                            onDeleteSubTask = { subId -> viewModel.deleteSubTask(subId, onShowMessage) },
                            onEdit = {
                                editingSession = item
                                showEditorDialog = true
                            },
                            onDelete = { deletingSession = item }
                        )
                    }
                }
            }

            TimetableViewMode.TIMELINE -> {
                val nowMillis = System.currentTimeMillis()
                val isToday = selectedDateKey == DateTimeUtils.todayDateKey()

                item {
                    SectionHeader(
                        title = "Visual Timeline",
                        subtitle = if (isToday) "Now: ${DateTimeUtils.formatMillisAsTime(nowMillis)}" else DateTimeUtils.formatDateKeyDisplay(selectedDateKey)
                    )
                }

                if (daySessions.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.CalendarMonth,
                            title = "Timeline is Empty",
                            description = "Add scheduled blocks or Hybrid Mode routines to visualize planned vs actual time.",
                            actionLabel = "Add Activity",
                            onActionClick = {
                                editingSession = null
                                showEditorDialog = true
                            }
                        )
                    }
                } else {
                    items(daySessions, key = { it.session.id }) { item ->
                        val isNowInside = isToday && nowMillis in item.session.plannedStartMillis..item.session.plannedEndMillis
                        VisualTimelineRow(
                            item = item,
                            isCurrentTimeInside = isNowInside,
                            onReviewComplete = { reviewingSession = item },
                            onShiftPlus30 = {
                                viewModel.shiftSession(
                                    sessionId = item.session.id,
                                    shiftMinutes = 30,
                                    onShifted = { id, title, newStart, remMins, enabled ->
                                        if (enabled) {
                                            PreSessionReminderScheduler.schedulePreSessionReminder(
                                                context, id, title, item.session.subjectName, newStart, remMins
                                            )
                                        }
                                        onShowMessage("Moved \"$title\" to ${DateTimeUtils.formatMillisAsTime(newStart)}.")
                                    },
                                    onError = onShowMessage
                                )
                            }
                        )
                    }
                }
            }

            else -> {
                if (daySessions.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.CalendarMonth,
                            title = "No Activities on ${DateTimeUtils.formatDateKeyDisplay(selectedDateKey)}",
                            description = "Create a normal study session or a Hybrid Mode block with actionable subtasks (e.g., Morning Routine). A 5-minute pre-session reminder is scheduled automatically.",
                            actionLabel = "Add Activity",
                            onActionClick = {
                                editingSession = null
                                showEditorDialog = true
                            }
                        )
                    }
                } else {
                    items(daySessions, key = { it.session.id }) { item ->
                        TimetableBlockCard(
                            item = item,
                            showDateBadge = false,
                            onStart = { viewModel.startSession(item.session.id, onShowMessage) },
                            onPause = { viewModel.pauseSession(item.session.id, onShowMessage) },
                            onResume = { viewModel.resumeSession(item.session.id, onShowMessage) },
                            onReviewComplete = { reviewingSession = item },
                            onShift = { delta ->
                                viewModel.shiftSession(
                                    sessionId = item.session.id,
                                    shiftMinutes = delta,
                                    onShifted = { id, title, newStart, remMins, enabled ->
                                        if (enabled) {
                                            PreSessionReminderScheduler.schedulePreSessionReminder(
                                                context, id, title, item.session.subjectName, newStart, remMins
                                            )
                                        }
                                        onShowMessage("Shifted \"$title\" to ${DateTimeUtils.formatMillisAsTime(newStart)}.")
                                    },
                                    onError = onShowMessage
                                )
                            },
                            onToggleSubTask = { subId -> viewModel.toggleSubTask(subId) },
                            onAddSubTask = { addingSubTaskForSessionId = item.session.id },
                            onDeleteSubTask = { subId -> viewModel.deleteSubTask(subId, onShowMessage) },
                            onEdit = {
                                editingSession = item
                                showEditorDialog = true
                            },
                            onDelete = { deletingSession = item }
                        )
                    }
                }
            }
        }
    }

    // DIALOGS
    if (showEditorDialog) {
        TimetableSessionEditorDialog(
            dateKey = editingSession?.dateKey ?: selectedDateKey,
            existing = editingSession,
            onDismiss = { showEditorDialog = false },
            onSubmit = { submission ->
                showEditorDialog = false
                submitEditor(submission, forceSave = false)
            }
        )
    }

    if (conflictPrompt != null) {
        val pending = conflictPrompt!!
        ConflictResolutionDialog(
            conflicts = pending.conflicts,
            suggestedStartMillis = pending.suggestedStartMillis,
            onUseSuggestedSlot = {
                conflictPrompt = null
                submitEditor(
                    pending.submission.copy(startMillis = pending.suggestedStartMillis),
                    forceSave = true
                )
            },
            onSaveAnyway = {
                conflictPrompt = null
                submitEditor(pending.submission, forceSave = true)
            },
            onDismiss = { conflictPrompt = null }
        )
    }

    if (reviewingSession != null) {
        val target = reviewingSession!!
        SessionCompletionReviewDialog(
            item = target,
            onDismiss = { reviewingSession = null },
            onSubmit = { outcome, mins, diff, und, reason ->
                reviewingSession = null
                PreSessionReminderScheduler.cancelReminder(context, target.session.id)
                viewModel.completeWithReview(
                    sessionId = target.session.id,
                    outcomeStatus = outcome,
                    actualMinutes = mins,
                    difficulty = diff,
                    understanding = und,
                    incompleteReason = reason,
                    onDone = onShowMessage
                )
            }
        )
    }

    if (addingSubTaskForSessionId != null) {
        val targetId = addingSubTaskForSessionId!!
        AddSubTaskQuickDialog(
            onDismiss = { addingSubTaskForSessionId = null },
            onAdd = { title, mins, note ->
                addingSubTaskForSessionId = null
                viewModel.addSubTask(targetId, title, mins, note, onShowMessage)
            }
        )
    }

    if (deletingSession != null) {
        val target = deletingSession!!
        AlertDialog(
            onDismissRequest = { deletingSession = null },
            containerColor = SurfacePrimary,
            title = { Text("Delete Activity?", color = StatusError) },
            text = {
                Text(
                    "Delete \"${target.session.title}\"" +
                        (if (target.subTasks.isNotEmpty()) " and its ${target.subTasks.size} Hybrid Mode subtask(s)?" else "?"),
                    color = TextPrimary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        deletingSession = null
                        PreSessionReminderScheduler.cancelReminder(context, target.session.id)
                        viewModel.deleteSession(target.session.id, onShowMessage)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError, contentColor = TextPrimary)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingSession = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun WeekStripCard(
    selectedDate: LocalDate,
    sessionsByDate: Map<String, List<TimetableSessionModel>>,
    onSelectDate: (LocalDate) -> Unit
) {
    val monday = selectedDate.with(DayOfWeek.MONDAY)
    val days = (0..6).map { monday.plusDays(it.toLong()) }

    AmoledCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            days.forEach { day ->
                val key = DateTimeUtils.dateKeyFor(day)
                val count = sessionsByDate[key]?.size ?: 0
                val isSelected = day == selectedDate
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) PurpleContainer else SurfaceSecondary,
                    border = BorderStroke(1.dp, if (isSelected) PurpleAccent else SurfaceBorder),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp)
                        .clickable { onSelectDate(day) }
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(2),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) PurpleAccent else TextSecondary
                        )
                        Text(
                            text = day.dayOfMonth.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (count > 0) PurpleAccent else Color.Transparent)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthCalendarCard(
    selectedDate: LocalDate,
    sessionsByDate: Map<String, List<TimetableSessionModel>>,
    onSelectDate: (LocalDate) -> Unit
) {
    val ym = YearMonth.of(selectedDate.year, selectedDate.month)
    val firstDayOfMonth = ym.atDay(1)
    val leadingEmpty = (firstDayOfMonth.dayOfWeek.value - 1).coerceIn(0, 6)
    val daysInMonth = ym.lengthOfMonth()
    val totalCells = ((leadingEmpty + daysInMonth + 6) / 7) * 7

    AmoledCard {
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                Text(
                    text = d,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        val rows = totalCells / 7
        for (r in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (c in 0..6) {
                    val cellIndex = r * 7 + c
                    val dayNum = cellIndex - leadingEmpty + 1
                    if (dayNum in 1..daysInMonth) {
                        val cellDate = ym.atDay(dayNum)
                        val key = DateTimeUtils.dateKeyFor(cellDate)
                        val hasSessions = !sessionsByDate[key].isNullOrEmpty()
                        val isSelected = cellDate == selectedDate
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) PurpleContainer else Color.Transparent)
                                .clickable { onSelectDate(cellDate) }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = dayNum.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) PurpleAccent else TextPrimary
                                )
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(if (hasSessions) PurpleAccent else Color.Transparent)
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun VisualTimelineRow(
    item: TimetableSessionModel,
    isCurrentTimeInside: Boolean,
    onReviewComplete: () -> Unit,
    onShiftPlus30: () -> Unit
) {
    val planned = item.session.plannedDurationMinutes.coerceAtLeast(1)
    val actualFraction = (item.session.actualDurationMinutes.toFloat() / planned.toFloat()).coerceIn(0f, 1f)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier.width(70.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = DateTimeUtils.formatMillisAsTime(item.session.plannedStartMillis),
                style = MaterialTheme.typography.labelSmall,
                color = if (isCurrentTimeInside) PurpleAccent else TextSecondary
            )
            if (isCurrentTimeInside) {
                StatusPill(text = "NOW", accentColor = StatusSuccess)
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        AmoledCard(
            borderColor = if (isCurrentTimeInside) PurpleAccent else SurfaceBorder,
            modifier = Modifier.weight(1f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(item.session.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                StatusPill(text = item.session.status.name.replace("_", " "))
            }
            Text(
                text = "Planned: ${DateTimeUtils.formatMinutes(planned)}  •  Actual: ${DateTimeUtils.formatMinutes(item.session.actualDurationMinutes)}" +
                    (item.startDelayMinutes?.let { d ->
                        when {
                            d > 0 -> "  •  +${d}m late"
                            d < 0 -> "  •  ${-d}m early"
                            else -> "  •  On time"
                        }
                    } ?: ""),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { actualFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(6.dp)),
                color = if (item.session.status == SessionStatus.COMPLETED) StatusSuccess else PurpleAccent,
                trackColor = SurfaceSecondary,
                strokeCap = StrokeCap.Round
            )
            if (item.session.status != SessionStatus.COMPLETED) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = onReviewComplete) {
                        Text("Complete / Review", color = StatusSuccess, style = MaterialTheme.typography.labelSmall)
                    }
                    if (item.session.elasticityType != ElasticityType.FIXED) {
                        TextButton(onClick = onShiftPlus30) {
                            Text("Move +30m", color = PurpleAccent, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimetableBlockCard(
    item: TimetableSessionModel,
    showDateBadge: Boolean,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onReviewComplete: () -> Unit,
    onShift: (Int) -> Unit,
    onToggleSubTask: (Long) -> Unit,
    onAddSubTask: () -> Unit,
    onDeleteSubTask: (Long) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val s = item.session
    val isFixed = s.elasticityType == ElasticityType.FIXED

    AmoledCard(
        borderColor = when (s.status) {
            SessionStatus.RUNNING -> PurpleAccent
            SessionStatus.COMPLETED -> StatusSuccess.copy(alpha = 0.5f)
            SessionStatus.MISSED -> StatusError.copy(alpha = 0.55f)
            SessionStatus.PAUSED -> StatusWarning.copy(alpha = 0.55f)
            else -> SurfaceBorder
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${DateTimeUtils.formatMillisAsTime(s.plannedStartMillis)} - ${DateTimeUtils.formatMillisAsTime(s.plannedEndMillis)}",
                style = MaterialTheme.typography.labelLarge,
                color = PurpleAccent
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isFixed) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Fixed", tint = StatusWarning, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                }
                StatusPill(text = s.status.name.replace("_", " "))
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(s.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)

        Spacer(modifier = Modifier.height(4.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (showDateBadge) StatusPill(text = DateTimeUtils.formatDateKeyDisplay(item.dateKey))
            StatusPill(text = s.taskType.name.replace("_", " "))
            StatusPill(text = "P${s.priorityScore}")
            StatusPill(
                text = s.elasticityType.name,
                accentColor = if (isFixed) StatusWarning else TextSecondary
            )
            if (item.isHybridMode) StatusPill(text = "Hybrid", accentColor = StatusSuccess)
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Planned: ${DateTimeUtils.formatMinutes(s.plannedDurationMinutes)}  |  Actual: ${DateTimeUtils.formatMinutes(s.actualDurationMinutes)}" +
                (item.startDelayMinutes?.let { d ->
                    if (d > 0) "  |  Delay +${d}m" else if (d < 0) "  |  Early ${-d}m" else "  |  On time"
                } ?: ""),
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )

        // HYBRID MODE SUBTASKS SECTION
        if (item.isHybridMode || item.subTasks.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = SurfaceBorder)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hybrid Subtasks (${item.completedSubTasksCount}/${item.subTasks.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = PurpleAccent
                )
                TextButton(onClick = onAddSubTask) {
                    Text("+ Subtask", color = PurpleAccent, style = MaterialTheme.typography.labelSmall)
                }
            }
            if (item.subTasks.isNotEmpty()) {
                LinearProgressIndicator(
                    progress = { item.subTaskProgressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(6.dp)),
                    color = StatusSuccess,
                    trackColor = SurfaceSecondary,
                    strokeCap = StrokeCap.Round
                )
                Spacer(modifier = Modifier.height(6.dp))
                item.subTasks.forEach { sub ->
                    val done = sub.status == SessionStatus.COMPLETED
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleSubTask(sub.id) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = "Toggle subtask",
                            tint = if (done) StatusSuccess else TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sub.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (done) TextMuted else TextPrimary
                            )
                            Text(
                                text = "${DateTimeUtils.formatMillisAsTime(sub.plannedStartMillis)} - ${DateTimeUtils.formatMillisAsTime(sub.plannedEndMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        IconButton(onClick = { onDeleteSubTask(sub.id) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove subtask", tint = StatusError, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }

        // ACTION BAR
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                when (s.status) {
                    SessionStatus.RUNNING -> {
                        OutlinedButton(onClick = onPause, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                            Icon(Icons.Rounded.Pause, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(16.dp))
                            Text(" Pause", color = TextPrimary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    SessionStatus.PAUSED -> {
                        Button(
                            onClick = onResume,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" Resume", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    SessionStatus.COMPLETED -> Unit
                    else -> {
                        Button(
                            onClick = onStart,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" Start", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                if (s.status != SessionStatus.COMPLETED) {
                    OutlinedButton(onClick = onReviewComplete, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                        Text("Finish", color = StatusSuccess, style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (!isFixed && s.status != SessionStatus.COMPLETED) {
                    TextButton(onClick = { onShift(30) }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text("+30m", color = PurpleAccent, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Row {
                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = TextSecondary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = StatusError, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

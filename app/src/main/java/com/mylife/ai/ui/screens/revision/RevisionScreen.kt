package com.mylife.ai.ui.screens.revision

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mylife.ai.domain.revision.RevisionCardModel
import com.mylife.ai.domain.revision.RevisionEngine
import com.mylife.ai.domain.revision.RevisionQueueSection
import com.mylife.ai.ui.components.AmoledCard
import com.mylife.ai.ui.components.EmptyStateCard
import com.mylife.ai.ui.components.MetricTile
import com.mylife.ai.ui.components.SectionHeader
import com.mylife.ai.ui.components.StatusPill
import com.mylife.ai.ui.theme.AmoledBlack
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
import java.time.LocalDate
import java.time.YearMonth

private enum class RevisionHubTab(val label: String) {
    QUEUE("Queue"),
    CALENDAR("Calendar"),
    ANALYTICS("Analytics")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RevisionScreen(
    viewModel: RevisionViewModel,
    onNavigateBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val hub by viewModel.hubData.collectAsStateWithLifecycle()

    var activeTab by rememberSaveable { mutableStateOf(RevisionHubTab.QUEUE) }
    var selectedSection by rememberSaveable { mutableStateOf(RevisionQueueSection.DUE_TODAY) }
    var calendarMonthDateKey by rememberSaveable { mutableStateOf(DateTimeUtils.todayDateKey()) }
    var selectedCalendarDateKey by rememberSaveable { mutableStateOf(DateTimeUtils.todayDateKey()) }

    var activeSessionCard by remember { mutableStateOf<RevisionCardModel?>(null) }
    var showConfigDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = AmoledBlack,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Smart Revision Engine", color = TextPrimary, style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Intervals: ${RevisionEngine.formatIntervalsCsv(hub.config.intervalsDays)}d",
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                },
                actions = {
                    IconButton(onClick = { showConfigDialog = true }) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Customize Intervals", tint = PurpleAccent)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfacePrimary)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // TOP MODE TABS: QUEUE | CALENDAR | ANALYTICS
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RevisionHubTab.entries.forEach { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f),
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

            when (activeTab) {
                RevisionHubTab.QUEUE -> {
                    // 5 SEPARATE QUEUE SECTIONS
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                RevisionQueueSection.DUE_TODAY to hub.dueToday.size,
                                RevisionQueueSection.OVERDUE to hub.overdue.size,
                                RevisionQueueSection.UPCOMING to hub.upcoming.size,
                                RevisionQueueSection.DIFFICULT to hub.difficultTopics.size,
                                RevisionQueueSection.COMPLETED to hub.completed.size
                            ).forEach { (section, count) ->
                                FilterChip(
                                    selected = selectedSection == section,
                                    onClick = { selectedSection = section },
                                    label = { Text("${section.label} ($count)", style = MaterialTheme.typography.labelSmall) },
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

                    val activeList = when (selectedSection) {
                        RevisionQueueSection.DUE_TODAY -> hub.dueToday
                        RevisionQueueSection.OVERDUE -> hub.overdue
                        RevisionQueueSection.UPCOMING -> hub.upcoming
                        RevisionQueueSection.DIFFICULT -> hub.difficultTopics
                        RevisionQueueSection.COMPLETED -> hub.completed
                    }

                    if (activeList.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.History,
                                title = "No Topics in ${selectedSection.label}",
                                description = "Mark topics studied in Study Vault or add topics from Home to populate your adaptive spaced revision queue."
                            )
                        }
                    } else {
                        items(activeList, key = { it.id }) { card ->
                            RevisionQueueCard(
                                card = card,
                                onStartRecall = { activeSessionCard = card },
                                onRescheduleDays = { days ->
                                    viewModel.rescheduleRevision(card.id, days, onShowMessage)
                                }
                            )
                        }
                    }
                }

                RevisionHubTab.CALENDAR -> {
                    item {
                        SectionHeader(
                            title = "7-Day Revision Load",
                            subtitle = "Daily cap: ${hub.config.maxRevisionsPerDay} topics/day to prevent overload"
                        )
                    }
                    item {
                        AmoledCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                hub.weeklyLoadByDateKey.entries.forEach { (dayKey, count) ->
                                    val fraction = (count.toFloat() / hub.config.maxRevisionsPerDay.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                                    val overloaded = count > hub.config.maxRevisionsPerDay
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(DateTimeUtils.formatDateKeyDisplay(dayKey), style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                            Text(
                                                text = "$count topic(s)" + if (overloaded) " (Heavy)" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (overloaded) StatusError else PurpleAccent
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { fraction },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(6.dp)),
                                            color = if (overloaded) StatusError else PurpleAccent,
                                            trackColor = SurfaceSecondary,
                                            strokeCap = StrokeCap.Round
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val monthDate = DateTimeUtils.parseDateKey(calendarMonthDateKey)
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {
                                calendarMonthDateKey = DateTimeUtils.dateKeyFor(monthDate.minusMonths(1))
                            }) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Prev Month", tint = TextPrimary)
                            }
                            Text(
                                text = DateTimeUtils.formatMonthYear(monthDate),
                                style = MaterialTheme.typography.titleMedium,
                                color = PurpleAccent
                            )
                            IconButton(onClick = {
                                calendarMonthDateKey = DateTimeUtils.dateKeyFor(monthDate.plusMonths(1))
                            }) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "Next Month", tint = TextPrimary)
                            }
                        }
                    }

                    item {
                        RevisionMonthGrid(
                            monthDate = monthDate,
                            selectedDateKey = selectedCalendarDateKey,
                            countsByDateKey = hub.calendarCountByDateKey,
                            onSelectDate = { selectedCalendarDateKey = DateTimeUtils.dateKeyFor(it) }
                        )
                    }

                    val allPending = hub.overdue + hub.dueToday + hub.upcoming
                    val selectedDayItems = allPending.filter {
                        RevisionEngine.dateKeyFromMillis(it.dueAtMillis) == selectedCalendarDateKey
                    }

                    item {
                        SectionHeader(
                            title = "Scheduled on ${DateTimeUtils.formatDateKeyDisplay(selectedCalendarDateKey)}",
                            subtitle = "${selectedDayItems.size} topic(s)"
                        )
                    }
                    if (selectedDayItems.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.CalendarMonth,
                                title = "No Revisions Due on This Date",
                                description = "Select a highlighted date on the calendar to review its topics."
                            )
                        }
                    } else {
                        items(selectedDayItems, key = { it.id }) { card ->
                            RevisionQueueCard(
                                card = card,
                                onStartRecall = { activeSessionCard = card },
                                onRescheduleDays = { days ->
                                    viewModel.rescheduleRevision(card.id, days, onShowMessage)
                                }
                            )
                        }
                    }
                }

                RevisionHubTab.ANALYTICS -> {
                    val a = hub.analytics
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetricTile("Total Revisions", a.totalRevisions.toString(), Modifier.weight(1f))
                            MetricTile("Consistency", "${a.consistencyPercent}%", Modifier.weight(1f), PurpleAccent)
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetricTile("Strong Recalls", a.successfulRecalls.toString(), Modifier.weight(1f), StatusSuccess)
                            MetricTile("Failed Recalls", a.failedRecalls.toString(), Modifier.weight(1f), StatusError)
                            MetricTile("Repeated Weak", a.repeatedlyForgottenTopicsCount.toString(), Modifier.weight(1f), StatusWarning)
                        }
                    }

                    item {
                        SectionHeader(
                            title = "Subject-Wise Retention",
                            subtitle = "Based on real recorded revision & topic retention logs"
                        )
                    }

                    if (a.subjectRetentionStats.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.BarChart,
                                title = "No Retention Analytics Yet",
                                description = "Complete active recall revision sessions to see real subject-wise retention performance."
                            )
                        }
                    } else {
                        items(a.subjectRetentionStats, key = { it.subjectName }) { stat ->
                            AmoledCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(stat.subjectName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    StatusPill(
                                        text = "${stat.averageRetentionPercent}% Retention",
                                        accentColor = if (stat.averageRetentionPercent >= 70) StatusSuccess else StatusWarning
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { (stat.averageRetentionPercent / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(6.dp)),
                                    color = if (stat.averageRetentionPercent >= 70) StatusSuccess else PurpleAccent,
                                    trackColor = SurfaceSecondary,
                                    strokeCap = StrokeCap.Round
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Total: ${stat.totalRevisions} • Strong: ${stat.successfulRecalls} • Failed: ${stat.failedRecalls}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (activeSessionCard != null) {
        val target = activeSessionCard!!
        GuidedRevisionSessionDialog(
            card = target,
            notes = hub.notesByTopicId[target.topicId].orEmpty(),
            onDismiss = { activeSessionCard = null },
            onSubmit = { rating, solvedNow ->
                activeSessionCard = null
                viewModel.submitGuidedRecall(target.id, rating, solvedNow, onShowMessage)
            }
        )
    }

    if (showConfigDialog) {
        RevisionConfigDialog(
            config = hub.config,
            onDismiss = { showConfigDialog = false },
            onSave = { csv, maxPerDay ->
                showConfigDialog = false
                viewModel.saveCustomConfig(csv, maxPerDay, onShowMessage)
            }
        )
    }
}

@Composable
private fun RevisionQueueCard(
    card: RevisionCardModel,
    onStartRecall: () -> Unit,
    onRescheduleDays: (Int) -> Unit
) {
    val accent = when {
        card.isCompleted -> StatusSuccess
        card.isOverdue || card.needsConceptualRelearning -> StatusError
        card.isDueToday -> StatusWarning
        else -> PurpleAccent
    }

    AmoledCard(borderColor = accent.copy(alpha = 0.55f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${card.subjectName} • Step #${card.revisionStep}",
                style = MaterialTheme.typography.labelLarge,
                color = PurpleAccent
            )
            StatusPill(
                text = if (card.isCompleted) "Completed" else "Urgency ${card.urgencyScore}",
                accentColor = accent
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(card.topicTitle, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Text(
            text = "Due: ${DateTimeUtils.formatShortDate(card.dueAtMillis)}" +
                (card.lastStudiedAtMillis?.let { " • Last Studied: ${DateTimeUtils.formatShortDate(it)}" } ?: "") +
                (card.lastRecallRating?.let { " • Last: ${it.name.replace("_", " ")}" } ?: ""),
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(card.whyDueReason, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)

        if (card.needsConceptualRelearning && !card.isCompleted) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Warning, contentDescription = null, tint = StatusError, modifier = Modifier.size(16.dp))
                Text(
                    text = "Weak Topic (${card.failedCount} failed) — Conceptual re-learning recommended",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusError
                )
            }
        }

        if (!card.isCompleted) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onStartRecall,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Active Recall", style = MaterialTheme.typography.labelLarge)
                }
                Row {
                    TextButton(onClick = { onRescheduleDays(1) }) {
                        Text("+1d", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(onClick = { onRescheduleDays(3) }) {
                        Text("+3d", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun RevisionMonthGrid(
    monthDate: LocalDate,
    selectedDateKey: String,
    countsByDateKey: Map<String, Int>,
    onSelectDate: (LocalDate) -> Unit
) {
    val ym = YearMonth.of(monthDate.year, monthDate.month)
    val firstDay = ym.atDay(1)
    val leadingEmpty = (firstDay.dayOfWeek.value - 1).coerceIn(0, 6)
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
                    val dayNum = (r * 7 + c) - leadingEmpty + 1
                    if (dayNum in 1..daysInMonth) {
                        val date = ym.atDay(dayNum)
                        val key = DateTimeUtils.dateKeyFor(date)
                        val count = countsByDateKey[key] ?: 0
                        val selected = key == selectedDateKey
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    when {
                                        selected -> PurpleContainer
                                        count > 0 -> SurfaceSecondary
                                        else -> Color.Transparent
                                    }
                                )
                                .clickable { onSelectDate(date) }
                                .padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = dayNum.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) PurpleAccent else TextPrimary
                                )
                                if (count > 0) {
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PurpleAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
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

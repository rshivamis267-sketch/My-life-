package com.mylife.ai.ui.screens.progress

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mylife.ai.data.repository.AutopsyCandidateSession
import com.mylife.ai.data.repository.DailyStudyBar
import com.mylife.ai.domain.usecase.SessionAutopsyFactor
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

private enum class AnalyticsTab(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    SUBJECTS("Subjects"),
    LEARNING("Learning"),
    AUTOPSY("Autopsy")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProgressScreen(
    viewModel: ProgressViewModel,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit = {}
) {
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    var activeTab by rememberSaveable { mutableStateOf(AnalyticsTab.DAILY) }
    var autopsyTarget by remember { mutableStateOf<AutopsyCandidateSession?>(null) }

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
                    Text(
                        text = "Progress Analytics",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "100% real local database metrics • Zero fake stats",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = TextPrimary)
                }
            }
        }

        // DASHBOARD SECTION CHIPS
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AnalyticsTab.entries.forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = {
                            val badge = if (tab == AnalyticsTab.AUTOPSY && analytics.autopsyCandidates.isNotEmpty()) {
                                " (${analytics.autopsyCandidates.size})"
                            } else ""
                            Text("${tab.label}$badge", style = MaterialTheme.typography.labelSmall)
                        },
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
            AnalyticsTab.DAILY -> {
                val d = analytics.daily
                item {
                    AmoledCard {
                        SectionHeader(
                            title = "Today's Execution",
                            subtitle = "${d.completionPercent}% of planned time achieved"
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { (d.completionPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            color = PurpleAccent,
                            trackColor = SurfaceSecondary,
                            strokeCap = StrokeCap.Round
                        )
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile("Planned Today", DateTimeUtils.formatMinutes(d.plannedMinutes), Modifier.weight(1f))
                        MetricTile("Actual Studied", DateTimeUtils.formatMinutes(d.actualMinutes), Modifier.weight(1f), PurpleAccent)
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile("Focus Time", DateTimeUtils.formatMinutes(d.focusMinutes), Modifier.weight(1f), StatusSuccess)
                        MetricTile(
                            label = "Missed Today",
                            value = d.missedSessions.toString(),
                            modifier = Modifier.weight(1f),
                            accentColor = if (d.missedSessions > 0) StatusError else TextPrimary
                        )
                    }
                }
            }

            AnalyticsTab.WEEKLY -> {
                val w = analytics.weekly
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile("7-Day Study", DateTimeUtils.formatMinutes(w.totalStudyMinutes), Modifier.weight(1f), PurpleAccent)
                        MetricTile("Consistency", "${w.activeDaysCount} / 7 days", Modifier.weight(1f), StatusSuccess)
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile("Completed", w.completedSessions.toString(), Modifier.weight(1f), StatusSuccess)
                        MetricTile(
                            label = "Missed (7d)",
                            value = w.missedSessions.toString(),
                            modifier = Modifier.weight(1f),
                            accentColor = if (w.missedSessions > 0) StatusError else TextPrimary
                        )
                    }
                }
                item {
                    WeeklyBarChartCard(bars = w.dailyBars)
                }
            }

            AnalyticsTab.SUBJECTS -> {
                if (analytics.subjects.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.BarChart,
                            title = "No Subjects Tracked Yet",
                            description = "Add subjects in Study Vault and log study sessions to inspect subject-wise duration, weakness, recall, and revision efficiency."
                        )
                    }
                } else {
                    items(analytics.subjects, key = { it.subjectId }) { sub ->
                        val accent = parseSubjectColor(sub.colorHex)
                        val topicFraction = if (sub.totalTopics > 0) {
                            sub.completedTopics.toFloat() / sub.totalTopics.toFloat()
                        } else 0f
                        AmoledCard(borderColor = accent.copy(alpha = 0.45f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                    Text(sub.subjectName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                }
                                StatusPill(text = DateTimeUtils.formatMinutes(sub.studyMinutes), accentColor = accent)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { topicFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                                color = accent,
                                trackColor = SurfaceSecondary,
                                strokeCap = StrokeCap.Round
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                StatusPill(text = "Topics ${sub.completedTopics}/${sub.totalTopics}")
                                StatusPill(text = "Recall ${sub.averageRecallPercent}%", accentColor = StatusSuccess)
                                StatusPill(text = "Rev Eff ${sub.revisionEfficiencyPercent}%")
                                StatusPill(
                                    text = "Weakness ${sub.weaknessPercent}%",
                                    accentColor = if (sub.weaknessPercent >= 65) StatusWarning else TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            AnalyticsTab.LEARNING -> {
                val l = analytics.learning
                item {
                    AmoledCard {
                        SectionHeader(
                            title = "4-Dimension Learning Averages",
                            subtitle = "Calculated across ${l.totalTopics} tracked topic(s)"
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LearningDimensionRow("Understanding", l.averageUnderstanding)
                        Spacer(modifier = Modifier.height(8.dp))
                        LearningDimensionRow("Recall", l.averageRecall)
                        Spacer(modifier = Modifier.height(8.dp))
                        LearningDimensionRow("Practice", l.averagePractice)
                        Spacer(modifier = Modifier.height(8.dp))
                        LearningDimensionRow("Retention", l.averageRetention)
                    }
                }
                item {
                    AmoledCard {
                        SectionHeader(title = "Topic Mastery Distribution")
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPill(text = "Mastered: ${l.masteredTopics}", accentColor = StatusSuccess)
                            StatusPill(text = "Strong: ${l.strongTopics}", accentColor = Color(0xFF38BDF8))
                            StatusPill(text = "In Progress: ${l.learningTopics}", accentColor = PurpleAccent)
                            StatusPill(text = "Weak: ${l.weakTopics}", accentColor = StatusWarning)
                            StatusPill(text = "Not Started: ${l.notStartedTopics}", accentColor = TextMuted)
                        }
                    }
                }
            }

            AnalyticsTab.AUTOPSY -> {
                item {
                    SectionHeader(
                        title = "Session Autopsy",
                        subtitle = "Practical reflection on missed or partial sessions to improve future scheduling"
                    )
                }
                if (analytics.autopsyCandidates.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Psychology,
                            title = "No Missed or Partial Sessions",
                            description = "When a session is missed or partially completed, run a quick 15-second Session Autopsy here so you can fix root planning issues."
                        )
                    }
                } else {
                    items(analytics.autopsyCandidates, key = { it.id }) { candidate ->
                        AmoledCard(
                            borderColor = if (candidate.alreadyReviewed) StatusSuccess.copy(alpha = 0.45f)
                            else StatusWarning.copy(alpha = 0.55f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(candidate.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        text = "${DateTimeUtils.formatDateKeyDisplay(candidate.dateKey)} • Planned ${candidate.plannedMinutes}m / Actual ${candidate.actualMinutes}m",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                StatusPill(
                                    text = if (candidate.alreadyReviewed) "Reviewed" else candidate.status.name.replace("_", " "),
                                    accentColor = if (candidate.alreadyReviewed) StatusSuccess else StatusWarning
                                )
                            }
                            if (candidate.notes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(candidate.notes, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { autopsyTarget = candidate },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = if (candidate.alreadyReviewed) "Add Follow-up Reflection" else "Run Session Autopsy",
                                    color = PurpleAccent,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (autopsyTarget != null) {
        val target = autopsyTarget!!
        SessionAutopsyDialog(
            candidate = target,
            onDismiss = { autopsyTarget = null },
            onSave = { factors, note ->
                autopsyTarget = null
                viewModel.submitAutopsy(target.id, factors, note, onShowMessage)
            }
        )
    }
}

@Composable
private fun WeeklyBarChartCard(bars: List<DailyStudyBar>) {
    val maxMinutes = (bars.maxOfOrNull { maxOf(it.actualMinutes, it.plannedMinutes) } ?: 60).coerceAtLeast(60)

    AmoledCard {
        SectionHeader(
            title = "Last 7 Days Activity",
            subtitle = "Purple = Actual Studied • Track = Planned"
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            bars.forEach { bar ->
                val actualFrac = (bar.actualMinutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        text = if (bar.actualMinutes > 0) "${bar.actualMinutes}m" else "0",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (bar.actualMinutes > 0) PurpleAccent else TextMuted
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .height(80.dp)
                            .fillMaxWidth(0.5f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(SurfaceSecondary),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((80f * actualFrac).dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(PurpleAccent)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = bar.shortDayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun LearningDimensionRow(label: String, score: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text("$score%", style = MaterialTheme.typography.labelSmall, color = TextPrimary, fontWeight = FontWeight.SemiBold)
        }
        LinearProgressIndicator(
            progress = { (score / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(6.dp)),
            color = if (score >= 75) StatusSuccess else PurpleAccent,
            trackColor = SurfaceSecondary,
            strokeCap = StrokeCap.Round
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionAutopsyDialog(
    candidate: AutopsyCandidateSession,
    onDismiss: () -> Unit,
    onSave: (List<SessionAutopsyFactor>, String) -> Unit
) {
    val selectedFactors = remember(candidate.id) { mutableStateListOf<SessionAutopsyFactor>() }
    var note by remember(candidate.id) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = {
            Column {
                Text("Session Autopsy", color = TextPrimary)
                Text(candidate.title, style = MaterialTheme.typography.bodyMedium, color = PurpleAccent)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Select what disrupted this session (planning diagnosis only):",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SessionAutopsyFactor.entries.forEach { factor ->
                        val selected = factor in selectedFactors
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (selected) selectedFactors.remove(factor) else selectedFactors.add(factor)
                            },
                            label = { Text(factor.label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PurpleContainer,
                                selectedLabelColor = PurpleAccent,
                                containerColor = SurfaceSecondary,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Optional Takeaway for Next Time") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PurpleAccent,
                        unfocusedBorderColor = SurfaceBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = selectedFactors.isNotEmpty() || note.isNotBlank(),
                onClick = { onSave(selectedFactors.toList(), note.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
            ) { Text("Save Autopsy") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

private fun parseSubjectColor(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(PurpleAccent)

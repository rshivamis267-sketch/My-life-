package com.mylife.ai.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mylife.ai.ui.components.AmoledCard
import com.mylife.ai.ui.components.MetricTile
import com.mylife.ai.ui.components.SectionHeader
import com.mylife.ai.ui.components.StatusPill
import com.mylife.ai.ui.navigation.TopLevelDestination
import com.mylife.ai.ui.theme.PurpleAccent
import com.mylife.ai.ui.theme.StatusSuccess
import com.mylife.ai.ui.theme.StatusWarning
import com.mylife.ai.ui.theme.SurfaceSecondary
import com.mylife.ai.ui.theme.TextPrimary
import com.mylife.ai.ui.theme.TextSecondary
import com.mylife.ai.utils.DateTimeUtils

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenSettings: () -> Unit,
    onNavigateToTab: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val overview = state.overview
    val plannedTarget = if (overview.plannedMinutesToday > 0) {
        overview.plannedMinutesToday
    } else {
        state.settings.dailyStudyGoalMinutes
    }
    val progressFraction = if (plannedTarget > 0) {
        (overview.actualMinutesToday.toFloat() / plannedTarget.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val progressPercent = (progressFraction * 100).toInt()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MYLIFE AI",
                        style = MaterialTheme.typography.labelLarge,
                        color = PurpleAccent
                    )
                    if (state.settings.greetingsEnabled) {
                        Text(
                            text = DateTimeUtils.greetingForHour(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = DateTimeUtils.formattedTodayDisplay(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = TextPrimary
                    )
                }
            }
        }

        item {
            AmoledCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Today's Study Progress",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    StatusPill(text = "$progressPercent%")
                }

                Spacer(modifier = Modifier.height(12.dp))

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

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = "Planned Today",
                        value = DateTimeUtils.formatMinutes(overview.plannedMinutesToday),
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Actual Studied",
                        value = DateTimeUtils.formatMinutes(overview.actualMinutesToday),
                        modifier = Modifier.weight(1f),
                        accentColor = PurpleAccent
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = "Completed Sessions",
                        value = overview.completedSessionsToday.toString(),
                        modifier = Modifier.weight(1f),
                        accentColor = StatusSuccess
                    )
                    MetricTile(
                        label = "Pending Sessions",
                        value = overview.pendingSessionsToday.toString(),
                        modifier = Modifier.weight(1f),
                        accentColor = StatusWarning
                    )
                }
            }
        }

        item {
            AmoledCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CenterFocusStrong,
                            contentDescription = null,
                            tint = PurpleAccent
                        )
                        Text(
                            text = "Current Focus Status",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    StatusPill(
                        text = if (overview.activeFocusTitle != null) "ACTIVE" else "IDLE"
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = overview.activeFocusTitle
                        ?: "No focus session is currently active. Focus Mode launches in Phase 6.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        item {
            AmoledCard {
                SectionHeader(
                    title = "Upcoming Task",
                    actionLabel = "Timetable",
                    onActionClick = { onNavigateToTab(TopLevelDestination.TIMETABLE.route) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (overview.upcomingSessionTitle != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = PurpleAccent
                        )
                        Column {
                            Text(
                                text = overview.upcomingSessionTitle,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            )
                            if (overview.upcomingSessionTime != null) {
                                Text(
                                    text = "Starts at ${overview.upcomingSessionTime}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "No sessions scheduled for today yet. Your daily timeline will populate once timetable sessions are created.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        item {
            AmoledCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = PurpleAccent
                        )
                        Text(
                            text = "Revision Due",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    StatusPill(text = "${overview.dueRevisionsCount} due")
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (overview.dueRevisionsCount == 0) {
                        "No topics are currently due for revision."
                    } else {
                        "${overview.dueRevisionsCount} topic(s) need revision today."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        item {
            AmoledCard {
                SectionHeader(
                    title = "AI Mentor Recommendation",
                    actionLabel = "Open Mentor",
                    onActionClick = { onNavigateToTab(TopLevelDestination.MENTOR.route) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = PurpleAccent
                    )
                    Text(
                        text = if (overview.totalSubjects == 0 && overview.totalTopics == 0) {
                            "No study data recorded yet. MYLIFE AI never fabricates advice—once you add subjects, topics, and sessions, recommendations will be generated from your real data."
                        } else {
                            "Tracking ${overview.totalSubjects} subject(s) and ${overview.totalTopics} topic(s). Priority-based recommendations activate in Phase 5."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

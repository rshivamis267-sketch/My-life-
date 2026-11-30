package com.mylife.ai.ui.screens.progress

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
import androidx.compose.material.icons.rounded.BarChart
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mylife.ai.ui.components.AmoledCard
import com.mylife.ai.ui.components.EmptyStateCard
import com.mylife.ai.ui.components.MetricTile
import com.mylife.ai.ui.components.SectionHeader
import com.mylife.ai.ui.theme.PurpleAccent
import com.mylife.ai.ui.theme.StatusSuccess
import com.mylife.ai.ui.theme.SurfaceSecondary
import com.mylife.ai.ui.theme.TextPrimary
import com.mylife.ai.ui.theme.TextSecondary
import com.mylife.ai.utils.DateTimeUtils

@Composable
fun ProgressScreen(
    viewModel: ProgressViewModel,
    onOpenSettings: () -> Unit
) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()

    val revisionFraction = if (overview.totalRevisions > 0) {
        overview.completedRevisions.toFloat() / overview.totalRevisions.toFloat()
    } else {
        0f
    }
    val learningFraction = if (overview.totalTopics > 0) {
        overview.completedTopics.toFloat() / overview.totalTopics.toFloat()
    } else {
        0f
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Progress",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "100% real local database analytics",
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = "Daily Consistency (7d)",
                    value = "${overview.activeStudyDaysLast7} / 7 days",
                    modifier = Modifier.weight(1f),
                    accentColor = StatusSuccess
                )
                MetricTile(
                    label = "Weekly Study Hours",
                    value = DateTimeUtils.formatMinutes(overview.weeklyActualMinutes),
                    modifier = Modifier.weight(1f),
                    accentColor = PurpleAccent
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = "Completed Sessions",
                    value = overview.totalCompletedSessions.toString(),
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Tracked Subjects",
                    value = overview.totalSubjects.toString(),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            AmoledCard {
                SectionHeader(
                    title = "Revision Performance",
                    subtitle = "${overview.completedRevisions} of ${overview.totalRevisions} completed"
                )
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { revisionFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    color = PurpleAccent,
                    trackColor = SurfaceSecondary,
                    strokeCap = StrokeCap.Round
                )
            }
        }

        item {
            AmoledCard {
                SectionHeader(
                    title = "Learning Progress",
                    subtitle = "${overview.completedTopics} of ${overview.totalTopics} topics completed"
                )
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { learningFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    color = StatusSuccess,
                    trackColor = SurfaceSecondary,
                    strokeCap = StrokeCap.Round
                )
            }
        }

        item {
            if (overview.totalSubjects == 0 && overview.totalCompletedSessions == 0) {
                EmptyStateCard(
                    icon = Icons.Rounded.BarChart,
                    title = "Subject-Wise Performance Awaits Real Data",
                    description = "All metrics above are queried directly from Room SQLite. Once you complete sessions and track subjects, detailed subject analytics will appear here automatically."
                )
            } else {
                AmoledCard {
                    SectionHeader(
                        title = "Subject-Wise Performance",
                        subtitle = "${overview.totalSubjects} subject(s) currently tracked in Room"
                    )
                }
            }
        }
    }
}

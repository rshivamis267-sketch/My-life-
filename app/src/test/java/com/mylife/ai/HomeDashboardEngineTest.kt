package com.mylife.ai

import com.mylife.ai.data.database.entity.RevisionTaskEntity
import com.mylife.ai.data.database.entity.StudySessionEntity
import com.mylife.ai.data.database.entity.SubjectEntity
import com.mylife.ai.data.database.entity.TopicEntity
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.domain.usecase.HomeDashboardEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDashboardEngineTest {

    @Test
    fun computeDailyProgress_calculatesActualRemainingAndPercent() {
        val sessions = listOf(
            StudySessionEntity(
                id = 1L,
                title = "Polity",
                dateKey = "2026-11-30",
                plannedStartMillis = 1000L,
                plannedEndMillis = 7000L,
                plannedDurationMinutes = 120,
                actualDurationMinutes = 90,
                status = SessionStatus.COMPLETED
            ),
            StudySessionEntity(
                id = 2L,
                title = "History",
                dateKey = "2026-11-30",
                plannedStartMillis = 8000L,
                plannedEndMillis = 12000L,
                plannedDurationMinutes = 60,
                actualDurationMinutes = 0,
                status = SessionStatus.UPCOMING
            )
        )

        val progress = HomeDashboardEngine.computeDailyProgress(sessions, dailyGoalMinutes = 360)
        assertEquals(180, progress.plannedMinutes)
        assertEquals(90, progress.actualMinutes)
        assertEquals(90, progress.remainingMinutes)
        assertEquals(1, progress.completedSessions)
        assertEquals(2, progress.totalSessions)
        assertEquals(50, progress.completionPercent)
    }

    @Test
    fun buildNextBestAction_returnsNullWhenDatabaseEmpty() {
        val action = HomeDashboardEngine.buildNextBestAction(
            todaySessions = emptyList(),
            subjectsById = emptyMap(),
            topicsById = emptyMap(),
            pendingRevisions = emptyList(),
            endOfTodayMillis = 1_000_000L
        )
        assertNull(action)
    }

    @Test
    fun buildNextBestAction_prioritizesOverdueRevisionWithReason() {
        val subject = SubjectEntity(id = 1L, name = "Polity", examImportance = 90, personalWeakness = 80)
        val topic = TopicEntity(
            id = 10L,
            partId = 1L,
            chapterId = 1L,
            subjectId = 1L,
            title = "Fundamental Rights",
            recallScore = 35
        )
        val revision = RevisionTaskEntity(
            id = 5L,
            topicId = 10L,
            subjectId = 1L,
            dueAtMillis = 50_000L,
            urgencyScore = 85
        )

        val action = HomeDashboardEngine.buildNextBestAction(
            todaySessions = emptyList(),
            subjectsById = mapOf(1L to subject),
            topicsById = mapOf(10L to topic),
            pendingRevisions = listOf(revision),
            endOfTodayMillis = 200_000_000L
        )

        assertNotNull(action)
        assertTrue(action!!.title.contains("Fundamental Rights"))
        assertTrue(action.reason.contains("high exam importance", ignoreCase = true))
    }

    @Test
    fun computeRevisionAlertSummary_splitsOverdueDueTodayAndUpcoming() {
        val startOfToday = 1_000_000L
        val endOfToday = 2_000_000L
        val endOfWeek = 5_000_000L

        val revisions = listOf(
            RevisionTaskEntity(id = 1L, topicId = 1L, subjectId = 1L, dueAtMillis = 500_000L),
            RevisionTaskEntity(id = 2L, topicId = 2L, subjectId = 1L, dueAtMillis = 1_500_000L),
            RevisionTaskEntity(id = 3L, topicId = 3L, subjectId = 1L, dueAtMillis = 3_000_000L)
        )

        val summary = HomeDashboardEngine.computeRevisionAlertSummary(
            pendingRevisions = revisions,
            startOfTodayMillis = startOfToday,
            endOfTodayMillis = endOfToday,
            endOfWeekMillis = endOfWeek
        )

        assertEquals(1, summary.overdueCount)
        assertEquals(1, summary.dueTodayCount)
        assertEquals(1, summary.upcomingCount)
        assertEquals(3, summary.totalWaitingCount)
    }
}

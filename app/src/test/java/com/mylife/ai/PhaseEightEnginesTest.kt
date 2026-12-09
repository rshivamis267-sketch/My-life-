package com.mylife.ai

import com.mylife.ai.data.database.entity.StudySessionEntity
import com.mylife.ai.data.database.entity.TopicEntity
import com.mylife.ai.data.database.entity.UserSettingsEntity
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.domain.model.TaskType
import com.mylife.ai.domain.scheduler.PriorityAndDependencyEngine
import com.mylife.ai.domain.scheduler.PriorityInput
import com.mylife.ai.domain.usecase.IntelligenceCoachEngine
import com.mylife.ai.domain.usecase.SessionAutopsyFactor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhaseEightEnginesTest {

    @Test
    fun antiProcrastination_offersFiveMinuteStarterForDelayedSessions() {
        val delayed = StudySessionEntity(
            id = 1L,
            title = "Constitutional Amendments",
            dateKey = "2026-12-09",
            plannedStartMillis = 1000L,
            plannedEndMillis = 4000L,
            plannedDurationMinutes = 60,
            status = SessionStatus.RESCHEDULED
        )
        val nudges = IntelligenceCoachEngine.detectAntiProcrastinationNudges(listOf(delayed))
        assertEquals(1, nudges.size)
        assertTrue(nudges.first().fiveMinuteStarter.contains("5 minutes", ignoreCase = true))
    }

    @Test
    fun dominoEffectPredictor_identifiesBlockedDownstreamTopics() {
        val prereq = TopicEntity(id = 1L, partId = 1L, chapterId = 1L, subjectId = 1L, title = "Preamble", isCompleted = false)
        val dep1 = TopicEntity(id = 2L, partId = 1L, chapterId = 1L, subjectId = 1L, title = "Fundamental Rights", prerequisiteTopicId = 1L)
        val dep2 = TopicEntity(id = 3L, partId = 1L, chapterId = 1L, subjectId = 1L, title = "Directive Principles", prerequisiteTopicId = 1L)

        val alerts = IntelligenceCoachEngine.predictDominoEffects(listOf(prereq, dep1, dep2))
        assertEquals(1, alerts.size)
        assertEquals("Preamble", alerts.first().prerequisiteTitle)
        assertEquals(2, alerts.first().blockedDependentTitles.size)
    }

    @Test
    fun tomorrowProtection_flagsOverloadedTomorrow() {
        val heavyTomorrow = StudySessionEntity(
            id = 5L,
            title = "Long Mock",
            dateKey = "2026-12-10",
            taskType = TaskType.STUDY,
            plannedStartMillis = 1000L,
            plannedEndMillis = 9000L,
            plannedDurationMinutes = 300
        )
        val summary = IntelligenceCoachEngine.evaluateTomorrowProtection(
            tomorrowDateKey = "2026-12-10",
            todaySessions = emptyList(),
            tomorrowSessions = listOf(heavyTomorrow),
            settings = UserSettingsEntity(dailyAvailableHours = 4) // 240 min capacity
        )
        assertFalse(summary.isTomorrowSafe)
        assertTrue(summary.recommendation.contains("Trim", ignoreCase = true))
    }

    @Test
    fun regretMinimization_selectsUrgentDeadlineTask() {
        val ranked = PriorityAndDependencyEngine.rankCandidates(
            listOf(
                PriorityInput(key = "a", title = "Urgent Polity Mock", examImportance = 90, deadlineDaysRemaining = 4, revisionUrgency = 80),
                PriorityInput(key = "b", title = "Casual Reading", examImportance = 30, deadlineDaysRemaining = 90)
            )
        )
        val pick = IntelligenceCoachEngine.pickRegretMinimizer(ranked)
        assertNotNull(pick)
        assertEquals("Urgent Polity Mock", pick!!.title)
    }

    @Test
    fun sessionAutopsyAndBackupHeaderValidation_behavePredictably() {
        val note = IntelligenceCoachEngine.buildAutopsyNote(
            factors = listOf(SessionAutopsyFactor.TOO_LONG, SessionAutopsyFactor.INTERRUPTED),
            customNote = "Phone calls came in"
        )
        assertTrue(note.contains("Task was too long"))
        assertTrue(note.contains("35–45m"))

        assertTrue(
            IntelligenceCoachEngine.isBackupHeaderPlausible(
                """{"app":"MYLIFE_AI","formatVersion":1,"subjects":[],"sessions":[]}"""
            )
        )
        assertFalse(IntelligenceCoachEngine.isBackupHeaderPlausible("""{"random":"data"}"""))
    }
}

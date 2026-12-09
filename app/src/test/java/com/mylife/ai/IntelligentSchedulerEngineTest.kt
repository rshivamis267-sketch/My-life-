package com.mylife.ai

import com.mylife.ai.data.database.entity.StudySessionEntity
import com.mylife.ai.data.database.entity.UserSettingsEntity
import com.mylife.ai.domain.model.ElasticityType
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.domain.model.TaskType
import com.mylife.ai.domain.scheduler.IntelligentSchedulerEngine
import com.mylife.ai.domain.scheduler.PriorityAndDependencyEngine
import com.mylife.ai.domain.scheduler.PriorityInput
import com.mylife.ai.domain.scheduler.RecoveryOptionType
import com.mylife.ai.utils.DateTimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IntelligentSchedulerEngineTest {

    @Test
    fun priorityFormula_calculatesExactWeightedScore() {
        // 80*0.25 + 60*0.20 + 100*0.20 + 85*0.15(5 days) + 100*0.10 + 50*0.10
        // = 20 + 12 + 20 + 12.75 + 10 + 5 = 79.75 -> 80
        val input = PriorityInput(
            key = "t1",
            title = "Fundamental Rights",
            examImportance = 80,
            personalWeakness = 60,
            revisionUrgency = 100,
            deadlineDaysRemaining = 5,
            dependencyReadiness = 100,
            forgettingRisk = 50
        )
        val breakdown = PriorityAndDependencyEngine.calculatePriorityScore(input)
        assertEquals(80, breakdown.totalScore)
    }

    @Test
    fun taskDependencies_excludeBlockedTopicsUnlessOverridden() {
        val prereq = PriorityInput(key = "p1", title = "Preamble", examImportance = 70)
        val blocked = PriorityInput(
            key = "p2",
            title = "Constitutional Remedies",
            examImportance = 95,
            isBlockedByPrerequisite = true,
            prerequisiteTitle = "Fundamental Rights"
        )

        val ranked = PriorityAndDependencyEngine.rankCandidates(listOf(prereq, blocked))
        assertEquals(1, ranked.size)
        assertEquals("Preamble", ranked.first().input.title)

        val overridden = PriorityAndDependencyEngine.rankCandidates(
            listOf(prereq, blocked),
            allowDependencyOverride = true
        )
        assertEquals(2, overridden.size)
    }

    @Test
    fun collisionResolver_selectsHighestPriorityWithExplanation() {
        val a = PriorityInput(key = "a", title = "Polity Revision", examImportance = 90, revisionUrgency = 90, deadlineDaysRemaining = 3)
        val b = PriorityInput(key = "b", title = "Optional Essay", examImportance = 40, revisionUrgency = 10, deadlineDaysRemaining = 40)

        val resolution = PriorityAndDependencyEngine.resolvePriorityCollision(listOf(a, b))
        assertNotNull(resolution)
        assertEquals("Polity Revision", resolution!!.winner.input.title)
        assertTrue(resolution.reason.contains("Polity Revision"))
    }

    @Test
    fun planDay_respectsFixedBlocksSleepAndHandlesFullDayEdgeCase() {
        val dateKey = "2026-12-20"
        val settings = UserSettingsEntity(
            dailyAvailableHours = 4,
            wakeUpTime = "08:00",
            sleepTime = "22:00"
        )
        val fixedBlock = StudySessionEntity(
            id = 1L,
            title = "College Class",
            dateKey = dateKey,
            taskType = TaskType.PERSONAL,
            elasticityType = ElasticityType.FIXED,
            plannedStartMillis = DateTimeUtils.timeMillisForDate(dateKey, 8, 0),
            plannedEndMillis = DateTimeUtils.timeMillisForDate(dateKey, 22, 0),
            plannedDurationMinutes = 840,
            status = SessionStatus.UPCOMING
        )
        val candidate = PriorityInput(key = "s1", title = "Polity", estimatedMinutes = 60, examImportance = 90)

        // Completely full day -> zero proposals safely
        val fullDayProposals = IntelligentSchedulerEngine.planDay(
            dateKey = dateKey,
            candidates = listOf(candidate),
            existingSessionsOnDay = listOf(fixedBlock),
            settings = settings,
            nowMillis = DateTimeUtils.timeMillisForDate(dateKey, 6, 0)
        )
        assertTrue(fullDayProposals.isEmpty())

        // Zero available hours edge case
        val zeroCapacityProposals = IntelligentSchedulerEngine.planDay(
            dateKey = dateKey,
            candidates = listOf(candidate),
            existingSessionsOnDay = emptyList(),
            settings = settings.copy(dailyAvailableHours = 0),
            nowMillis = DateTimeUtils.timeMillisForDate(dateKey, 6, 0)
        )
        assertTrue(zeroCapacityProposals.isEmpty())
    }

    @Test
    fun timeCollapseRecovery_producesThreeOptionsAndProtectsFixedSessions() {
        val dateKey = "2026-12-20"
        val now = DateTimeUtils.timeMillisForDate(dateKey, 14, 0)
        val settings = UserSettingsEntity(dailyAvailableHours = 6, wakeUpTime = "06:00", sleepTime = "23:00")

        val missedFlexible = StudySessionEntity(
            id = 10L,
            title = "Missed Polity",
            dateKey = dateKey,
            elasticityType = ElasticityType.FLEXIBLE,
            priorityScore = 85,
            plannedStartMillis = DateTimeUtils.timeMillisForDate(dateKey, 9, 0),
            plannedEndMillis = DateTimeUtils.timeMillisForDate(dateKey, 10, 0),
            plannedDurationMinutes = 60,
            status = SessionStatus.MISSED
        )
        val missedFixed = StudySessionEntity(
            id = 11L,
            title = "Fixed Lab",
            dateKey = dateKey,
            elasticityType = ElasticityType.FIXED,
            priorityScore = 90,
            plannedStartMillis = DateTimeUtils.timeMillisForDate(dateKey, 11, 0),
            plannedEndMillis = DateTimeUtils.timeMillisForDate(dateKey, 12, 0),
            plannedDurationMinutes = 60,
            status = SessionStatus.MISSED
        )

        val options = IntelligentSchedulerEngine.buildTimeCollapseRecoveryOptions(
            todayDateKey = dateKey,
            todaySessions = listOf(missedFlexible, missedFixed),
            upcomingWeekSessionsByDate = emptyMap(),
            settings = settings,
            nowMillis = now
        )

        assertEquals(3, options.size)
        assertEquals(RecoveryOptionType.SMART_RESCHEDULE, options[0].type)
        assertEquals(RecoveryOptionType.REDUCE_WORKLOAD, options[1].type)
        assertEquals(RecoveryOptionType.WEEKLY_RECOVERY, options[2].type)
        // Fixed session must NEVER be moved
        assertTrue(options.all { opt -> opt.proposals.none { it.existingSessionId == 11L } })
    }

    @Test
    fun minimumViableDay_respectsTwoHourCap() {
        val dateKey = "2026-12-20"
        val settings = UserSettingsEntity(dailyAvailableHours = 8, wakeUpTime = "06:00", sleepTime = "23:00")
        val candidates = listOf(
            PriorityInput(key = "r1", title = "Revise Polity", taskType = TaskType.REVISION, revisionUrgency = 95, estimatedMinutes = 60),
            PriorityInput(key = "s1", title = "Study Economy", taskType = TaskType.STUDY, examImportance = 90, estimatedMinutes = 90),
            PriorityInput(key = "s2", title = "Study History", taskType = TaskType.STUDY, examImportance = 80, estimatedMinutes = 90)
        )

        val mvd = IntelligentSchedulerEngine.buildMinimumViableDay(
            dateKey = dateKey,
            candidates = candidates,
            existingSessionsOnDay = emptyList(),
            settings = settings,
            nowMillis = DateTimeUtils.timeMillisForDate(dateKey, 7, 0),
            budgetMinutes = 120
        )

        assertTrue(mvd.isNotEmpty())
        assertTrue(mvd.sumOf { it.durationMinutes } <= 120)
    }

    @Test
    fun invisibleTimeBank_neverPutsLongTaskInSmallGap() {
        val dateKey = "2026-12-20"
        val settings = UserSettingsEntity(wakeUpTime = "08:00", sleepTime = "12:00")
        val block1 = StudySessionEntity(
            id = 1L,
            title = "Block 1",
            dateKey = dateKey,
            plannedStartMillis = DateTimeUtils.timeMillisForDate(dateKey, 8, 0),
            plannedEndMillis = DateTimeUtils.timeMillisForDate(dateKey, 9, 0),
            plannedDurationMinutes = 60
        )
        val block2 = StudySessionEntity(
            id = 2L,
            title = "Block 2",
            dateKey = dateKey,
            plannedStartMillis = DateTimeUtils.timeMillisForDate(dateKey, 9, 15),
            plannedEndMillis = DateTimeUtils.timeMillisForDate(dateKey, 12, 0),
            plannedDurationMinutes = 165
        )

        val microSlots = IntelligentSchedulerEngine.findInvisibleTimeBankSlots(
            dateKey = dateKey,
            existingSessionsOnDay = listOf(block1, block2),
            weakTopicTitle = "Article 14",
            unresolvedMistakesCount = 2,
            notesCount = 3,
            settings = settings,
            nowMillis = DateTimeUtils.timeMillisForDate(dateKey, 7, 0)
        )

        assertEquals(1, microSlots.size)
        assertEquals(15, microSlots.first().availableMinutes)
        assertTrue(microSlots.first().suggestedMinutes <= 15)
    }

    @Test
    fun antiOverplanning_flagsExcessiveHoursAndMissingBreaks() {
        val dateKey = "2026-12-20"
        val settings = UserSettingsEntity(dailyAvailableHours = 2, wakeUpTime = "06:00", sleepTime = "23:00")
        val s1 = StudySessionEntity(
            id = 1L,
            title = "Session 1",
            dateKey = dateKey,
            taskType = TaskType.STUDY,
            plannedStartMillis = DateTimeUtils.timeMillisForDate(dateKey, 8, 0),
            plannedEndMillis = DateTimeUtils.timeMillisForDate(dateKey, 10, 0),
            plannedDurationMinutes = 120
        )
        val s2 = StudySessionEntity(
            id = 2L,
            title = "Session 2",
            dateKey = dateKey,
            taskType = TaskType.STUDY,
            plannedStartMillis = DateTimeUtils.timeMillisForDate(dateKey, 10, 0),
            plannedEndMillis = DateTimeUtils.timeMillisForDate(dateKey, 11, 0),
            plannedDurationMinutes = 60
        )

        val audit = IntelligentSchedulerEngine.auditAntiOverplanning(listOf(s1, s2), settings)
        assertTrue(audit.isOverplanned)
        assertTrue(audit.warnings.size >= 2)
    }
}

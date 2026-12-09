package com.mylife.ai

import com.mylife.ai.domain.model.RecallRating
import com.mylife.ai.domain.revision.RevisionConfig
import com.mylife.ai.domain.revision.RevisionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RevisionEngineTest {

    @Test
    fun parseIntervalsCsv_validatesAndFallsBackSafely() {
        assertEquals(listOf(1, 3, 7, 14, 30), RevisionEngine.parseIntervalsCsv("30, 1, 7, 3, 14"))
        assertEquals(RevisionConfig.DEFAULT_INTERVALS_DAYS, RevisionEngine.parseIntervalsCsv("invalid"))
    }

    @Test
    fun adaptiveRevision_strongRecallExpandsIntervalGradually() {
        val now = 1_700_000_000_000L
        val decision = RevisionEngine.computeNextAdaptiveRevision(
            currentStep = 1,
            rating = RecallRating.GOOD_RECALL,
            currentFailedCount = 0,
            currentRecallScore = 60,
            currentRetentionScore = 50,
            nowMillis = now
        )
        assertEquals(2, decision.nextStep)
        assertEquals(7, decision.nextIntervalDays)
        assertFalse(decision.flaggedForConceptualRelearning)
        assertTrue(decision.updatedRetentionScore > 50)
    }

    @Test
    fun adaptiveRevision_repeatedFailureFlagsConceptualRelearningAndShortensInterval() {
        val now = 1_700_000_000_000L
        val decision = RevisionEngine.computeNextAdaptiveRevision(
            currentStep = 3,
            rating = RecallRating.FORGOT_COMPLETELY,
            currentFailedCount = 1,
            currentRecallScore = 55,
            currentRetentionScore = 50,
            nowMillis = now
        )
        assertEquals(1, decision.nextStep)
        assertEquals(1, decision.nextIntervalDays)
        assertEquals(2, decision.updatedFailedCount)
        assertTrue(decision.flaggedForConceptualRelearning)
    }

    @Test
    fun adaptiveRevision_balancesDailyLoadWhenTargetDayIsFull() {
        val now = 1_700_000_000_000L
        val day7Millis = now + 7L * 86_400_000L
        val day7Key = RevisionEngine.dateKeyFromMillis(day7Millis)

        val decision = RevisionEngine.computeNextAdaptiveRevision(
            currentStep = 1,
            rating = RecallRating.GOOD_RECALL,
            currentFailedCount = 0,
            currentRecallScore = 70,
            currentRetentionScore = 60,
            nowMillis = now,
            config = RevisionConfig(maxRevisionsPerDay = 5),
            scheduledCountByDateKey = mapOf(day7Key to 5)
        )

        // Day 7 is full (5/5), so balancer shifts to Day 8 cleanly
        assertEquals(8, decision.nextIntervalDays)
    }

    @Test
    fun urgencyScore_flagsOverdueAndRepeatedFailuresTransparently() {
        val now = 1_700_000_000_000L
        val threeDaysAgo = now - 3L * 86_400_000L
        val (score, reason) = RevisionEngine.computeUrgencyAndReason(
            dueAtMillis = threeDaysAgo,
            nowMillis = now,
            lastRecallRating = RecallRating.DIFFICULT,
            failedCount = 2,
            subjectImportance = 85,
            deadlineDaysRemaining = 10
        )
        assertTrue(score >= 75)
        assertTrue(reason.contains("overdue", ignoreCase = true))
        assertTrue(reason.contains("conceptual re-learning", ignoreCase = true))
    }
}

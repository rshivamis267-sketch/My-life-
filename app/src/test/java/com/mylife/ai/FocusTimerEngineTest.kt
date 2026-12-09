package com.mylife.ai

import com.mylife.ai.data.database.entity.FocusSessionEntity
import com.mylife.ai.domain.model.FocusState
import com.mylife.ai.focus.FocusTimerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusTimerEngineTest {

    @Test
    fun computeLiveMetrics_calculatesElapsedRemainingAndPercentFromTimestamps() {
        val start = 1_000_000L
        val session = FocusSessionEntity(
            id = 1L,
            title = "Polity: Fundamental Rights",
            objective = FocusTimerEngine.encodeSessionObjective("Finish Articles 14-18", 25, "Emergency Only", false),
            plannedDurationSeconds = 7200L, // 2 hours
            activeDurationSeconds = 0L,
            pausedDurationSeconds = 0L,
            startedAtMillis = start,
            status = FocusState.ACTIVE
        )

        // 32 minutes elapsed (1920 seconds)
        val now = start + (1920L * 1000L)
        val metrics = FocusTimerEngine.computeLiveMetrics(session, now)

        assertEquals(7200L, metrics.totalPlannedSeconds)
        assertEquals(1920L, metrics.elapsedActiveSeconds)
        assertEquals(5280L, metrics.remainingSeconds)
        assertEquals(26, metrics.completionPercent)
        assertEquals(18, metrics.nextBreakCountdownMinutes)
        assertFalse(metrics.isGoalReached)
    }

    @Test
    fun computeLiveMetrics_neverCountsPausedTimeAsActiveFocusTime() {
        val pauseStart = 5_000_000L
        val session = FocusSessionEntity(
            id = 2L,
            title = "Math Practice",
            plannedDurationSeconds = 3600L,
            activeDurationSeconds = 900L, // 15m active before pause
            pausedDurationSeconds = 120L,
            startedAtMillis = pauseStart,
            status = FocusState.PAUSED
        )

        // 10 minutes pass while paused (600s)
        val now = pauseStart + (600L * 1000L)
        val metrics = FocusTimerEngine.computeLiveMetrics(session, now)

        assertEquals(900L, metrics.elapsedActiveSeconds)
        assertEquals(2700L, metrics.remainingSeconds)
        assertEquals(720L, metrics.pausedSeconds)
        assertEquals(25, metrics.completionPercent)
    }

    @Test
    fun objectiveEncoding_preservesBreakIntervalAndLockScreenPrivacyFlag() {
        val encoded = FocusTimerEngine.encodeSessionObjective(
            userObjective = "Revise Constitution",
            breakIntervalMinutes = 50,
            interruptionPolicy = "None",
            hideDetailsOnLockScreen = true
        )

        assertEquals("Revise Constitution", FocusTimerEngine.cleanDisplayObjective(encoded))
        assertEquals(50, FocusTimerEngine.parseBreakIntervalMinutes(encoded))
        assertTrue(FocusTimerEngine.isLockScreenPrivacyEnabled(encoded))
    }
}

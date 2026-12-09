package com.mylife.ai

import com.mylife.ai.data.database.entity.StudySessionEntity
import com.mylife.ai.domain.model.ConflictSeverity
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.domain.model.TaskType
import com.mylife.ai.domain.usecase.TimetableConflictEngine
import com.mylife.ai.utils.DateTimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimetableConflictEngineTest {

    @Test
    fun detectConflicts_findsOverlapAndOffersFreeSlot() {
        val dateKey = "2026-12-09"
        val existingStart = DateTimeUtils.timeMillisForDate(dateKey, 9, 0)
        val existingEnd = DateTimeUtils.timeMillisForDate(dateKey, 10, 0)

        val existing = StudySessionEntity(
            id = 1L,
            title = "Polity",
            dateKey = dateKey,
            plannedStartMillis = existingStart,
            plannedEndMillis = existingEnd,
            plannedDurationMinutes = 60,
            status = SessionStatus.UPCOMING
        )

        val candidateStart = DateTimeUtils.timeMillisForDate(dateKey, 9, 30)
        val candidateEnd = DateTimeUtils.timeMillisForDate(dateKey, 10, 30)

        val conflicts = TimetableConflictEngine.detectConflicts(
            candidateStartMillis = candidateStart,
            candidateEndMillis = candidateEnd,
            taskType = TaskType.STUDY,
            existingSessionsOnDay = listOf(existing)
        )

        assertTrue(conflicts.any { it.severity == ConflictSeverity.BLOCKING && it.type == "Overlap" })

        val nextFree = TimetableConflictEngine.findNextFreeSlotMillis(
            desiredStartMillis = candidateStart,
            durationMinutes = 60,
            existingSessionsOnDay = listOf(existing),
            bufferMinutes = 5
        )
        assertEquals(existingEnd + 5 * 60_000L, nextFree)
    }

    @Test
    fun detectConflicts_flagsSleepWindowAndLongStudyBlock() {
        val dateKey = "2026-12-09"
        val lateStart = DateTimeUtils.timeMillisForDate(dateKey, 23, 15)
        val lateEnd = lateStart + 210 * 60_000L

        val conflicts = TimetableConflictEngine.detectConflicts(
            candidateStartMillis = lateStart,
            candidateEndMillis = lateEnd,
            taskType = TaskType.STUDY,
            existingSessionsOnDay = emptyList(),
            wakeUpTime = "06:00",
            sleepTime = "23:00"
        )

        assertTrue(conflicts.any { it.type == "Sleep Window" })
        assertTrue(conflicts.any { it.type == "Long Study Block" })
    }

    @Test
    fun computeStartDelayMinutes_measuresLateAndEarlyStarts() {
        val planned = 1_000_000L
        assertEquals(10, TimetableConflictEngine.computeStartDelayMinutes(planned, planned + 10 * 60_000L))
        assertEquals(-5, TimetableConflictEngine.computeStartDelayMinutes(planned, planned - 5 * 60_000L))
    }
}

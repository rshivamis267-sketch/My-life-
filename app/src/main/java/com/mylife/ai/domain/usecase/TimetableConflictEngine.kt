package com.mylife.ai.domain.usecase

import com.mylife.ai.data.database.entity.StudySessionEntity
import com.mylife.ai.domain.model.ConflictSeverity
import com.mylife.ai.domain.model.ScheduleConflict
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.domain.model.TaskType
import com.mylife.ai.utils.DateTimeUtils

object TimetableConflictEngine {

    fun detectConflicts(
        candidateStartMillis: Long,
        candidateEndMillis: Long,
        taskType: TaskType,
        existingSessionsOnDay: List<StudySessionEntity>,
        ignoreSessionId: Long? = null,
        wakeUpTime: String = "06:00",
        sleepTime: String = "23:00"
    ): List<ScheduleConflict> {
        val conflicts = mutableListOf<ScheduleConflict>()
        val durationMinutes = ((candidateEndMillis - candidateStartMillis) / 60_000L).toInt()

        val activePeers = existingSessionsOnDay.filter { peer ->
            peer.id != ignoreSessionId && peer.status != SessionStatus.SKIPPED
        }

        // 1. Overlapping sessions
        activePeers.forEach { peer ->
            val overlaps = candidateStartMillis < peer.plannedEndMillis &&
                candidateEndMillis > peer.plannedStartMillis
            if (overlaps) {
                conflicts.add(
                    ScheduleConflict(
                        type = "Overlap",
                        message = "Overlaps with \"${peer.title}\" (${DateTimeUtils.formatMillisAsTime(peer.plannedStartMillis)} - ${DateTimeUtils.formatMillisAsTime(peer.plannedEndMillis)}).",
                        severity = ConflictSeverity.BLOCKING
                    )
                )
            }
        }

        // 2. Sleep window protection
        if (taskType != TaskType.SLEEP && isInsideSleepWindow(candidateStartMillis, candidateEndMillis, wakeUpTime, sleepTime)) {
            conflicts.add(
                ScheduleConflict(
                    type = "Sleep Window",
                    message = "Scheduled during your protected sleep window ($sleepTime - $wakeUpTime).",
                    severity = ConflictSeverity.WARNING
                )
            )
        }

        // 3. Unrealistic unbroken study duration
        if ((taskType == TaskType.STUDY || taskType == TaskType.REVISION) && durationMinutes > 180) {
            conflicts.add(
                ScheduleConflict(
                    type = "Long Study Block",
                    message = "${DateTimeUtils.formatMinutes(durationMinutes)} unbroken study block is unrealistic. Consider splitting with a break.",
                    severity = ConflictSeverity.WARNING
                )
            )
        }

        // 4. Insufficient break between heavy study blocks
        if (taskType == TaskType.STUDY || taskType == TaskType.REVISION) {
            val fiveMinMillis = 5 * 60_000L
            val tightNeighbor = activePeers.firstOrNull { peer ->
                val isStudyPeer = peer.taskType == TaskType.STUDY || peer.taskType == TaskType.REVISION
                if (!isStudyPeer) return@firstOrNull false
                val gapBefore = candidateStartMillis - peer.plannedEndMillis
                val gapAfter = peer.plannedStartMillis - candidateEndMillis
                val tightGap = (gapBefore in 0L until fiveMinMillis) || (gapAfter in 0L until fiveMinMillis)
                tightGap && (durationMinutes + peer.plannedDurationMinutes >= 90)
            }
            if (tightNeighbor != null) {
                conflicts.add(
                    ScheduleConflict(
                        type = "Insufficient Break",
                        message = "Less than 5 min break next to \"${tightNeighbor.title}\". Add a short rest gap to prevent burnout.",
                        severity = ConflictSeverity.WARNING
                    )
                )
            }
        }

        return conflicts
    }

    fun findNextFreeSlotMillis(
        desiredStartMillis: Long,
        durationMinutes: Int,
        existingSessionsOnDay: List<StudySessionEntity>,
        ignoreSessionId: Long? = null,
        bufferMinutes: Int = 5
    ): Long {
        val durationMillis = durationMinutes.coerceAtLeast(5) * 60_000L
        val bufferMillis = bufferMinutes.coerceAtLeast(0) * 60_000L
        val sortedPeers = existingSessionsOnDay
            .filter { it.id != ignoreSessionId && it.status != SessionStatus.SKIPPED }
            .sortedBy { it.plannedStartMillis }

        var candidateStart = desiredStartMillis
        for (peer in sortedPeers) {
            val candidateEnd = candidateStart + durationMillis
            if (candidateStart < peer.plannedEndMillis && candidateEnd > peer.plannedStartMillis) {
                candidateStart = peer.plannedEndMillis + bufferMillis
            }
        }
        return candidateStart
    }

    fun computeStartDelayMinutes(plannedStartMillis: Long, actualStartMillis: Long?): Int? {
        if (actualStartMillis == null) return null
        return ((actualStartMillis - plannedStartMillis) / 60_000L).toInt()
    }

    fun computeFinishVarianceMinutes(plannedEndMillis: Long, actualEndMillis: Long?): Int? {
        if (actualEndMillis == null) return null
        return ((actualEndMillis - plannedEndMillis) / 60_000L).toInt()
    }

    private fun isInsideSleepWindow(
        startMillis: Long,
        endMillis: Long,
        wakeUpTime: String,
        sleepTime: String
    ): Boolean {
        val (wakeH, wakeM) = DateTimeUtils.parseHourMinute(wakeUpTime, 6, 0)
        val (sleepH, sleepM) = DateTimeUtils.parseHourMinute(sleepTime, 23, 0)
        val wakeTotal = wakeH * 60 + wakeM
        val sleepTotal = sleepH * 60 + sleepM

        val startMin = DateTimeUtils.minutesOfDayFromMillis(startMillis)
        val endMin = DateTimeUtils.minutesOfDayFromMillis((endMillis - 60_000L).coerceAtLeast(startMillis))

        fun minuteInSleep(m: Int): Boolean {
            return if (sleepTotal > wakeTotal) {
                m >= sleepTotal || m < wakeTotal
            } else {
                m in sleepTotal until wakeTotal
            }
        }

        return minuteInSleep(startMin) || minuteInSleep(endMin)
    }
}

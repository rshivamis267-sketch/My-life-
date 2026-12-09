package com.mylife.ai.domain.scheduler

import com.mylife.ai.data.database.entity.StudySessionEntity
import com.mylife.ai.data.database.entity.UserSettingsEntity
import com.mylife.ai.domain.model.ElasticityType
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.domain.model.TaskType
import com.mylife.ai.utils.DateTimeUtils

object IntelligentSchedulerEngine {

    private const val BREAK_BETWEEN_BLOCKS_MIN = 10

    /**
     * Computes conflict-free waking time windows on [dateKey], strictly protecting
     * sleep hours and all existing non-skipped commitments.
     */
    fun computeFreeWindowsForDay(
        dateKey: String,
        existingSessionsOnDay: List<StudySessionEntity>,
        wakeUpTime: String,
        sleepTime: String,
        earliestAllowedMillis: Long? = null
    ): List<TimeWindow> {
        val (wakeH, wakeM) = DateTimeUtils.parseHourMinute(wakeUpTime, 6, 0)
        val (sleepH, sleepM) = DateTimeUtils.parseHourMinute(sleepTime, 23, 0)

        val wakeMillis = DateTimeUtils.timeMillisForDate(dateKey, wakeH, wakeM)
        val rawSleepMillis = DateTimeUtils.timeMillisForDate(dateKey, sleepH, sleepM)
        val sleepMillis = if (rawSleepMillis > wakeMillis) {
            rawSleepMillis
        } else {
            DateTimeUtils.timeMillisForDate(dateKey, 23, 59)
        }

        val dayStart = maxOf(wakeMillis, earliestAllowedMillis ?: wakeMillis)
        if (dayStart >= sleepMillis) return emptyList()

        val busy = existingSessionsOnDay
            .filter { it.status != SessionStatus.SKIPPED }
            .map {
                TimeWindow(
                    startMillis = it.plannedStartMillis.coerceAtLeast(dayStart),
                    endMillis = it.plannedEndMillis.coerceAtMost(sleepMillis)
                )
            }
            .filter { it.endMillis > it.startMillis }
            .sortedBy { it.startMillis }

        val mergedBusy = mutableListOf<TimeWindow>()
        for (block in busy) {
            val last = mergedBusy.lastOrNull()
            if (last == null || block.startMillis > last.endMillis) {
                mergedBusy.add(block)
            } else {
                mergedBusy[mergedBusy.lastIndex] = TimeWindow(
                    startMillis = last.startMillis,
                    endMillis = maxOf(last.endMillis, block.endMillis)
                )
            }
        }

        val freeWindows = mutableListOf<TimeWindow>()
        var cursor = dayStart
        for (block in mergedBusy) {
            if (block.startMillis > cursor) {
                freeWindows.add(TimeWindow(cursor, block.startMillis))
            }
            cursor = maxOf(cursor, block.endMillis)
        }
        if (cursor < sleepMillis) {
            freeWindows.add(TimeWindow(cursor, sleepMillis))
        }

        return freeWindows.filter { it.durationMinutes > 0 }
    }

    /**
     * Generates a realistic, conflict-free daily study plan using Priority Intelligence,
     * Time Elasticity, and Protected Sleep / Fixed Commitment rules.
     */
    fun planDay(
        dateKey: String,
        candidates: List<PriorityInput>,
        existingSessionsOnDay: List<StudySessionEntity>,
        settings: UserSettingsEntity,
        nowMillis: Long,
        weights: PriorityWeights = PriorityWeights(),
        maxStudyMinutesOverride: Int? = null
    ): List<PlannedSlotProposal> {
        val earliest = if (dateKey == DateTimeUtils.todayDateKey()) {
            nowMillis + 5 * 60_000L
        } else {
            null
        }

        val freeWindows = computeFreeWindowsForDay(
            dateKey = dateKey,
            existingSessionsOnDay = existingSessionsOnDay,
            wakeUpTime = settings.wakeUpTime,
            sleepTime = settings.sleepTime,
            earliestAllowedMillis = earliest
        )
        if (freeWindows.isEmpty()) return emptyList()

        val alreadyPlannedStudyMins = existingSessionsOnDay
            .filter {
                it.status != SessionStatus.SKIPPED &&
                    (it.taskType == TaskType.STUDY || it.taskType == TaskType.REVISION)
            }
            .sumOf { it.plannedDurationMinutes }

        val capacityBudget = maxStudyMinutesOverride
            ?: (settings.dailyAvailableHours * 60 - alreadyPlannedStudyMins).coerceAtLeast(0)

        if (capacityBudget < 15) return emptyList()

        // Time Elasticity order: urgent revisions & high-priority flexible tasks first, OPTIONAL last
        val ranked = PriorityAndDependencyEngine.rankCandidates(candidates, weights)
            .sortedWith(
                compareBy<ScoredCandidate> {
                    when (it.input.elasticityType) {
                        ElasticityType.FIXED -> 0
                        ElasticityType.FLEXIBLE -> 1
                        ElasticityType.DEFERRABLE -> 2
                        ElasticityType.OPTIONAL -> 3
                    }
                }.thenByDescending { it.breakdown.totalScore }
            )

        val proposals = mutableListOf<PlannedSlotProposal>()
        var remainingBudget = capacityBudget
        val mutableWindows = freeWindows.toMutableList()

        for (scored in ranked) {
            if (remainingBudget < 15) break
            val desired = scored.input.estimatedMinutes.coerceIn(15, 90)
            val allocatedDuration = minOf(desired, remainingBudget)

            val windowIdx = mutableWindows.indexOfFirst { it.durationMinutes >= allocatedDuration }
            if (windowIdx == -1) continue

            val window = mutableWindows[windowIdx]
            val start = window.startMillis
            val end = start + allocatedDuration * 60_000L

            proposals.add(
                PlannedSlotProposal(
                    title = scored.input.title,
                    subjectId = scored.input.subjectId,
                    subjectName = scored.input.subjectName,
                    topicId = scored.input.topicId,
                    taskType = scored.input.taskType,
                    elasticityType = scored.input.elasticityType,
                    priorityScore = scored.breakdown.totalScore,
                    dateKey = dateKey,
                    startMillis = start,
                    endMillis = end,
                    durationMinutes = allocatedDuration,
                    reason = scored.breakdown.explanation
                )
            )

            remainingBudget -= allocatedDuration
            val nextCursor = end + BREAK_BETWEEN_BLOCKS_MIN * 60_000L
            if (nextCursor < window.endMillis) {
                mutableWindows[windowIdx] = TimeWindow(nextCursor, window.endMillis)
            } else {
                mutableWindows.removeAt(windowIdx)
            }
        }

        return proposals
    }

    /**
     * Minimum Viable Day Mode: selects only essential consistency anchors
     * (1 urgent revision + 1 high-priority study block + 1 short practice/review)
     * strictly within [budgetMinutes].
     */
    fun buildMinimumViableDay(
        dateKey: String,
        candidates: List<PriorityInput>,
        existingSessionsOnDay: List<StudySessionEntity>,
        settings: UserSettingsEntity,
        nowMillis: Long,
        budgetMinutes: Int = 120
    ): List<PlannedSlotProposal> {
        val safeBudget = budgetMinutes.coerceIn(30, 180)
        val ranked = PriorityAndDependencyEngine.rankCandidates(candidates)
        if (ranked.isEmpty()) return emptyList()

        val selected = mutableListOf<PriorityInput>()
        val urgentRev = ranked.firstOrNull { it.input.taskType == TaskType.REVISION }
        if (urgentRev != null) {
            selected.add(urgentRev.input.copy(estimatedMinutes = minOf(30, safeBudget / 3).coerceAtLeast(15)))
        }

        val coreStudy = ranked.firstOrNull { it.input.taskType == TaskType.STUDY }
        if (coreStudy != null) {
            val studyLen = if (safeBudget >= 90) 50 else minOf(40, safeBudget - selected.sumOf { it.estimatedMinutes })
            if (studyLen >= 15) {
                selected.add(coreStudy.input.copy(estimatedMinutes = studyLen))
            }
        }

        val remaining = safeBudget - selected.sumOf { it.estimatedMinutes }
        val secondAnchor = ranked.firstOrNull { cand ->
            selected.none { it.key == cand.input.key }
        }
        if (secondAnchor != null && remaining >= 20) {
            selected.add(secondAnchor.input.copy(estimatedMinutes = minOf(30, remaining)))
        }

        return planDay(
            dateKey = dateKey,
            candidates = selected,
            existingSessionsOnDay = existingSessionsOnDay,
            settings = settings,
            nowMillis = nowMillis,
            maxStudyMinutesOverride = safeBudget
        )
    }

    /**
     * Time Collapse Recovery: produces 3 transparent recovery options (A, B, C)
     * whenever sessions are missed/overdue, never touching FIXED or COMPLETED blocks.
     */
    fun buildTimeCollapseRecoveryOptions(
        todayDateKey: String,
        todaySessions: List<StudySessionEntity>,
        upcomingWeekSessionsByDate: Map<String, List<StudySessionEntity>>,
        settings: UserSettingsEntity,
        nowMillis: Long
    ): List<RecoveryOptionPlan> {
        val missedFlexible = todaySessions
            .filter { session ->
                val isMissedOrOverdue = session.status == SessionStatus.MISSED ||
                    ((session.status == SessionStatus.UPCOMING || session.status == SessionStatus.READY) &&
                        session.plannedEndMillis < nowMillis)
                isMissedOrOverdue &&
                    session.elasticityType != ElasticityType.FIXED &&
                    session.status != SessionStatus.COMPLETED
            }
            .sortedByDescending { it.priorityScore }

        if (missedFlexible.isEmpty()) return emptyList()

        // Remaining active non-missed sessions stay protected on today's calendar
        val missedIds = missedFlexible.map { it.id }.toSet()
        val protectedToday = todaySessions.filter { it.id !in missedIds }

        val freeToday = computeFreeWindowsForDay(
            dateKey = todayDateKey,
            existingSessionsOnDay = protectedToday,
            wakeUpTime = settings.wakeUpTime,
            sleepTime = settings.sleepTime,
            earliestAllowedMillis = nowMillis + 10 * 60_000L
        )

        // OPTION A: Smart Reschedule into remaining open slots today
        val optionAProposals = mutableListOf<PlannedSlotProposal>()
        val optionADeferred = mutableListOf<Long>()
        val windowsA = freeToday.toMutableList()
        for (missed in missedFlexible) {
            val dur = missed.plannedDurationMinutes.coerceIn(15, 120)
            val idx = windowsA.indexOfFirst { it.durationMinutes >= dur }
            if (idx != -1) {
                val win = windowsA[idx]
                val start = win.startMillis
                val end = start + dur * 60_000L
                optionAProposals.add(
                    PlannedSlotProposal(
                        title = missed.title,
                        subjectId = missed.subjectId,
                        topicId = missed.topicId,
                        taskType = missed.taskType,
                        elasticityType = missed.elasticityType,
                        priorityScore = missed.priorityScore,
                        dateKey = todayDateKey,
                        startMillis = start,
                        endMillis = end,
                        durationMinutes = dur,
                        reason = "Rescheduled into next conflict-free slot today.",
                        existingSessionId = missed.id
                    )
                )
                val nextCursor = end + BREAK_BETWEEN_BLOCKS_MIN * 60_000L
                if (nextCursor < win.endMillis) {
                    windowsA[idx] = TimeWindow(nextCursor, win.endMillis)
                } else {
                    windowsA.removeAt(idx)
                }
            } else {
                optionADeferred.add(missed.id)
            }
        }

        val optionA = RecoveryOptionPlan(
            type = RecoveryOptionType.SMART_RESCHEDULE,
            title = "Smart Reschedule Today",
            summary = "Fits ${optionAProposals.size} of ${missedFlexible.size} missed flexible session(s) into open slots before sleep.",
            consequence = if (optionADeferred.isEmpty()) {
                "All missed flexible tasks fit today while protecting sleep and fixed blocks."
            } else {
                "${optionADeferred.size} lower-priority task(s) cannot fit today and will be skipped/deferred."
            },
            proposals = optionAProposals,
            deferredSessionIds = optionADeferred
        )

        // OPTION B: Reduce Today's Workload (keep only top 1–2 essential tasks, compress to <= 45m)
        val essentialMissed = missedFlexible.take(if (missedFlexible.size == 1) 1 else 2)
        val droppedB = missedFlexible.drop(essentialMissed.size).map { it.id }.toMutableList()
        val optionBProposals = mutableListOf<PlannedSlotProposal>()
        val windowsB = freeToday.toMutableList()
        for (missed in essentialMissed) {
            val compactDur = minOf(missed.plannedDurationMinutes, 45).coerceAtLeast(20)
            val idx = windowsB.indexOfFirst { it.durationMinutes >= compactDur }
            if (idx != -1) {
                val win = windowsB[idx]
                val start = win.startMillis
                val end = start + compactDur * 60_000L
                optionBProposals.add(
                    PlannedSlotProposal(
                        title = missed.title,
                        subjectId = missed.subjectId,
                        topicId = missed.topicId,
                        taskType = missed.taskType,
                        elasticityType = missed.elasticityType,
                        priorityScore = missed.priorityScore,
                        dateKey = todayDateKey,
                        startMillis = start,
                        endMillis = end,
                        durationMinutes = compactDur,
                        reason = "Trimmed to compact ${compactDur}m core block to prevent burnout.",
                        existingSessionId = missed.id
                    )
                )
                val nextCursor = end + BREAK_BETWEEN_BLOCKS_MIN * 60_000L
                if (nextCursor < win.endMillis) {
                    windowsB[idx] = TimeWindow(nextCursor, win.endMillis)
                } else {
                    windowsB.removeAt(idx)
                }
            } else {
                droppedB.add(missed.id)
            }
        }

        val optionB = RecoveryOptionPlan(
            type = RecoveryOptionType.REDUCE_WORKLOAD,
            title = "Reduce Today's Workload",
            summary = "Keeps ${optionBProposals.size} compact high-priority block(s) and trims ${droppedB.size} low-priority task(s).",
            consequence = "Protects energy and consistency today without overpacking your remaining evening.",
            proposals = optionBProposals,
            deferredSessionIds = droppedB
        )

        // OPTION C: Move to Weekly Recovery (spread across next 1..5 days without overloading any day)
        val baseDate = DateTimeUtils.parseDateKey(todayDateKey)
        val optionCProposals = mutableListOf<PlannedSlotProposal>()
        val optionCDeferred = mutableListOf<Long>()
        val dayOffsetMap = (1L..5L).associateWith { offset ->
            val key = DateTimeUtils.dateKeyFor(baseDate.plusDays(offset))
            upcomingWeekSessionsByDate[key].orEmpty().toMutableList()
        }

        for (missed in missedFlexible) {
            val dur = missed.plannedDurationMinutes.coerceIn(15, 120)
            var placed = false
            for (offset in 1L..5L) {
                val targetDateKey = DateTimeUtils.dateKeyFor(baseDate.plusDays(offset))
                val existingOnDay = dayOffsetMap[offset].orEmpty()
                val dayLoadMins = existingOnDay.sumOf { it.plannedDurationMinutes }
                if (dayLoadMins + dur > settings.dailyAvailableHours * 60) continue

                val freeOnDay = computeFreeWindowsForDay(
                    dateKey = targetDateKey,
                    existingSessionsOnDay = existingOnDay,
                    wakeUpTime = settings.wakeUpTime,
                    sleepTime = settings.sleepTime
                )
                val win = freeOnDay.firstOrNull { it.durationMinutes >= dur } ?: continue
                val start = win.startMillis
                val end = start + dur * 60_000L

                optionCProposals.add(
                    PlannedSlotProposal(
                        title = missed.title,
                        subjectId = missed.subjectId,
                        topicId = missed.topicId,
                        taskType = missed.taskType,
                        elasticityType = missed.elasticityType,
                        priorityScore = missed.priorityScore,
                        dateKey = targetDateKey,
                        startMillis = start,
                        endMillis = end,
                        durationMinutes = dur,
                        reason = "Moved to $targetDateKey to avoid overloading today.",
                        existingSessionId = missed.id
                    )
                )
                dayOffsetMap[offset]?.add(
                    missed.copy(
                        dateKey = targetDateKey,
                        plannedStartMillis = start,
                        plannedEndMillis = end,
                        plannedDurationMinutes = dur
                    )
                )
                placed = true
                break
            }
            if (!placed) optionCDeferred.add(missed.id)
        }

        val optionC = RecoveryOptionPlan(
            type = RecoveryOptionType.WEEKLY_RECOVERY,
            title = "Move to Weekly Recovery",
            summary = "Distributes ${optionCProposals.size} missed session(s) across open slots over the next 5 days.",
            consequence = "Clears today's backlog cleanly while preventing overload on upcoming days.",
            proposals = optionCProposals,
            deferredSessionIds = optionCDeferred
        )

        return listOf(optionA, optionB, optionC)
    }

    /**
     * Invisible Time Bank: detects small unused 10–25 minute gaps and matches ONLY
     * microtasks that genuinely fit inside the gap (never a 60m task in a 10m slot).
     */
    fun findInvisibleTimeBankSlots(
        dateKey: String,
        existingSessionsOnDay: List<StudySessionEntity>,
        weakTopicTitle: String?,
        unresolvedMistakesCount: Int,
        notesCount: Int,
        settings: UserSettingsEntity,
        nowMillis: Long
    ): List<MicroTaskSuggestion> {
        val earliest = if (dateKey == DateTimeUtils.todayDateKey()) nowMillis else null
        val freeWindows = computeFreeWindowsForDay(
            dateKey = dateKey,
            existingSessionsOnDay = existingSessionsOnDay,
            wakeUpTime = settings.wakeUpTime,
            sleepTime = settings.sleepTime,
            earliestAllowedMillis = earliest
        )

        return freeWindows
            .filter { it.durationMinutes in 10..25 }
            .map { gap ->
                val mins = gap.durationMinutes
                val (title, category, reason) = when {
                    unresolvedMistakesCount > 0 && mins >= 12 -> Triple(
                        "Review Unresolved Weakness Log ($unresolvedMistakesCount open)",
                        "Mistake Review",
                        "Fits cleanly into your ${mins}m gap without starting a heavy chapter."
                    )
                    weakTopicTitle != null && mins >= 15 -> Triple(
                        "Quick Active Recall: $weakTopicTitle",
                        "Quick Revision",
                        "Uses ${mins}m gap to strengthen recall on your weakest topic."
                    )
                    notesCount > 0 -> Triple(
                        "Formula & Important Facts Flash Review",
                        "Formula Recall",
                        "High-yield ${mins}m micro-review of your saved notes."
                    )
                    else -> Triple(
                        "10-Min Rapid Recall & Flashcards",
                        "Micro-Revision",
                        "Turns an unused ${mins}m pocket into active retention."
                    )
                }
                val suggestedMins = minOf(mins, 20)
                MicroTaskSuggestion(
                    dateKey = dateKey,
                    startMillis = gap.startMillis,
                    endMillis = gap.startMillis + suggestedMins * 60_000L,
                    availableMinutes = mins,
                    suggestedMinutes = suggestedMins,
                    title = title,
                    category = category,
                    reason = reason
                )
            }
    }

    /**
     * Anti-Overplanning Engine: checks total study hours, breaks, sleep duration, and task switching.
     */
    fun auditAntiOverplanning(
        daySessions: List<StudySessionEntity>,
        settings: UserSettingsEntity
    ): OverplanningAudit {
        val active = daySessions
            .filter { it.status != SessionStatus.SKIPPED }
            .sortedBy { it.plannedStartMillis }

        val studyBlocks = active.filter { it.taskType == TaskType.STUDY || it.taskType == TaskType.REVISION }
        val totalStudyMinutes = studyBlocks.sumOf { it.plannedDurationMinutes }
        val capacityMinutes = (settings.dailyAvailableHours * 60).coerceAtLeast(60)
        val warnings = mutableListOf<String>()

        if (totalStudyMinutes > capacityMinutes) {
            warnings.add(
                "Planned study (${DateTimeUtils.formatMinutes(totalStudyMinutes)}) exceeds your daily available capacity (${DateTimeUtils.formatMinutes(capacityMinutes)})."
            )
        }

        if (studyBlocks.size > 6) {
            warnings.add(
                "${studyBlocks.size} separate study blocks scheduled — high task-switching can drain focus."
            )
        }

        val (wakeH, wakeM) = DateTimeUtils.parseHourMinute(settings.wakeUpTime, 6, 0)
        val (sleepH, sleepM) = DateTimeUtils.parseHourMinute(settings.sleepTime, 23, 0)
        val wakeTotal = wakeH * 60 + wakeM
        val sleepTotal = sleepH * 60 + sleepM
        val sleepDurationMins = if (sleepTotal > wakeTotal) {
            (24 * 60 - sleepTotal) + wakeTotal
        } else {
            wakeTotal - sleepTotal
        }
        if (sleepDurationMins < 360) {
            warnings.add("Configured sleep duration is below 6 hours (${DateTimeUtils.formatMinutes(sleepDurationMins)}). Protect recovery time.")
        }

        var missingBreakCount = 0
        for (i in 0 until studyBlocks.lastIndex) {
            val current = studyBlocks[i]
            val next = studyBlocks[i + 1]
            val gapMin = ((next.plannedStartMillis - current.plannedEndMillis) / 60_000L).toInt()
            if (gapMin < 5 && current.plannedDurationMinutes + next.plannedDurationMinutes >= 90) {
                missingBreakCount++
            }
        }
        if (missingBreakCount > 0) {
            warnings.add("$missingBreakCount back-to-back study transition(s) have less than 5 min break.")
        }

        return OverplanningAudit(
            isOverplanned = warnings.isNotEmpty(),
            plannedStudyMinutes = totalStudyMinutes,
            dailyCapacityMinutes = capacityMinutes,
            warnings = warnings
        )
    }
}

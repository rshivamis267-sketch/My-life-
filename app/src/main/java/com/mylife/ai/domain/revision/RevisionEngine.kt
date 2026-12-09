package com.mylife.ai.domain.revision

import com.mylife.ai.domain.model.RecallRating
import com.mylife.ai.utils.DateTimeUtils
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

object RevisionEngine {

    private const val DAY_MILLIS = 86_400_000L

    fun parseIntervalsCsv(csv: String): List<Int> {
        val parsed = csv.split(",", " ", ";")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..365 }
            .distinct()
            .sorted()
        return if (parsed.size >= 2) parsed else RevisionConfig.DEFAULT_INTERVALS_DAYS
    }

    fun formatIntervalsCsv(intervals: List<Int>): String = intervals.joinToString(", ")

    /**
     * Transparent revision urgency score (0–100) + human-readable explanation.
     * Explicitly a practical planning indicator, not a medical memory measurement.
     */
    fun computeUrgencyAndReason(
        dueAtMillis: Long,
        nowMillis: Long,
        lastRecallRating: RecallRating?,
        failedCount: Int,
        subjectImportance: Int,
        deadlineDaysRemaining: Int?
    ): Pair<Int, String> {
        val overdueDays = ((nowMillis - dueAtMillis).coerceAtLeast(0L) / DAY_MILLIS).toInt()
        val timeComponent = when {
            overdueDays >= 7 -> 100
            overdueDays >= 3 -> 90
            overdueDays >= 1 -> 80
            dueAtMillis <= nowMillis + DAY_MILLIS -> 65
            else -> 30
        }

        val recallComponent = when (lastRecallRating) {
            RecallRating.FORGOT_COMPLETELY -> 100
            RecallRating.DIFFICULT -> 85
            RecallRating.PARTIAL_RECALL -> 65
            RecallRating.GOOD_RECALL -> 35
            RecallRating.PERFECT_RECALL -> 15
            null -> 55
        }

        val failureComponent = (failedCount * 35).coerceIn(0, 100)
        val importanceComponent = subjectImportance.coerceIn(0, 100)
        val deadlineComponent = when {
            deadlineDaysRemaining == null -> 30
            deadlineDaysRemaining <= 7 -> 95
            deadlineDaysRemaining <= 21 -> 75
            deadlineDaysRemaining <= 45 -> 50
            else -> 25
        }

        val score = (
            timeComponent * 0.30 +
                recallComponent * 0.25 +
                failureComponent * 0.15 +
                importanceComponent * 0.15 +
                deadlineComponent * 0.15
            ).roundToInt().coerceIn(0, 100)

        val reasons = buildList {
            if (overdueDays > 0) add("overdue by ${overdueDays}d")
            else if (dueAtMillis <= nowMillis + DAY_MILLIS) add("scheduled for today")
            if (failedCount >= 2) add("repeatedly forgotten (${failedCount}x) — conceptual re-learning advised")
            else if (failedCount == 1) add("1 prior failed recall")
            if (lastRecallRating == RecallRating.FORGOT_COMPLETELY || lastRecallRating == RecallRating.DIFFICULT) {
                add("weak previous recall")
            }
            if (subjectImportance >= 75) add("high exam importance ($subjectImportance%)")
            if (deadlineDaysRemaining != null && deadlineDaysRemaining in 0..14) {
                add("exam target in ${deadlineDaysRemaining}d")
            }
        }

        val reasonText = if (reasons.isEmpty()) {
            "Routine spaced review to keep retention steady."
        } else {
            "Due because: ${reasons.joinToString(", ")}."
        }

        return score to reasonText
    }

    /**
     * Adapts next revision interval based on recall quality, prior failure history,
     * user-configured default intervals, and daily revision load balancing.
     */
    fun computeNextAdaptiveRevision(
        currentStep: Int,
        rating: RecallRating,
        currentFailedCount: Int,
        currentRecallScore: Int,
        currentRetentionScore: Int,
        nowMillis: Long,
        config: RevisionConfig = RevisionConfig(),
        scheduledCountByDateKey: Map<String, Int> = emptyMap()
    ): AdaptiveRevisionDecision {
        val intervals = config.intervalsDays.ifEmpty { RevisionConfig.DEFAULT_INTERVALS_DAYS }
        val safeStep = currentStep.coerceAtLeast(1)

        val isFailure = rating == RecallRating.FORGOT_COMPLETELY || rating == RecallRating.DIFFICULT
        val newFailedCount = if (isFailure) currentFailedCount + 1 else currentFailedCount
        val flaggedForRelearning = newFailedCount >= 2 && isFailure

        val (nextStep, rawDays) = when (rating) {
            RecallRating.FORGOT_COMPLETELY -> {
                1 to 1
            }
            RecallRating.DIFFICULT -> {
                val step = (safeStep - 1).coerceAtLeast(1)
                val days = if (flaggedForRelearning) 1 else minOf(3, intervals.first() + 1)
                step to days
            }
            RecallRating.PARTIAL_RECALL -> {
                val baseIdx = (safeStep - 1).coerceIn(0, intervals.lastIndex)
                val half = (intervals[baseIdx] / 2).coerceAtLeast(2)
                safeStep to half
            }
            RecallRating.GOOD_RECALL -> {
                val targetStep = (safeStep + 1).coerceAtMost(intervals.size)
                val interval = intervals[(targetStep - 1).coerceIn(0, intervals.lastIndex)]
                targetStep to interval
            }
            RecallRating.PERFECT_RECALL -> {
                val targetStep = (safeStep + 1).coerceAtMost(intervals.size)
                val base = intervals[(targetStep - 1).coerceIn(0, intervals.lastIndex)]
                val boosted = (base * 1.2).roundToInt().coerceIn(base, 120)
                targetStep to boosted
            }
        }

        val updatedRecall = when (rating) {
            RecallRating.FORGOT_COMPLETELY -> (currentRecallScore - 25).coerceIn(10, 100)
            RecallRating.DIFFICULT -> (currentRecallScore - 10).coerceIn(20, 100)
            RecallRating.PARTIAL_RECALL -> maxOf(currentRecallScore, 55).coerceIn(0, 100)
            RecallRating.GOOD_RECALL -> (maxOf(currentRecallScore, 65) + 12).coerceIn(0, 100)
            RecallRating.PERFECT_RECALL -> (maxOf(currentRecallScore, 75) + 18).coerceIn(0, 100)
        }

        val updatedRetention = when (rating) {
            RecallRating.FORGOT_COMPLETELY -> (currentRetentionScore - 20).coerceIn(10, 100)
            RecallRating.DIFFICULT -> (currentRetentionScore - 8).coerceIn(20, 100)
            RecallRating.PARTIAL_RECALL -> (currentRetentionScore + 4).coerceIn(30, 100)
            RecallRating.GOOD_RECALL -> (currentRetentionScore + 12).coerceIn(45, 100)
            RecallRating.PERFECT_RECALL -> (currentRetentionScore + 18).coerceIn(60, 100)
        }

        // Balance daily load so one day is not overloaded with revisions
        var balancedDays = rawDays
        var candidateMillis = nowMillis + (balancedDays * DAY_MILLIS)
        if (rawDays >= 3 && config.maxRevisionsPerDay > 0) {
            for (shift in 0..5) {
                val testMillis = nowMillis + ((rawDays + shift) * DAY_MILLIS)
                val dateKey = dateKeyFromMillis(testMillis)
                val load = scheduledCountByDateKey[dateKey] ?: 0
                if (load < config.maxRevisionsPerDay) {
                    balancedDays = rawDays + shift
                    candidateMillis = testMillis
                    break
                }
            }
        }

        val explanation = when {
            flaggedForRelearning ->
                "Repeatedly forgotten (${newFailedCount}x). Flagged as Weak Topic — review core concepts again in ${balancedDays}d instead of expanding the interval."
            isFailure ->
                "Recall was weak. Next revision pulled closer (${balancedDays}d) to reinforce memory."
            rating == RecallRating.PARTIAL_RECALL ->
                "Partial recall recorded. Holding steady with a ${balancedDays}d follow-up review."
            else ->
                "Strong recall! Interval expanded smoothly to ${balancedDays}d (Step #$nextStep)."
        }

        return AdaptiveRevisionDecision(
            nextStep = nextStep,
            nextIntervalDays = balancedDays,
            nextDueAtMillis = candidateMillis,
            updatedRecallScore = updatedRecall,
            updatedRetentionScore = updatedRetention,
            updatedFailedCount = newFailedCount,
            flaggedForConceptualRelearning = flaggedForRelearning,
            explanation = explanation
        )
    }

    fun dateKeyFromMillis(epochMillis: Long): String {
        val localDate = Instant.ofEpochMilli(epochMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        return DateTimeUtils.dateKeyFor(localDate)
    }
}

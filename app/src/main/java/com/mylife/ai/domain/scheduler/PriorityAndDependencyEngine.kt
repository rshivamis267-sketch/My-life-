package com.mylife.ai.domain.scheduler

import kotlin.math.roundToInt

object PriorityAndDependencyEngine {

    fun calculateDeadlineUrgency(daysRemaining: Int?): Int = when {
        daysRemaining == null -> 30
        daysRemaining <= 0 -> 100
        daysRemaining <= 3 -> 95
        daysRemaining <= 7 -> 85
        daysRemaining <= 14 -> 70
        daysRemaining <= 30 -> 55
        daysRemaining <= 60 -> 40
        else -> 25
    }

    /**
     * Blueprint Priority Formula:
     * (Importance * 0.25) + (Weakness * 0.20) + (Revision Urgency * 0.20)
     * + (Deadline Urgency * 0.15) + (Dependency * 0.10) + (Forgetting Risk * 0.10)
     */
    fun calculatePriorityScore(
        input: PriorityInput,
        weights: PriorityWeights = PriorityWeights()
    ): PriorityScoreBreakdown {
        val imp = input.examImportance.coerceIn(0, 100)
        val weak = input.personalWeakness.coerceIn(0, 100)
        val rev = input.revisionUrgency.coerceIn(0, 100)
        val deadline = calculateDeadlineUrgency(input.deadlineDaysRemaining)
        val dep = if (input.isBlockedByPrerequisite) 0 else input.dependencyReadiness.coerceIn(0, 100)
        val forget = input.forgettingRisk.coerceIn(0, 100)

        val impPart = imp * weights.examImportance
        val weakPart = weak * weights.personalWeakness
        val revPart = rev * weights.revisionUrgency
        val deadPart = deadline * weights.deadlineUrgency
        val depPart = dep * weights.learningDependency
        val forgetPart = forget * weights.forgettingRisk

        val weightSum = (
            weights.examImportance +
                weights.personalWeakness +
                weights.revisionUrgency +
                weights.deadlineUrgency +
                weights.learningDependency +
                weights.forgettingRisk
            ).takeIf { it > 0.0 } ?: 1.0

        val normalizedTotal = ((impPart + weakPart + revPart + deadPart + depPart + forgetPart) / weightSum)
            .roundToInt()
            .coerceIn(0, 100)

        val drivers = buildList {
            if (imp >= 70) add("High exam importance ($imp%)")
            if (weak >= 65) add("Weak area ($weak%)")
            if (rev >= 60) add("Urgent revision ($rev%)")
            if (deadline >= 70) add("Approaching deadline (${input.deadlineDaysRemaining}d)")
            if (forget >= 60) add("High forgetting risk ($forget%)")
            if (input.isBlockedByPrerequisite) {
                add("Blocked by prerequisite: ${input.prerequisiteTitle ?: "previous topic"}")
            }
        }

        val explanation = if (drivers.isEmpty()) {
            "Balanced priority ($normalizedTotal/100) across importance, weakness, revision, and deadline."
        } else {
            "Score $normalizedTotal/100 — ${drivers.joinToString(" • ")}."
        }

        return PriorityScoreBreakdown(
            totalScore = normalizedTotal,
            importanceComponent = impPart,
            weaknessComponent = weakPart,
            revisionComponent = revPart,
            deadlineComponent = deadPart,
            dependencyComponent = depPart,
            forgettingComponent = forgetPart,
            explanation = explanation
        )
    }

    fun partitionByDependency(
        candidates: List<PriorityInput>,
        allowOverride: Boolean = false
    ): Pair<List<PriorityInput>, List<PriorityInput>> {
        if (allowOverride) return candidates to emptyList()
        val eligible = candidates.filter { !it.isBlockedByPrerequisite }
        val blocked = candidates.filter { it.isBlockedByPrerequisite }
        return eligible to blocked
    }

    fun rankCandidates(
        candidates: List<PriorityInput>,
        weights: PriorityWeights = PriorityWeights(),
        allowDependencyOverride: Boolean = false
    ): List<ScoredCandidate> {
        val (eligible, _) = partitionByDependency(candidates, allowDependencyOverride)
        return eligible
            .map { candidate ->
                ScoredCandidate(
                    input = candidate,
                    breakdown = calculatePriorityScore(candidate, weights)
                )
            }
            .sortedWith(
                compareByDescending<ScoredCandidate> { it.breakdown.totalScore }
                    .thenByDescending { it.input.revisionUrgency }
                    .thenBy { it.input.deadlineDaysRemaining ?: Int.MAX_VALUE }
            )
    }

    fun resolvePriorityCollision(
        competingCandidates: List<PriorityInput>,
        weights: PriorityWeights = PriorityWeights()
    ): CollisionResolution? {
        val ranked = rankCandidates(competingCandidates, weights, allowDependencyOverride = false)
        val winner = ranked.firstOrNull() ?: return null
        val runnerUp = ranked.getOrNull(1)

        val reason = if (runnerUp == null) {
            "Selected \"${winner.input.title}\" (${winner.breakdown.totalScore}/100): ${winner.breakdown.explanation}"
        } else {
            val margin = winner.breakdown.totalScore - runnerUp.breakdown.totalScore
            "Selected \"${winner.input.title}\" (${winner.breakdown.totalScore}/100) over \"${runnerUp.input.title}\" " +
                "(${runnerUp.breakdown.totalScore}/100, +$margin pts). ${winner.breakdown.explanation}"
        }

        return CollisionResolution(
            winner = winner,
            runnerUp = runnerUp,
            reason = reason
        )
    }
}

package com.mylife.ai.domain.usecase

import com.mylife.ai.data.database.entity.StudySessionEntity
import com.mylife.ai.data.database.entity.TopicEntity
import com.mylife.ai.data.database.entity.UserSettingsEntity
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.domain.model.TaskType
import com.mylife.ai.domain.scheduler.ScoredCandidate
import com.mylife.ai.utils.DateTimeUtils

data class AntiProcrastinationNudge(
    val sessionId: Long,
    val title: String,
    val fiveMinuteStarter: String,
    val reason: String
)

data class DominoEffectAlert(
    val prerequisiteTopicId: Long,
    val prerequisiteTitle: String,
    val blockedDependentTitles: List<String>,
    val impactSummary: String
)

data class TomorrowProtectionSummary(
    val tomorrowDateKey: String,
    val tomorrowPlannedMinutes: Int,
    val dailyCapacityMinutes: Int,
    val unfinishedTodayCount: Int,
    val isTomorrowSafe: Boolean,
    val recommendation: String
)

data class RegretMinimizationPick(
    val title: String,
    val score: Int,
    val reason: String
)

enum class SessionAutopsyFactor(val label: String) {
    TOO_LONG("Task was too long"),
    UNSUITABLE_TIME("Scheduled at an unsuitable time"),
    WRONG_PRIORITY("Priority felt misaligned"),
    MISSING_DEPENDENCY("Needed prerequisite topic first"),
    INTERRUPTED("Interrupted during session"),
    UNREALISTIC_PLAN("Daily plan was overloaded")
}

object IntelligenceCoachEngine {

    /**
     * A. Anti-Procrastination Protocol:
     * Detects delayed/rescheduled/missed tasks and offers a low-friction 5-minute starter action.
     */
    fun detectAntiProcrastinationNudges(
        todaySessions: List<StudySessionEntity>
    ): List<AntiProcrastinationNudge> {
        return todaySessions
            .filter {
                it.status == SessionStatus.RESCHEDULED ||
                    it.status == SessionStatus.MISSED ||
                    it.status == SessionStatus.PARTIALLY_COMPLETED
            }
            .sortedByDescending { it.priorityScore }
            .take(3)
            .map { s ->
                AntiProcrastinationNudge(
                    sessionId = s.id,
                    title = s.title,
                    fiveMinuteStarter = "5-Min Starter: Open \"${s.title}\" for just 5 minutes — read 1 page or write 3 recall bullets, then decide if you want to continue.",
                    reason = "Delayed (${s.status.name.replace("_", " ").lowercase()}) — breaking inertia matters more than perfection."
                )
            }
    }

    /**
     * B. Domino Effect Predictor:
     * Identifies incomplete prerequisite topics that are currently blocking downstream topics.
     */
    fun predictDominoEffects(topics: List<TopicEntity>): List<DominoEffectAlert> {
        val topicsById = topics.associateBy { it.id }
        val dependentsByPrereq = topics
            .filter { it.prerequisiteTopicId != null && !it.isCompleted }
            .groupBy { it.prerequisiteTopicId!! }

        return dependentsByPrereq.mapNotNull { (prereqId, dependents) ->
            val prereq = topicsById[prereqId] ?: return@mapNotNull null
            if (prereq.isCompleted) return@mapNotNull null
            val titles = dependents.map { it.title }
            DominoEffectAlert(
                prerequisiteTopicId = prereq.id,
                prerequisiteTitle = prereq.title,
                blockedDependentTitles = titles,
                impactSummary = "Delaying \"${prereq.title}\" directly blocks ${titles.size} dependent topic(s): ${titles.take(3).joinToString(", ")}."
            )
        }.sortedByDescending { it.blockedDependentTitles.size }
    }

    /**
     * C. Tomorrow Protection System:
     * Audits tomorrow's capacity & today's unfinished backlog before the day ends.
     */
    fun evaluateTomorrowProtection(
        tomorrowDateKey: String,
        todaySessions: List<StudySessionEntity>,
        tomorrowSessions: List<StudySessionEntity>,
        settings: UserSettingsEntity
    ): TomorrowProtectionSummary {
        val capacityMins = (settings.dailyAvailableHours * 60).coerceAtLeast(60)
        val tomorrowPlanned = tomorrowSessions
            .filter { it.status != SessionStatus.SKIPPED && (it.taskType == TaskType.STUDY || it.taskType == TaskType.REVISION) }
            .sumOf { it.plannedDurationMinutes }

        val unfinishedToday = todaySessions.count {
            it.status == SessionStatus.MISSED ||
                it.status == SessionStatus.PARTIALLY_COMPLETED ||
                it.status == SessionStatus.UPCOMING ||
                it.status == SessionStatus.READY
        }

        val isSafe = tomorrowPlanned <= capacityMins
        val recommendation = when {
            !isSafe ->
                "Tomorrow already has ${DateTimeUtils.formatMinutes(tomorrowPlanned)} planned vs ${DateTimeUtils.formatMinutes(capacityMins)} capacity. Trim low-priority flexible tasks before sleeping."
            tomorrowPlanned == 0 && unfinishedToday > 0 ->
                "Tomorrow is open (${DateTimeUtils.formatMinutes(capacityMins)} capacity). You can safely carry over only the top 1–2 unfinished blocks without overloading."
            tomorrowPlanned == 0 ->
                "Tomorrow has no blocks scheduled yet. Pre-plan your first morning session tonight to eliminate morning friction."
            else ->
                "Tomorrow looks realistic (${DateTimeUtils.formatMinutes(tomorrowPlanned)} / ${DateTimeUtils.formatMinutes(capacityMins)} capacity)."
        }

        return TomorrowProtectionSummary(
            tomorrowDateKey = tomorrowDateKey,
            tomorrowPlannedMinutes = tomorrowPlanned,
            dailyCapacityMinutes = capacityMins,
            unfinishedTodayCount = unfinishedToday,
            isTomorrowSafe = isSafe,
            recommendation = recommendation
        )
    }

    /**
     * D. Regret Minimization Engine:
     * When time is scarce, isolates the single highest-value task to protect exam outcomes.
     */
    fun pickRegretMinimizer(rankedCandidates: List<ScoredCandidate>): RegretMinimizationPick? {
        val best = rankedCandidates.maxByOrNull { c ->
            c.breakdown.totalScore +
                (if (c.input.deadlineDaysRemaining != null && c.input.deadlineDaysRemaining <= 14) 20 else 0) +
                (if (c.input.revisionUrgency >= 75) 15 else 0)
        } ?: return null

        return RegretMinimizationPick(
            title = best.input.title,
            score = best.breakdown.totalScore,
            reason = "Highest regret-reduction impact today (${best.breakdown.totalScore}/100): ${best.breakdown.explanation}"
        )
    }

    /**
     * Concise, practical Session Autopsy summary (non-medical, planning-focused).
     */
    fun buildAutopsyNote(factors: List<SessionAutopsyFactor>, customNote: String): String {
        val factorSummary = factors.joinToString(", ") { it.label }
        val advice = when {
            SessionAutopsyFactor.TOO_LONG in factors -> "Next time: split into 35–45m blocks."
            SessionAutopsyFactor.UNSUITABLE_TIME in factors -> "Next time: move heavy study to your stronger energy window."
            SessionAutopsyFactor.UNREALISTIC_PLAN in factors -> "Next time: use Minimum Viable Day or trim optional tasks."
            SessionAutopsyFactor.MISSING_DEPENDENCY in factors -> "Next time: finish prerequisite topic first."
            SessionAutopsyFactor.INTERRUPTED in factors -> "Next time: enable Focus Mode Screen Lock."
            else -> "Adjusted for future planning."
        }
        return buildString {
            append("[Autopsy]")
            if (factorSummary.isNotBlank()) append(" Factors: $factorSummary.")
            if (customNote.isNotBlank()) append(" Note: ${customNote.trim()}.")
            append(" $advice")
        }
    }

    fun isBackupHeaderPlausible(rawJson: String): Boolean {
        val trimmed = rawJson.trim()
        return trimmed.startsWith("{") &&
            trimmed.endsWith("}") &&
            trimmed.contains("\"app\"") &&
            trimmed.contains("MYLIFE_AI") &&
            trimmed.contains("\"formatVersion\"")
    }
}

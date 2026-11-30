package com.mylife.ai.domain.usecase

import com.mylife.ai.data.database.entity.RevisionTaskEntity
import com.mylife.ai.data.database.entity.StudySessionEntity
import com.mylife.ai.data.database.entity.SubjectEntity
import com.mylife.ai.data.database.entity.TopicEntity
import com.mylife.ai.domain.model.DailyProgressSummary
import com.mylife.ai.domain.model.NextBestAction
import com.mylife.ai.domain.model.RevisionAlertSummary
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.utils.DateTimeUtils

object HomeDashboardEngine {

    fun computeDailyProgress(
        todaySessions: List<StudySessionEntity>,
        dailyGoalMinutes: Int
    ): DailyProgressSummary {
        val plannedFromSessions = todaySessions.sumOf { it.plannedDurationMinutes.coerceAtLeast(0) }
        val plannedTarget = if (plannedFromSessions > 0) plannedFromSessions else dailyGoalMinutes.coerceAtLeast(0)
        val actualMinutes = todaySessions.sumOf { it.actualDurationMinutes.coerceAtLeast(0) }
        val remainingMinutes = (plannedTarget - actualMinutes).coerceAtLeast(0)
        val completedSessions = todaySessions.count { it.status == SessionStatus.COMPLETED }
        val totalSessions = todaySessions.size
        val percent = if (plannedTarget > 0) {
            ((actualMinutes.toFloat() / plannedTarget.toFloat()) * 100f).toInt().coerceIn(0, 100)
        } else {
            0
        }

        return DailyProgressSummary(
            plannedMinutes = plannedTarget,
            actualMinutes = actualMinutes,
            remainingMinutes = remainingMinutes,
            completedSessions = completedSessions,
            totalSessions = totalSessions,
            completionPercent = percent
        )
    }

    fun computeRevisionAlertSummary(
        pendingRevisions: List<RevisionTaskEntity>,
        startOfTodayMillis: Long,
        endOfTodayMillis: Long,
        endOfWeekMillis: Long
    ): RevisionAlertSummary {
        val overdue = pendingRevisions.count { it.dueAtMillis < startOfTodayMillis }
        val dueToday = pendingRevisions.count { it.dueAtMillis in startOfTodayMillis..endOfTodayMillis }
        val upcoming = pendingRevisions.count { it.dueAtMillis in (endOfTodayMillis + 1)..endOfWeekMillis }
        return RevisionAlertSummary(
            dueTodayCount = dueToday,
            overdueCount = overdue,
            upcomingCount = upcoming,
            totalWaitingCount = pendingRevisions.size
        )
    }

    fun buildNextBestAction(
        todaySessions: List<StudySessionEntity>,
        subjectsById: Map<Long, SubjectEntity>,
        topicsById: Map<Long, TopicEntity>,
        pendingRevisions: List<RevisionTaskEntity>,
        endOfTodayMillis: Long
    ): NextBestAction? {
        // 1. Prioritize active/running session first
        val activeSession = todaySessions.firstOrNull {
            it.status == SessionStatus.RUNNING || it.status == SessionStatus.PAUSED
        }
        if (activeSession != null) {
            val subjectName = activeSession.subjectId?.let { subjectsById[it]?.name }
            return NextBestAction(
                title = activeSession.title,
                subtitle = subjectName ?: activeSession.taskType.name,
                reason = if (activeSession.status == SessionStatus.RUNNING) {
                    "Currently active session in progress. Finish this block before switching."
                } else {
                    "This session is paused. Resume it to avoid breaking momentum."
                },
                actionTag = "Active Session",
                relatedSessionId = activeSession.id
            )
        }

        // 2. Next, check urgent/overdue revisions due by today
        val urgentRevision = pendingRevisions
            .filter { it.dueAtMillis <= endOfTodayMillis }
            .maxByOrNull { rev ->
                val subject = subjectsById[rev.subjectId]
                val topic = topicsById[rev.topicId]
                val importance = subject?.examImportance ?: 50
                val weakness = subject?.personalWeakness ?: 50
                val recallGap = 100 - (topic?.recallScore ?: 50)
                (rev.urgencyScore * 2) + importance + weakness + recallGap
            }

        if (urgentRevision != null) {
            val subject = subjectsById[urgentRevision.subjectId]
            val topic = topicsById[urgentRevision.topicId]
            val topicTitle = topic?.title ?: "Scheduled Topic"
            val subjectName = subject?.name ?: "Study"
            val reasons = buildList {
                if (urgentRevision.dueAtMillis < endOfTodayMillis - 86_400_000L) {
                    add("overdue revision")
                } else {
                    add("revision due today")
                }
                if ((subject?.examImportance ?: 0) >= 70) add("high exam importance")
                if ((topic?.recallScore ?: 100) <= 50) add("low recall (${topic?.recallScore ?: 0}%)")
            }
            return NextBestAction(
                title = "Revise $subjectName: $topicTitle",
                subtitle = "Step #${urgentRevision.revisionStep} Revision",
                reason = "Reason: ${reasons.joinToString(", ").replaceFirstChar { it.uppercase() }}.",
                actionTag = "Revision Priority",
                relatedRevisionId = urgentRevision.id
            )
        }

        // 3. Next, pick highest priority upcoming/ready/missed session today
        val candidateSession = todaySessions
            .filter {
                it.status == SessionStatus.READY ||
                    it.status == SessionStatus.UPCOMING ||
                    it.status == SessionStatus.PARTIALLY_COMPLETED ||
                    it.status == SessionStatus.RESCHEDULED
            }
            .maxByOrNull { session ->
                val subject = session.subjectId?.let { subjectsById[it] }
                session.priorityScore + ((subject?.examImportance ?: 50) / 2) + ((subject?.personalWeakness ?: 50) / 2)
            }

        if (candidateSession != null) {
            val subject = candidateSession.subjectId?.let { subjectsById[it] }
            val reasons = buildList {
                add("priority score ${candidateSession.priorityScore}/100")
                if ((subject?.examImportance ?: 0) >= 70) add("high exam importance")
                if ((subject?.personalWeakness ?: 0) >= 65) add("weak subject focus")
                if (candidateSession.status == SessionStatus.PARTIALLY_COMPLETED) add("partially completed earlier")
            }
            return NextBestAction(
                title = candidateSession.title,
                subtitle = subject?.name ?: DateTimeUtils.formatMillisAsTime(candidateSession.plannedStartMillis),
                reason = "Reason: ${reasons.joinToString(", ").replaceFirstChar { it.uppercase() }}.",
                actionTag = "Scheduled Focus",
                relatedSessionId = candidateSession.id
            )
        }

        // 4. Finally, recommend weakest incomplete topic if any exists
        val weakTopic = topicsById.values
            .filter { !it.isCompleted }
            .maxByOrNull { topic ->
                val subject = subjectsById[topic.subjectId]
                val masteryAvg = (topic.understandingScore + topic.recallScore + topic.practiceScore + topic.retentionScore) / 4
                (100 - masteryAvg) + (subject?.examImportance ?: 50)
            }

        if (weakTopic != null) {
            val subjectName = subjectsById[weakTopic.subjectId]?.name ?: "Subject"
            return NextBestAction(
                title = "Study $subjectName: ${weakTopic.title}",
                subtitle = "Incomplete Topic",
                reason = "Reason: Incomplete topic with ${weakTopic.recallScore}% recall and ${weakTopic.understandingScore}% understanding.",
                actionTag = "Topic Mastery"
            )
        }

        // Strict rule: never fabricate a recommendation when no data exists
        return null
    }

    fun buildDailyInsights(
        todaySessions: List<StudySessionEntity>,
        revisionAlert: RevisionAlertSummary,
        progress: DailyProgressSummary
    ): List<String> {
        val insights = mutableListOf<String>()

        if (todaySessions.isNotEmpty()) {
            insights.add(
                "You completed ${progress.completedSessions} out of ${progress.totalSessions} planned session(s) today."
            )
            val plannedSessionMinutes = todaySessions.sumOf { it.plannedDurationMinutes }
            val diff = plannedSessionMinutes - progress.actualMinutes
            if (diff > 0 && progress.actualMinutes > 0) {
                insights.add(
                    "Your actual study duration is ${DateTimeUtils.formatMinutes(diff)} below today's scheduled plan."
                )
            } else if (progress.actualMinutes >= plannedSessionMinutes && plannedSessionMinutes > 0) {
                insights.add(
                    "You matched or exceeded your scheduled study duration (${DateTimeUtils.formatMinutes(progress.actualMinutes)})."
                )
            }
            val missedCount = todaySessions.count { it.status == SessionStatus.MISSED }
            if (missedCount > 0) {
                insights.add("$missedCount session(s) missed today — use Rescue My Day to rebalance.")
            }
        }

        if (revisionAlert.overdueCount > 0) {
            insights.add("${revisionAlert.overdueCount} revision topic(s) are overdue and need attention.")
        } else if (revisionAlert.dueTodayCount > 0) {
            insights.add("${revisionAlert.dueTodayCount} revision topic(s) are due today.")
        }

        return insights
    }
}

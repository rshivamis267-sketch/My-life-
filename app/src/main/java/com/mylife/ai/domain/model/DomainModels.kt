package com.mylife.ai.domain.model

enum class TaskType {
    STUDY,
    REVISION,
    EXERCISE,
    DAILY_ROUTINE,
    PERSONAL,
    BREAK,
    SLEEP,
    CUSTOM
}

enum class SessionStatus {
    UPCOMING,
    READY,
    RUNNING,
    PAUSED,
    COMPLETED,
    PARTIALLY_COMPLETED,
    MISSED,
    RESCHEDULED,
    SKIPPED
}

enum class ElasticityType {
    FIXED,
    FLEXIBLE,
    DEFERRABLE,
    OPTIONAL
}

enum class RecallRating {
    FORGOT_COMPLETELY,
    DIFFICULT,
    PARTIAL_RECALL,
    GOOD_RECALL,
    PERFECT_RECALL
}

enum class FocusState {
    ACTIVE,
    PAUSED,
    COMPLETED,
    EXITED_EARLY
}

data class HomeOverview(
    val plannedMinutesToday: Int = 0,
    val actualMinutesToday: Int = 0,
    val completedSessionsToday: Int = 0,
    val pendingSessionsToday: Int = 0,
    val dueRevisionsCount: Int = 0,
    val activeFocusTitle: String? = null,
    val upcomingSessionTitle: String? = null,
    val upcomingSessionTime: String? = null,
    val totalSubjects: Int = 0,
    val totalTopics: Int = 0
)

data class ProgressOverview(
    val activeStudyDaysLast7: Int = 0,
    val weeklyActualMinutes: Int = 0,
    val totalCompletedSessions: Int = 0,
    val totalRevisions: Int = 0,
    val completedRevisions: Int = 0,
    val totalSubjects: Int = 0,
    val totalTopics: Int = 0,
    val completedTopics: Int = 0
)

data class DailyProgressSummary(
    val plannedMinutes: Int = 0,
    val actualMinutes: Int = 0,
    val remainingMinutes: Int = 0,
    val completedSessions: Int = 0,
    val totalSessions: Int = 0,
    val completionPercent: Int = 0
)

data class RevisionAlertSummary(
    val dueTodayCount: Int = 0,
    val overdueCount: Int = 0,
    val upcomingCount: Int = 0,
    val totalWaitingCount: Int = 0
)

data class NextBestAction(
    val title: String,
    val subtitle: String,
    val reason: String,
    val actionTag: String,
    val relatedSessionId: Long? = null,
    val relatedRevisionId: Long? = null
)

data class EnrichedSessionItem(
    val id: Long,
    val title: String,
    val subjectName: String?,
    val chapterName: String?,
    val topicTitle: String?,
    val taskType: TaskType,
    val elasticityType: ElasticityType,
    val priorityScore: Int,
    val plannedStartMillis: Long,
    val plannedEndMillis: Long,
    val plannedDurationMinutes: Int,
    val actualStartMillis: Long?,
    val actualEndMillis: Long?,
    val actualDurationMinutes: Int,
    val actualDurationSeconds: Long = 0L,
    val status: SessionStatus,
    val notes: String
)

data class EnrichedRevisionItem(
    val id: Long,
    val topicId: Long,
    val topicTitle: String,
    val subjectName: String,
    val dueAtMillis: Long,
    val isOverdue: Boolean,
    val isDueToday: Boolean,
    val urgencyScore: Int,
    val revisionStep: Int
)

data class ActiveFocusSummary(
    val id: Long,
    val title: String,
    val objective: String,
    val plannedDurationSeconds: Long,
    val activeDurationSeconds: Long,
    val startedAtMillis: Long,
    val status: FocusState
)

data class HomeDashboardData(
    val progress: DailyProgressSummary = DailyProgressSummary(),
    val activeSession: EnrichedSessionItem? = null,
    val nextSession: EnrichedSessionItem? = null,
    val todaySessions: List<EnrichedSessionItem> = emptyList(),
    val nextBestAction: NextBestAction? = null,
    val revisionAlert: RevisionAlertSummary = RevisionAlertSummary(),
    val pendingRevisions: List<EnrichedRevisionItem> = emptyList(),
    val activeFocus: ActiveFocusSummary? = null,
    val dailyInsights: List<String> = emptyList(),
    val subjectNames: List<String> = emptyList(),
    val hasAnyStudyData: Boolean = false
)

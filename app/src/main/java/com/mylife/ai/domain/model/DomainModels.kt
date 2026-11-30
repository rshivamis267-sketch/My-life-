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

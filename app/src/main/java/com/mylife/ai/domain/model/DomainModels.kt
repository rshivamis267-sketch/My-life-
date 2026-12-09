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

enum class NoteCategory(val label: String) {
    GENERAL_NOTE("Text Note"),
    IMPORTANT_FACT("Important Fact"),
    FORMULA("Formula"),
    DIFFICULT_POINT("Difficult Point"),
    MISTAKE_NOTE("Mistake"),
    EXAM_TRICK("Exam Trick")
}

enum class MistakeType(val label: String) {
    CONCEPTUAL_ERROR("Conceptual Error"),
    MEMORY_ERROR("Memory Error"),
    CALCULATION_ERROR("Calculation Error"),
    CARELESSNESS("Carelessness"),
    MISREADING_QUESTION("Misreading Question"),
    TIME_MANAGEMENT_ERROR("Time Management Error")
}

enum class TopicMasteryLevel(val label: String) {
    NOT_STARTED("Not Started"),
    WEAK("Weak"),
    LEARNING("In Progress"),
    STRONG("Strong"),
    MASTERED("Mastered")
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

// --- PHASE 3: STUDY MANAGEMENT DOMAIN MODELS ---

data class TopicMasterySummary(
    val overallScore: Int,
    val level: TopicMasteryLevel
)

data class SubjectStatsItem(
    val id: Long,
    val name: String,
    val colorHex: String,
    val examImportance: Int,
    val personalWeakness: Int,
    val targetCompletionMillis: Long?,
    val examTags: String,
    val orderIndex: Int,
    val totalChapters: Int,
    val completedChapters: Int,
    val totalParts: Int,
    val totalTopics: Int,
    val completedTopics: Int,
    val actualStudyMinutes: Int,
    val pendingRevisions: Int,
    val unresolvedMistakes: Int
)

data class ChapterStatsItem(
    val id: Long,
    val subjectId: Long,
    val name: String,
    val orderIndex: Int,
    val isCompleted: Boolean,
    val totalParts: Int,
    val totalTopics: Int,
    val completedTopics: Int
)

data class PartStatsItem(
    val id: Long,
    val chapterId: Long,
    val subjectId: Long,
    val name: String,
    val orderIndex: Int,
    val isCompleted: Boolean,
    val totalTopics: Int,
    val completedTopics: Int
)

data class TopicItemModel(
    val id: Long,
    val partId: Long,
    val chapterId: Long,
    val subjectId: Long,
    val subjectName: String,
    val chapterName: String,
    val partName: String,
    val title: String,
    val understandingScore: Int,
    val recallScore: Int,
    val practiceScore: Int,
    val retentionScore: Int,
    val difficultyLevel: Int,
    val totalTimeSpentMinutes: Int,
    val practiceQuestionsSolved: Int,
    val isCompleted: Boolean,
    val lastStudiedAt: Long?,
    val nextRevisionAt: Long?,
    val orderIndex: Int,
    val mastery: TopicMasterySummary,
    val notesCount: Int,
    val completedRevisionsCount: Int,
    val pendingRevisionsCount: Int
)

data class StudyNoteItem(
    val id: Long,
    val subjectId: Long,
    val chapterId: Long?,
    val topicId: Long,
    val topicTitle: String,
    val subjectName: String,
    val category: NoteCategory,
    val title: String,
    val content: String,
    val updatedAt: Long
)

data class MistakeLogItem(
    val id: Long,
    val subjectId: Long,
    val chapterId: Long?,
    val topicId: Long?,
    val subjectName: String,
    val chapterName: String?,
    val topicTitle: String?,
    val mistakeType: MistakeType,
    val description: String,
    val correctExplanation: String,
    val repetitionCount: Int,
    val isResolved: Boolean,
    val createdAt: Long
)

data class TopicRevisionHistoryItem(
    val id: Long,
    val revisionStep: Int,
    val dueAtMillis: Long,
    val completedAtMillis: Long?,
    val isCompleted: Boolean,
    val recallRating: RecallRating?
)

data class GlobalStudySearchResult(
    val matchType: String,
    val title: String,
    val subtitle: String,
    val subjectId: Long,
    val chapterId: Long? = null,
    val partId: Long? = null,
    val topicId: Long? = null
)

data class StudyVaultData(
    val subjects: List<SubjectStatsItem> = emptyList(),
    val chapters: List<ChapterStatsItem> = emptyList(),
    val parts: List<PartStatsItem> = emptyList(),
    val topics: List<TopicItemModel> = emptyList(),
    val notes: List<StudyNoteItem> = emptyList(),
    val mistakes: List<MistakeLogItem> = emptyList(),
    val revisionHistoryByTopic: Map<Long, List<TopicRevisionHistoryItem>> = emptyMap()
)

// --- PHASE 4: ADVANCED TIMETABLE & HYBRID MODE MODELS ---

enum class ConflictSeverity {
    WARNING,
    BLOCKING
}

data class ScheduleConflict(
    val type: String,
    val message: String,
    val severity: ConflictSeverity
)

data class SubTaskDraft(
    val title: String,
    val durationMinutes: Int,
    val note: String = ""
)

data class SubTaskItemModel(
    val id: Long,
    val sessionId: Long,
    val title: String,
    val plannedStartMillis: Long,
    val plannedEndMillis: Long,
    val actualStartMillis: Long?,
    val actualEndMillis: Long?,
    val status: SessionStatus,
    val note: String,
    val orderIndex: Int
)

data class TimetableSessionModel(
    val session: EnrichedSessionItem,
    val dateKey: String,
    val isHybridMode: Boolean,
    val subTasks: List<SubTaskItemModel> = emptyList(),
    val startDelayMinutes: Int? = null,
    val finishVarianceMinutes: Int? = null
) {
    val completedSubTasksCount: Int
        get() = subTasks.count { it.status == SessionStatus.COMPLETED }

    val subTaskProgressFraction: Float
        get() = if (subTasks.isEmpty()) 0f else completedSubTasksCount.toFloat() / subTasks.size.toFloat()
}

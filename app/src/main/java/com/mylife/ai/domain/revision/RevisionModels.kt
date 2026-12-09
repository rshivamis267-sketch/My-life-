package com.mylife.ai.domain.revision

import com.mylife.ai.domain.model.RecallRating
import com.mylife.ai.domain.model.StudyNoteItem

data class RevisionConfig(
    val intervalsDays: List<Int> = DEFAULT_INTERVALS_DAYS,
    val maxRevisionsPerDay: Int = 8
) {
    companion object {
        val DEFAULT_INTERVALS_DAYS = listOf(1, 7, 21, 45, 90)
    }
}

enum class RevisionQueueSection(val label: String) {
    DUE_TODAY("Due Today"),
    OVERDUE("Overdue"),
    UPCOMING("Upcoming"),
    COMPLETED("Completed"),
    DIFFICULT("Difficult")
}

data class RevisionCardModel(
    val id: Long,
    val topicId: Long,
    val subjectId: Long,
    val topicTitle: String,
    val subjectName: String,
    val chapterName: String,
    val revisionStep: Int,
    val dueAtMillis: Long,
    val completedAtMillis: Long?,
    val lastStudiedAtMillis: Long?,
    val isCompleted: Boolean,
    val lastRecallRating: RecallRating?,
    val failedCount: Int,
    val urgencyScore: Int,
    val whyDueReason: String,
    val needsConceptualRelearning: Boolean,
    val isOverdue: Boolean,
    val isDueToday: Boolean,
    val currentRecallScore: Int,
    val currentRetentionScore: Int,
    val practiceQuestionsSolved: Int
)

data class AdaptiveRevisionDecision(
    val nextStep: Int,
    val nextIntervalDays: Int,
    val nextDueAtMillis: Long,
    val updatedRecallScore: Int,
    val updatedRetentionScore: Int,
    val updatedFailedCount: Int,
    val flaggedForConceptualRelearning: Boolean,
    val explanation: String
)

data class SubjectRetentionStat(
    val subjectName: String,
    val averageRetentionPercent: Int,
    val totalRevisions: Int,
    val successfulRecalls: Int,
    val failedRecalls: Int
)

data class RevisionAnalyticsSummary(
    val totalRevisions: Int = 0,
    val completedRevisions: Int = 0,
    val successfulRecalls: Int = 0,
    val failedRecalls: Int = 0,
    val repeatedlyForgottenTopicsCount: Int = 0,
    val consistencyPercent: Int = 0,
    val subjectRetentionStats: List<SubjectRetentionStat> = emptyList()
)

data class RevisionHubData(
    val config: RevisionConfig = RevisionConfig(),
    val dueToday: List<RevisionCardModel> = emptyList(),
    val overdue: List<RevisionCardModel> = emptyList(),
    val upcoming: List<RevisionCardModel> = emptyList(),
    val completed: List<RevisionCardModel> = emptyList(),
    val difficultTopics: List<RevisionCardModel> = emptyList(),
    val calendarCountByDateKey: Map<String, Int> = emptyMap(),
    val weeklyLoadByDateKey: Map<String, Int> = emptyMap(),
    val analytics: RevisionAnalyticsSummary = RevisionAnalyticsSummary(),
    val notesByTopicId: Map<Long, List<StudyNoteItem>> = emptyMap()
)

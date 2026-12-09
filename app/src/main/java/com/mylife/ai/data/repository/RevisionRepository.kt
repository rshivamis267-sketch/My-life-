package com.mylife.ai.data.repository

import android.content.Context
import com.mylife.ai.data.database.dao.StudyDao
import com.mylife.ai.data.database.dao.TrackingDao
import com.mylife.ai.data.database.entity.ChapterEntity
import com.mylife.ai.data.database.entity.RevisionTaskEntity
import com.mylife.ai.data.database.entity.StudyNoteEntity
import com.mylife.ai.data.database.entity.SubjectEntity
import com.mylife.ai.data.database.entity.TopicEntity
import com.mylife.ai.domain.model.RecallRating
import com.mylife.ai.domain.model.StudyNoteItem
import com.mylife.ai.domain.revision.AdaptiveRevisionDecision
import com.mylife.ai.domain.revision.RevisionAnalyticsSummary
import com.mylife.ai.domain.revision.RevisionCardModel
import com.mylife.ai.domain.revision.RevisionConfig
import com.mylife.ai.domain.revision.RevisionEngine
import com.mylife.ai.domain.revision.RevisionHubData
import com.mylife.ai.domain.revision.SubjectRetentionStat
import com.mylife.ai.utils.DateTimeUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

class RevisionRepository(
    context: Context,
    private val studyDao: StudyDao,
    private val trackingDao: TrackingDao
) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val configFlow = MutableStateFlow(loadConfigFromPrefs())

    fun observeRevisionHubData(): Flow<RevisionHubData> {
        val academicFlow = combine(
            studyDao.observeSubjects(),
            studyDao.observeChapters(),
            studyDao.observeTopics(),
            studyDao.observeAllNotes()
        ) { subjects, chapters, topics, notes ->
            AcademicRevisionBundle(subjects, chapters, topics, notes)
        }

        val revFlow = combine(
            trackingDao.observeAllRevisions(),
            configFlow
        ) { revisions, config ->
            revisions to config
        }

        return combine(academicFlow, revFlow) { academic, (revisions, config) ->
            buildRevisionHubData(academic, revisions, config)
        }
    }

    fun updateConfig(intervalsCsv: String, maxPerDay: Int): RevisionConfig {
        val parsed = RevisionEngine.parseIntervalsCsv(intervalsCsv)
        val safeMax = maxPerDay.coerceIn(1, 30)
        val updated = RevisionConfig(intervalsDays = parsed, maxRevisionsPerDay = safeMax)
        prefs.edit()
            .putString(KEY_INTERVALS_CSV, RevisionEngine.formatIntervalsCsv(parsed))
            .putInt(KEY_MAX_PER_DAY, safeMax)
            .apply()
        configFlow.value = updated
        return updated
    }

    suspend fun completeGuidedRevision(
        revisionId: Long,
        rating: RecallRating,
        practiceQuestionsSolvedNow: Int
    ): AdaptiveRevisionDecision? {
        val current = trackingDao.getRevisionById(revisionId) ?: return null
        val topic = studyDao.getTopicById(current.topicId) ?: return null
        val now = System.currentTimeMillis()

        val allPending = trackingDao.observePendingRevisions().first()
        val loadByDate = allPending
            .filter { it.id != revisionId }
            .groupingBy { RevisionEngine.dateKeyFromMillis(it.dueAtMillis) }
            .eachCount()

        val decision = RevisionEngine.computeNextAdaptiveRevision(
            currentStep = current.revisionStep,
            rating = rating,
            currentFailedCount = current.failedCount,
            currentRecallScore = topic.recallScore,
            currentRetentionScore = topic.retentionScore,
            nowMillis = now,
            config = configFlow.value,
            scheduledCountByDateKey = loadByDate
        )

        // 1. Mark current revision completed
        trackingDao.updateRevisionTask(
            current.copy(
                isCompleted = true,
                completedAtMillis = now,
                recallRating = rating,
                failedCount = decision.updatedFailedCount,
                updatedAt = now
            )
        )

        // 2. Update Topic recall, retention, practice count & next revision date
        studyDao.updateTopic(
            topic.copy(
                recallScore = decision.updatedRecallScore,
                retentionScore = decision.updatedRetentionScore,
                practiceQuestionsSolved = topic.practiceQuestionsSolved + practiceQuestionsSolvedNow.coerceAtLeast(0),
                lastStudiedAt = now,
                nextRevisionAt = decision.nextDueAtMillis,
                updatedAt = now
            )
        )

        // 3. Schedule next adaptive revision only if no duplicate pending revision exists
        if (trackingDao.countPendingRevisionsForTopic(topic.id) == 0) {
            trackingDao.insertRevisionTask(
                RevisionTaskEntity(
                    topicId = topic.id,
                    subjectId = topic.subjectId,
                    revisionStep = decision.nextStep,
                    dueAtMillis = decision.nextDueAtMillis,
                    isCompleted = false,
                    recallRating = rating,
                    failedCount = decision.updatedFailedCount,
                    urgencyScore = if (decision.flaggedForConceptualRelearning) 92 else 55,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        return decision
    }

    suspend fun rescheduleRevision(revisionId: Long, daysFromNow: Int) {
        val current = trackingDao.getRevisionById(revisionId) ?: return
        if (current.isCompleted) return
        val now = System.currentTimeMillis()
        val newDue = now + (daysFromNow.coerceIn(0, 60) * 86_400_000L)
        trackingDao.updateRevisionTask(
            current.copy(
                dueAtMillis = newDue,
                updatedAt = now
            )
        )
        val topic = studyDao.getTopicById(current.topicId)
        if (topic != null) {
            studyDao.updateTopic(topic.copy(nextRevisionAt = newDue, updatedAt = now))
        }
    }

    private fun buildRevisionHubData(
        academic: AcademicRevisionBundle,
        revisions: List<RevisionTaskEntity>,
        config: RevisionConfig
    ): RevisionHubData {
        val now = System.currentTimeMillis()
        val startOfToday = DateTimeUtils.startOfTodayMillis()
        val endOfToday = DateTimeUtils.endOfTodayMillis()

        val subjectsById = academic.subjects.associateBy { it.id }
        val chaptersById = academic.chapters.associateBy { it.id }
        val topicsById = academic.topics.associateBy { it.id }

        val cards = revisions.map { rev ->
            val subject = subjectsById[rev.subjectId]
            val topic = topicsById[rev.topicId]
            val chapter = topic?.chapterId?.let { chaptersById[it] }
            val deadlineDays = subject?.targetCompletionMillis?.let {
                ((it - now) / 86_400_000L).toInt()
            }

            val (urgency, reason) = RevisionEngine.computeUrgencyAndReason(
                dueAtMillis = rev.dueAtMillis,
                nowMillis = now,
                lastRecallRating = rev.recallRating,
                failedCount = rev.failedCount,
                subjectImportance = subject?.examImportance ?: 55,
                deadlineDaysRemaining = deadlineDays
            )

            val isOverdue = !rev.isCompleted && rev.dueAtMillis < startOfToday
            val isDueToday = !rev.isCompleted && rev.dueAtMillis in startOfToday..endOfToday
            val needsRelearn = rev.failedCount >= 2 ||
                rev.recallRating == RecallRating.FORGOT_COMPLETELY ||
                ((topic?.recallScore ?: 100) < 40 && rev.failedCount >= 1)

            RevisionCardModel(
                id = rev.id,
                topicId = rev.topicId,
                subjectId = rev.subjectId,
                topicTitle = topic?.title ?: "Topic #${rev.topicId}",
                subjectName = subject?.name ?: "General",
                chapterName = chapter?.name ?: "",
                revisionStep = rev.revisionStep,
                dueAtMillis = rev.dueAtMillis,
                completedAtMillis = rev.completedAtMillis,
                lastStudiedAtMillis = topic?.lastStudiedAt,
                isCompleted = rev.isCompleted,
                lastRecallRating = rev.recallRating,
                failedCount = rev.failedCount,
                urgencyScore = urgency,
                whyDueReason = reason,
                needsConceptualRelearning = needsRelearn,
                isOverdue = isOverdue,
                isDueToday = isDueToday,
                currentRecallScore = topic?.recallScore ?: 0,
                currentRetentionScore = topic?.retentionScore ?: 0,
                practiceQuestionsSolved = topic?.practiceQuestionsSolved ?: 0
            )
        }

        val pendingCards = cards.filter { !it.isCompleted }
        val overdue = pendingCards.filter { it.isOverdue }.sortedByDescending { it.urgencyScore }
        val dueToday = pendingCards.filter { it.isDueToday }.sortedByDescending { it.urgencyScore }
        val upcoming = pendingCards.filter { !it.isOverdue && !it.isDueToday }.sortedBy { it.dueAtMillis }
        val completed = cards.filter { it.isCompleted }.sortedByDescending { it.completedAtMillis ?: it.dueAtMillis }
        val difficult = pendingCards
            .filter { it.needsConceptualRelearning || it.failedCount >= 1 }
            .sortedWith(compareByDescending<RevisionCardModel> { it.failedCount }.thenByDescending { it.urgencyScore })

        val calendarCounts = pendingCards
            .groupingBy { RevisionEngine.dateKeyFromMillis(it.dueAtMillis) }
            .eachCount()

        val todayLocal = DateTimeUtils.parseDateKey(DateTimeUtils.todayDateKey())
        val weeklyLoad = (0L..6L).associate { offset ->
            val key = DateTimeUtils.dateKeyFor(todayLocal.plusDays(offset))
            key to (calendarCounts[key] ?: 0)
        }

        // Real Revision Analytics
        val completedRevs = revisions.filter { it.isCompleted }
        val successful = completedRevs.count {
            it.recallRating == RecallRating.GOOD_RECALL || it.recallRating == RecallRating.PERFECT_RECALL
        }
        val failed = completedRevs.count {
            it.recallRating == RecallRating.FORGOT_COMPLETELY || it.recallRating == RecallRating.DIFFICULT
        }
        val repeatedlyForgottenTopicIds = revisions
            .filter { it.failedCount >= 2 }
            .map { it.topicId }
            .toSet()

        val dueOrDoneCount = overdue.size + dueToday.size + completedRevs.size
        val consistencyPct = if (dueOrDoneCount > 0) {
            ((completedRevs.size.toFloat() / dueOrDoneCount.toFloat()) * 100f).toInt().coerceIn(0, 100)
        } else 0

        val subjectStats = academic.subjects.mapNotNull { sub ->
            val subRevs = revisions.filter { it.subjectId == sub.id }
            val subTopics = academic.topics.filter { it.subjectId == sub.id }
            if (subRevs.isEmpty() && subTopics.isEmpty()) return@mapNotNull null
            val avgRetention = if (subTopics.isNotEmpty()) {
                subTopics.map { it.retentionScore }.average().toInt()
            } else 0
            val subCompleted = subRevs.filter { it.isCompleted }
            SubjectRetentionStat(
                subjectName = sub.name,
                averageRetentionPercent = avgRetention,
                totalRevisions = subRevs.size,
                successfulRecalls = subCompleted.count {
                    it.recallRating == RecallRating.GOOD_RECALL || it.recallRating == RecallRating.PERFECT_RECALL
                },
                failedRecalls = subCompleted.count {
                    it.recallRating == RecallRating.FORGOT_COMPLETELY || it.recallRating == RecallRating.DIFFICULT
                }
            )
        }

        val notesMap = academic.notes.map { note ->
            StudyNoteItem(
                id = note.id,
                subjectId = note.subjectId,
                chapterId = note.chapterId,
                topicId = note.topicId,
                topicTitle = topicsById[note.topicId]?.title ?: "Topic",
                subjectName = subjectsById[note.subjectId]?.name ?: "Subject",
                category = note.category,
                title = note.title,
                content = note.content,
                updatedAt = note.updatedAt
            )
        }.groupBy { it.topicId }

        return RevisionHubData(
            config = config,
            dueToday = dueToday,
            overdue = overdue,
            upcoming = upcoming,
            completed = completed,
            difficultTopics = difficult,
            calendarCountByDateKey = calendarCounts,
            weeklyLoadByDateKey = weeklyLoad,
            analytics = RevisionAnalyticsSummary(
                totalRevisions = revisions.size,
                completedRevisions = completedRevs.size,
                successfulRecalls = successful,
                failedRecalls = failed,
                repeatedlyForgottenTopicsCount = repeatedlyForgottenTopicIds.size,
                consistencyPercent = consistencyPct,
                subjectRetentionStats = subjectStats
            ),
            notesByTopicId = notesMap
        )
    }

    private fun loadConfigFromPrefs(): RevisionConfig {
        val csv = prefs.getString(KEY_INTERVALS_CSV, null)
        val intervals = if (csv != null) {
            RevisionEngine.parseIntervalsCsv(csv)
        } else {
            RevisionConfig.DEFAULT_INTERVALS_DAYS
        }
        val maxPerDay = prefs.getInt(KEY_MAX_PER_DAY, 8).coerceIn(1, 30)
        return RevisionConfig(intervalsDays = intervals, maxRevisionsPerDay = maxPerDay)
    }

    private data class AcademicRevisionBundle(
        val subjects: List<SubjectEntity>,
        val chapters: List<ChapterEntity>,
        val topics: List<TopicEntity>,
        val notes: List<StudyNoteEntity>
    )

    companion object {
        private const val PREFS_NAME = "mylife_revision_prefs"
        private const val KEY_INTERVALS_CSV = "intervals_csv"
        private const val KEY_MAX_PER_DAY = "max_per_day"
    }
}

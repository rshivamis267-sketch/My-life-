package com.mylife.ai.data.repository

import com.mylife.ai.data.database.dao.SessionDao
import com.mylife.ai.data.database.dao.StudyDao
import com.mylife.ai.data.database.dao.TrackingDao
import com.mylife.ai.domain.model.RecallRating
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.domain.model.TopicMasteryLevel
import com.mylife.ai.domain.revision.RevisionEngine
import com.mylife.ai.domain.usecase.IntelligenceCoachEngine
import com.mylife.ai.domain.usecase.SessionAutopsyFactor
import com.mylife.ai.domain.usecase.StudyMasteryEngine
import com.mylife.ai.utils.DateTimeUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.format.TextStyle
import java.util.Locale

data class DailyAnalyticsData(
    val plannedMinutes: Int = 0,
    val actualMinutes: Int = 0,
    val completionPercent: Int = 0,
    val missedSessions: Int = 0,
    val focusMinutes: Int = 0
)

data class DailyStudyBar(
    val dateKey: String,
    val shortDayLabel: String,
    val plannedMinutes: Int,
    val actualMinutes: Int
)

data class WeeklyAnalyticsData(
    val totalStudyMinutes: Int = 0,
    val activeDaysCount: Int = 0,
    val completedSessions: Int = 0,
    val missedSessions: Int = 0,
    val dailyBars: List<DailyStudyBar> = emptyList()
)

data class SubjectAnalyticsRow(
    val subjectId: Long,
    val subjectName: String,
    val colorHex: String,
    val studyMinutes: Int,
    val completedTopics: Int,
    val totalTopics: Int,
    val weaknessPercent: Int,
    val averageRecallPercent: Int,
    val revisionEfficiencyPercent: Int
)

data class LearningAnalyticsData(
    val averageUnderstanding: Int = 0,
    val averageRecall: Int = 0,
    val averagePractice: Int = 0,
    val averageRetention: Int = 0,
    val masteredTopics: Int = 0,
    val strongTopics: Int = 0,
    val learningTopics: Int = 0,
    val weakTopics: Int = 0,
    val notStartedTopics: Int = 0,
    val totalTopics: Int = 0
)

data class AutopsyCandidateSession(
    val id: Long,
    val title: String,
    val dateKey: String,
    val plannedMinutes: Int,
    val actualMinutes: Int,
    val status: SessionStatus,
    val notes: String,
    val alreadyReviewed: Boolean
)

data class FullProgressAnalytics(
    val daily: DailyAnalyticsData = DailyAnalyticsData(),
    val weekly: WeeklyAnalyticsData = WeeklyAnalyticsData(),
    val subjects: List<SubjectAnalyticsRow> = emptyList(),
    val learning: LearningAnalyticsData = LearningAnalyticsData(),
    val autopsyCandidates: List<AutopsyCandidateSession> = emptyList()
)

class AnalyticsRepository(
    private val studyDao: StudyDao,
    private val sessionDao: SessionDao,
    private val trackingDao: TrackingDao
) {

    fun observeFullAnalytics(): Flow<FullProgressAnalytics> {
        return combine(
            studyDao.observeSubjects(),
            studyDao.observeTopics(),
            sessionDao.observeAllSessions(),
            trackingDao.observeAllRevisions(),
            trackingDao.observeFocusHistory(200)
        ) { subjects, topics, sessions, revisions, focusHistory ->
            val todayKey = DateTimeUtils.todayDateKey()
            val todayLocal = DateTimeUtils.parseDateKey(todayKey)
            val sessionsByDate = sessions.groupBy { it.dateKey }

            // 1. Daily Analytics
            val todaySessions = sessionsByDate[todayKey].orEmpty()
            val plannedToday = todaySessions
                .filter { it.status != SessionStatus.SKIPPED }
                .sumOf { it.plannedDurationMinutes }
            val actualToday = todaySessions.sumOf { it.actualDurationMinutes }
            val completionPctToday = if (plannedToday > 0) {
                ((actualToday.toFloat() / plannedToday.toFloat()) * 100f).toInt().coerceIn(0, 100)
            } else 0
            val missedToday = todaySessions.count { it.status == SessionStatus.MISSED }
            val focusMinutesToday = focusHistory
                .filter { RevisionEngine.dateKeyFromMillis(it.createdAt) == todayKey }
                .sumOf { (it.activeDurationSeconds / 60L).toInt() }

            val dailyData = DailyAnalyticsData(
                plannedMinutes = plannedToday,
                actualMinutes = actualToday,
                completionPercent = completionPctToday,
                missedSessions = missedToday,
                focusMinutes = focusMinutesToday
            )

            // 2. Weekly Analytics (last 7 days inclusive)
            val last7Dates = (6L downTo 0L).map { todayLocal.minusDays(it) }
            val last7Keys = last7Dates.map { DateTimeUtils.dateKeyFor(it) }.toSet()
            val dailyBars = last7Dates.map { date ->
                val key = DateTimeUtils.dateKeyFor(date)
                val dayList = sessionsByDate[key].orEmpty()
                DailyStudyBar(
                    dateKey = key,
                    shortDayLabel = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3),
                    plannedMinutes = dayList.filter { it.status != SessionStatus.SKIPPED }.sumOf { it.plannedDurationMinutes },
                    actualMinutes = dayList.sumOf { it.actualDurationMinutes }
                )
            }
            val weekSessions = sessions.filter { it.dateKey in last7Keys }
            val weeklyData = WeeklyAnalyticsData(
                totalStudyMinutes = dailyBars.sumOf { it.actualMinutes },
                activeDaysCount = dailyBars.count { it.actualMinutes > 0 },
                completedSessions = weekSessions.count { it.status == SessionStatus.COMPLETED },
                missedSessions = weekSessions.count { it.status == SessionStatus.MISSED },
                dailyBars = dailyBars
            )

            // 3. Subject Analytics
            val subjectRows = subjects.map { sub ->
                val subTopics = topics.filter { it.subjectId == sub.id }
                val subSessionMins = sessions.filter { it.subjectId == sub.id }.sumOf { it.actualDurationMinutes }
                val subTopicMins = subTopics.sumOf { it.totalTimeSpentMinutes }
                val avgRecall = if (subTopics.isNotEmpty()) {
                    subTopics.map { it.recallScore }.average().toInt()
                } else 0

                val subCompletedRevs = revisions.filter { it.subjectId == sub.id && it.isCompleted }
                val strongRevs = subCompletedRevs.count {
                    it.recallRating == RecallRating.GOOD_RECALL || it.recallRating == RecallRating.PERFECT_RECALL
                }
                val revEfficiency = if (subCompletedRevs.isNotEmpty()) {
                    ((strongRevs.toFloat() / subCompletedRevs.size.toFloat()) * 100f).toInt()
                } else 0

                SubjectAnalyticsRow(
                    subjectId = sub.id,
                    subjectName = sub.name,
                    colorHex = sub.colorHex,
                    studyMinutes = subSessionMins + subTopicMins,
                    completedTopics = subTopics.count { it.isCompleted },
                    totalTopics = subTopics.size,
                    weaknessPercent = sub.personalWeakness,
                    averageRecallPercent = avgRecall,
                    revisionEfficiencyPercent = revEfficiency
                )
            }

            // 4. Learning Analytics (4 Dimensions + Mastery Breakdown)
            val masteryLevels = topics.map {
                StudyMasteryEngine.evaluateTopicMastery(
                    understanding = it.understandingScore,
                    recall = it.recallScore,
                    practice = it.practiceScore,
                    retention = it.retentionScore
                ).level
            }
            val learningData = LearningAnalyticsData(
                averageUnderstanding = if (topics.isNotEmpty()) topics.map { it.understandingScore }.average().toInt() else 0,
                averageRecall = if (topics.isNotEmpty()) topics.map { it.recallScore }.average().toInt() else 0,
                averagePractice = if (topics.isNotEmpty()) topics.map { it.practiceScore }.average().toInt() else 0,
                averageRetention = if (topics.isNotEmpty()) topics.map { it.retentionScore }.average().toInt() else 0,
                masteredTopics = masteryLevels.count { it == TopicMasteryLevel.MASTERED },
                strongTopics = masteryLevels.count { it == TopicMasteryLevel.STRONG },
                learningTopics = masteryLevels.count { it == TopicMasteryLevel.LEARNING },
                weakTopics = masteryLevels.count { it == TopicMasteryLevel.WEAK },
                notStartedTopics = masteryLevels.count { it == TopicMasteryLevel.NOT_STARTED },
                totalTopics = topics.size
            )

            // 5. Session Autopsy Candidates (Missed or Partially Completed)
            val autopsyList = sessions
                .filter { it.status == SessionStatus.MISSED || it.status == SessionStatus.PARTIALLY_COMPLETED }
                .sortedByDescending { it.plannedStartMillis }
                .take(10)
                .map { s ->
                    AutopsyCandidateSession(
                        id = s.id,
                        title = s.title,
                        dateKey = s.dateKey,
                        plannedMinutes = s.plannedDurationMinutes,
                        actualMinutes = s.actualDurationMinutes,
                        status = s.status,
                        notes = s.notes,
                        alreadyReviewed = s.notes.contains("[Autopsy]")
                    )
                }

            FullProgressAnalytics(
                daily = dailyData,
                weekly = weeklyData,
                subjects = subjectRows,
                learning = learningData,
                autopsyCandidates = autopsyList
            )
        }
    }

    suspend fun recordSessionAutopsy(
        sessionId: Long,
        factors: List<SessionAutopsyFactor>,
        customNote: String
    ) {
        val existing = sessionDao.getSessionById(sessionId) ?: return
        val autopsyText = IntelligenceCoachEngine.buildAutopsyNote(factors, customNote)
        val mergedNotes = if (existing.notes.isBlank()) autopsyText else "${existing.notes}\n$autopsyText"
        sessionDao.updateSession(
            existing.copy(
                notes = mergedNotes,
                updatedAt = System.currentTimeMillis()
            )
        )
    }
}

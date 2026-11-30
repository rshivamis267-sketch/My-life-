package com.mylife.ai.data.repository

import com.mylife.ai.data.database.dao.SessionDao
import com.mylife.ai.data.database.dao.SettingsDao
import com.mylife.ai.data.database.dao.StudyDao
import com.mylife.ai.data.database.dao.TrackingDao
import com.mylife.ai.data.database.entity.StudySessionEntity
import com.mylife.ai.data.database.entity.SubjectEntity
import com.mylife.ai.data.database.entity.UserSettingsEntity
import com.mylife.ai.domain.model.HomeOverview
import com.mylife.ai.domain.model.ProgressOverview
import com.mylife.ai.utils.DateTimeUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class MyLifeRepository(
    private val studyDao: StudyDao,
    private val sessionDao: SessionDao,
    private val trackingDao: TrackingDao,
    private val settingsDao: SettingsDao
) {

    fun observeHomeOverview(
        dateKey: String = DateTimeUtils.todayDateKey(),
        endOfTodayMillis: Long = DateTimeUtils.endOfTodayMillis()
    ): Flow<HomeOverview> {
        val sessionFlow = combine(
            sessionDao.observePlannedMinutesForDate(dateKey),
            sessionDao.observeActualMinutesForDate(dateKey),
            sessionDao.observeCompletedSessionCountForDate(dateKey),
            sessionDao.observePendingSessionCountForDate(dateKey),
            sessionDao.observeNextSessionForDate(dateKey)
        ) { planned, actual, completed, pending, nextSession ->
            SessionSummary(planned, actual, completed, pending, nextSession)
        }

        return combine(
            sessionFlow,
            trackingDao.observeDueRevisionCount(endOfTodayMillis),
            trackingDao.observeActiveFocusSession(),
            studyDao.observeSubjectCount(),
            studyDao.observeTopicCount()
        ) { summary, dueRevisions, activeFocus, subjects, topics ->
            HomeOverview(
                plannedMinutesToday = summary.plannedMinutes,
                actualMinutesToday = summary.actualMinutes,
                completedSessionsToday = summary.completedCount,
                pendingSessionsToday = summary.pendingCount,
                dueRevisionsCount = dueRevisions,
                activeFocusTitle = activeFocus?.title,
                upcomingSessionTitle = summary.nextSession?.title,
                upcomingSessionTime = summary.nextSession?.let {
                    DateTimeUtils.formatMillisAsTime(it.plannedStartMillis)
                },
                totalSubjects = subjects,
                totalTopics = topics
            )
        }
    }

    fun observeProgressOverview(
        weekStartKey: String = DateTimeUtils.dateKeyDaysAgo(6)
    ): Flow<ProgressOverview> {
        val sessionMetrics = combine(
            sessionDao.observeActiveDaysSince(weekStartKey),
            sessionDao.observeActualMinutesSince(weekStartKey),
            sessionDao.observeTotalCompletedSessions()
        ) { activeDays, weeklyMinutes, totalCompleted ->
            Triple(activeDays, weeklyMinutes, totalCompleted)
        }

        val studyMetrics = combine(
            studyDao.observeSubjectCount(),
            studyDao.observeTopicCount(),
            studyDao.observeCompletedTopicCount()
        ) { subjects, topics, completedTopics ->
            Triple(subjects, topics, completedTopics)
        }

        return combine(
            sessionMetrics,
            studyMetrics,
            trackingDao.observeTotalRevisionCount(),
            trackingDao.observeCompletedRevisionCount()
        ) { sessions, study, totalRevisions, completedRevisions ->
            ProgressOverview(
                activeStudyDaysLast7 = sessions.first,
                weeklyActualMinutes = sessions.second,
                totalCompletedSessions = sessions.third,
                totalRevisions = totalRevisions,
                completedRevisions = completedRevisions,
                totalSubjects = study.first,
                totalTopics = study.second,
                completedTopics = study.third
            )
        }
    }

    fun observeSubjects(): Flow<List<SubjectEntity>> = studyDao.observeSubjects()

    fun observeSessionsForDate(dateKey: String = DateTimeUtils.todayDateKey()): Flow<List<StudySessionEntity>> =
        sessionDao.observeSessionsForDate(dateKey)

    fun observeSettings(): Flow<UserSettingsEntity> =
        settingsDao.observeSettings().map { it ?: UserSettingsEntity() }

    suspend fun ensureDefaultSettings() {
        if (settingsDao.getSettingsOnce() == null) {
            settingsDao.upsertSettings(UserSettingsEntity())
        }
    }

    suspend fun saveSettings(settings: UserSettingsEntity) {
        settingsDao.upsertSettings(
            settings.copy(
                id = 1,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    private data class SessionSummary(
        val plannedMinutes: Int,
        val actualMinutes: Int,
        val completedCount: Int,
        val pendingCount: Int,
        val nextSession: StudySessionEntity?
    )
}

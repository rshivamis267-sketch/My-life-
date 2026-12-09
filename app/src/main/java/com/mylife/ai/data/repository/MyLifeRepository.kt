package com.mylife.ai.data.repository

import com.mylife.ai.data.database.dao.SessionDao
import com.mylife.ai.data.database.dao.SettingsDao
import com.mylife.ai.data.database.dao.StudyDao
import com.mylife.ai.data.database.dao.TrackingDao
import com.mylife.ai.data.database.entity.ChapterEntity
import com.mylife.ai.data.database.entity.FocusSessionEntity
import com.mylife.ai.data.database.entity.RevisionTaskEntity
import com.mylife.ai.data.database.entity.StudyPartEntity
import com.mylife.ai.data.database.entity.StudySessionEntity
import com.mylife.ai.data.database.entity.SubjectEntity
import com.mylife.ai.data.database.entity.TopicEntity
import com.mylife.ai.data.database.entity.UserSettingsEntity
import com.mylife.ai.domain.model.ActiveFocusSummary
import com.mylife.ai.domain.model.ElasticityType
import com.mylife.ai.domain.model.EnrichedRevisionItem
import com.mylife.ai.domain.model.EnrichedSessionItem
import com.mylife.ai.domain.model.FocusState
import com.mylife.ai.domain.model.HomeDashboardData
import com.mylife.ai.domain.model.HomeOverview
import com.mylife.ai.domain.model.ProgressOverview
import com.mylife.ai.domain.model.RecallRating
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.domain.model.TaskType
import com.mylife.ai.domain.usecase.HomeDashboardEngine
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

    fun observeHomeDashboardData(
        dateKey: String = DateTimeUtils.todayDateKey()
    ): Flow<HomeDashboardData> {
        val academicFlow = combine(
            studyDao.observeSubjects(),
            studyDao.observeChapters(),
            studyDao.observeTopics()
        ) { subjects, chapters, topics ->
            Triple(subjects, chapters, topics)
        }

        val trackingFlow = combine(
            sessionDao.observeSessionsForDate(dateKey),
            trackingDao.observePendingRevisions(),
            trackingDao.observeActiveFocusSession(),
            observeSettings()
        ) { sessions, revisions, focus, settings ->
            TrackingSnapshot(sessions, revisions, focus, settings)
        }

        return combine(academicFlow, trackingFlow) { academic, tracking ->
            val subjects = academic.first
            val chapters = academic.second
            val topics = academic.third

            val subjectsById = subjects.associateBy { it.id }
            val chaptersById = chapters.associateBy { it.id }
            val topicsById = topics.associateBy { it.id }

            val startOfToday = DateTimeUtils.startOfTodayMillis()
            val endOfToday = DateTimeUtils.endOfTodayMillis()
            val endOfWeek = DateTimeUtils.endOfWeekMillis()

            val enrichedSessions = tracking.sessions.map { session ->
                EnrichedSessionItem(
                    id = session.id,
                    title = session.title,
                    subjectName = session.subjectId?.let { subjectsById[it]?.name },
                    chapterName = session.chapterId?.let { chaptersById[it]?.name },
                    topicTitle = session.topicId?.let { topicsById[it]?.title },
                    taskType = session.taskType,
                    elasticityType = session.elasticityType,
                    priorityScore = session.priorityScore,
                    plannedStartMillis = session.plannedStartMillis,
                    plannedEndMillis = session.plannedEndMillis,
                    plannedDurationMinutes = session.plannedDurationMinutes,
                    actualStartMillis = session.actualStartMillis,
                    actualEndMillis = session.actualEndMillis,
                    actualDurationMinutes = session.actualDurationMinutes,
                    actualDurationSeconds = if (session.actualDurationSeconds > 0L) {
                        session.actualDurationSeconds
                    } else {
                        session.actualDurationMinutes * 60L
                    },
                    status = session.status,
                    notes = session.notes
                )
            }

            val enrichedRevisions = tracking.revisions.map { rev ->
                EnrichedRevisionItem(
                    id = rev.id,
                    topicId = rev.topicId,
                    topicTitle = topicsById[rev.topicId]?.title ?: "Topic #${rev.topicId}",
                    subjectName = subjectsById[rev.subjectId]?.name ?: "General",
                    dueAtMillis = rev.dueAtMillis,
                    isOverdue = rev.dueAtMillis < startOfToday,
                    isDueToday = rev.dueAtMillis in startOfToday..endOfToday,
                    urgencyScore = rev.urgencyScore,
                    revisionStep = rev.revisionStep
                )
            }

            val progress = HomeDashboardEngine.computeDailyProgress(
                todaySessions = tracking.sessions,
                dailyGoalMinutes = tracking.settings.dailyStudyGoalMinutes
            )

            val revisionAlert = HomeDashboardEngine.computeRevisionAlertSummary(
                pendingRevisions = tracking.revisions,
                startOfTodayMillis = startOfToday,
                endOfTodayMillis = endOfToday,
                endOfWeekMillis = endOfWeek
            )

            val nextBestAction = HomeDashboardEngine.buildNextBestAction(
                todaySessions = tracking.sessions,
                subjectsById = subjectsById,
                topicsById = topicsById,
                pendingRevisions = tracking.revisions,
                endOfTodayMillis = endOfToday
            )

            val insights = HomeDashboardEngine.buildDailyInsights(
                todaySessions = tracking.sessions,
                revisionAlert = revisionAlert,
                progress = progress
            )

            val activeSession = enrichedSessions.firstOrNull {
                it.status == SessionStatus.RUNNING || it.status == SessionStatus.PAUSED
            }

            val nextSession = enrichedSessions.firstOrNull {
                it.status == SessionStatus.READY ||
                    it.status == SessionStatus.UPCOMING ||
                    it.status == SessionStatus.RESCHEDULED
            }

            val activeFocusSummary = tracking.activeFocus?.let { focus ->
                ActiveFocusSummary(
                    id = focus.id,
                    title = focus.title,
                    objective = focus.objective,
                    plannedDurationSeconds = focus.plannedDurationSeconds,
                    activeDurationSeconds = focus.activeDurationSeconds,
                    startedAtMillis = focus.startedAtMillis,
                    status = focus.status
                )
            }

            HomeDashboardData(
                progress = progress,
                activeSession = activeSession,
                nextSession = nextSession,
                todaySessions = enrichedSessions,
                nextBestAction = nextBestAction,
                revisionAlert = revisionAlert,
                pendingRevisions = enrichedRevisions,
                activeFocus = activeFocusSummary,
                dailyInsights = insights,
                subjectNames = subjects.map { it.name },
                hasAnyStudyData = subjects.isNotEmpty() || topics.isNotEmpty() || tracking.sessions.isNotEmpty()
            )
        }
    }

    fun observeActiveFocusSession(): Flow<FocusSessionEntity?> = trackingDao.observeActiveFocusSession()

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

    suspend fun addQuickStudySession(
        title: String,
        subjectName: String,
        startMillis: Long,
        durationMinutes: Int,
        priorityScore: Int,
        taskType: TaskType = TaskType.STUDY,
        elasticityType: ElasticityType = ElasticityType.FLEXIBLE
    ): Long {
        val cleanTitle = title.trim()
        val cleanDuration = durationMinutes.coerceIn(5, 480)
        val now = System.currentTimeMillis()
        val subjectId = if (subjectName.isNotBlank()) {
            getOrCreateSubjectId(subjectName.trim())
        } else {
            null
        }

        val session = StudySessionEntity(
            title = cleanTitle,
            dateKey = DateTimeUtils.todayDateKey(),
            taskType = taskType,
            elasticityType = elasticityType,
            priorityScore = priorityScore.coerceIn(1, 100),
            subjectId = subjectId,
            plannedStartMillis = startMillis,
            plannedEndMillis = startMillis + (cleanDuration * 60_000L),
            plannedDurationMinutes = cleanDuration,
            status = if (startMillis <= now) SessionStatus.READY else SessionStatus.UPCOMING,
            createdAt = now,
            updatedAt = now
        )
        return sessionDao.insertSession(session)
    }

    suspend fun addQuickTopic(
        subjectName: String,
        chapterName: String,
        topicTitle: String,
        revisionDueOffsetDays: Int? = 0
    ): Long {
        val now = System.currentTimeMillis()
        val subjectId = getOrCreateSubjectId(subjectName.trim().ifBlank { "General Study" })
        val existingChapter = studyDao.findFirstChapterForSubject(subjectId)
        val chapterId = if (chapterName.isBlank() && existingChapter != null) {
            existingChapter.id
        } else {
            studyDao.insertChapter(
                ChapterEntity(
                    subjectId = subjectId,
                    name = chapterName.trim().ifBlank { "Unit 1" },
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        val existingPart = studyDao.findFirstPartForChapter(chapterId)
        val partId = existingPart?.id ?: studyDao.insertStudyPart(
            StudyPartEntity(
                chapterId = chapterId,
                name = "Core Concepts",
                createdAt = now,
                updatedAt = now
            )
        )

        val dueMillis = revisionDueOffsetDays?.let { offsetDays ->
            now + (offsetDays.coerceAtLeast(0) * 86_400_000L)
        }

        val topicId = studyDao.insertTopic(
            TopicEntity(
                partId = partId,
                chapterId = chapterId,
                subjectId = subjectId,
                title = topicTitle.trim(),
                nextRevisionAt = dueMillis,
                createdAt = now,
                updatedAt = now
            )
        )

        if (dueMillis != null) {
            trackingDao.insertRevisionTask(
                RevisionTaskEntity(
                    topicId = topicId,
                    subjectId = subjectId,
                    revisionStep = 1,
                    dueAtMillis = dueMillis,
                    urgencyScore = if (revisionDueOffsetDays == 0) 80 else 60,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        return topicId
    }

    suspend fun startSession(sessionId: Long) {
        val session = sessionDao.getSessionById(sessionId) ?: return
        val now = System.currentTimeMillis()
        sessionDao.updateSession(
            session.copy(
                actualStartMillis = now,
                status = SessionStatus.RUNNING,
                updatedAt = now
            )
        )
    }

    suspend fun pauseSession(sessionId: Long) {
        val session = sessionDao.getSessionById(sessionId) ?: return
        if (session.status != SessionStatus.RUNNING) return
        val now = System.currentTimeMillis()
        val elapsedDeltaSec = session.actualStartMillis?.let { start ->
            ((now - start).coerceAtLeast(0L)) / 1000L
        } ?: 0L
        val baseSec = if (session.actualDurationSeconds > 0L) {
            session.actualDurationSeconds
        } else {
            session.actualDurationMinutes * 60L
        }
        val totalSec = baseSec + elapsedDeltaSec
        sessionDao.updateSession(
            session.copy(
                actualDurationSeconds = totalSec,
                actualDurationMinutes = (totalSec / 60L).toInt(),
                actualStartMillis = null,
                status = SessionStatus.PAUSED,
                updatedAt = now
            )
        )
    }

    suspend fun resumeSession(sessionId: Long) {
        val session = sessionDao.getSessionById(sessionId) ?: return
        val now = System.currentTimeMillis()
        sessionDao.updateSession(
            session.copy(
                actualStartMillis = now,
                status = SessionStatus.RUNNING,
                updatedAt = now
            )
        )
    }

    suspend fun completeSession(sessionId: Long, partialMinutes: Int? = null) {
        val session = sessionDao.getSessionById(sessionId) ?: return
        val now = System.currentTimeMillis()
        val runningBonusSec = if (session.status == SessionStatus.RUNNING && session.actualStartMillis != null) {
            ((now - session.actualStartMillis).coerceAtLeast(0L)) / 1000L
        } else {
            0L
        }
        val baseSec = if (session.actualDurationSeconds > 0L) {
            session.actualDurationSeconds
        } else {
            session.actualDurationMinutes * 60L
        }

        val totalSec = if (partialMinutes != null) {
            partialMinutes.coerceAtLeast(0) * 60L
        } else {
            val measured = baseSec + runningBonusSec
            if (measured > 0L) measured else session.plannedDurationMinutes * 60L
        }

        val recordedMinutes = ((totalSec + 30L) / 60L).toInt().coerceAtLeast(if (totalSec > 0L) 1 else 0)

        val finalStatus = if (partialMinutes != null) {
            SessionStatus.PARTIALLY_COMPLETED
        } else {
            SessionStatus.COMPLETED
        }

        sessionDao.updateSession(
            session.copy(
                actualEndMillis = now,
                actualStartMillis = null,
                actualDurationSeconds = totalSec,
                actualDurationMinutes = recordedMinutes,
                status = finalStatus,
                updatedAt = now
            )
        )
    }

    suspend fun rescheduleSession(sessionId: Long, shiftMinutes: Int) {
        val session = sessionDao.getSessionById(sessionId) ?: return
        val shiftMillis = shiftMinutes * 60_000L
        val now = System.currentTimeMillis()
        sessionDao.updateSession(
            session.copy(
                plannedStartMillis = session.plannedStartMillis + shiftMillis,
                plannedEndMillis = session.plannedEndMillis + shiftMillis,
                status = SessionStatus.RESCHEDULED,
                updatedAt = now
            )
        )
    }

    suspend fun skipSession(sessionId: Long) {
        val session = sessionDao.getSessionById(sessionId) ?: return
        sessionDao.updateSession(
            session.copy(
                status = SessionStatus.SKIPPED,
                actualStartMillis = null,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteSession(sessionId: Long) {
        val session = sessionDao.getSessionById(sessionId) ?: return
        sessionDao.deleteSession(session)
    }

    suspend fun completeRevision(revisionId: Long) {
        val revision = trackingDao.getRevisionById(revisionId) ?: return
        val now = System.currentTimeMillis()
        trackingDao.updateRevisionTask(
            revision.copy(
                isCompleted = true,
                completedAtMillis = now,
                recallRating = RecallRating.GOOD_RECALL,
                updatedAt = now
            )
        )
    }

    suspend fun startQuickFocus(
        title: String,
        objective: String = "Deep uninterrupted study",
        durationMinutes: Int,
        studySessionId: Long? = null,
        subjectId: Long? = null,
        topicId: Long? = null
    ) {
        val existing = trackingDao.getActiveFocusSessionOnce()
        val now = System.currentTimeMillis()
        if (existing != null) {
            val addedActive = if (existing.status == FocusState.ACTIVE) {
                ((now - existing.startedAtMillis).coerceAtLeast(0L)) / 1000L
            } else {
                0L
            }
            trackingDao.updateFocusSession(
                existing.copy(
                    endedAtMillis = now,
                    activeDurationSeconds = existing.activeDurationSeconds + addedActive,
                    status = FocusState.EXITED_EARLY,
                    exitReason = "Replaced by new focus session",
                    updatedAt = now
                )
            )
        }

        trackingDao.insertFocusSession(
            FocusSessionEntity(
                studySessionId = studySessionId,
                subjectId = subjectId,
                topicId = topicId,
                title = title.trim().ifBlank { "Focused Study Session" },
                objective = objective.trim().ifBlank { "Deep uninterrupted study" },
                plannedDurationSeconds = durationMinutes.coerceIn(5, 360) * 60L,
                startedAtMillis = now,
                status = FocusState.ACTIVE,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun pauseActiveFocus() {
        val active = trackingDao.getActiveFocusSessionOnce() ?: return
        if (active.status != FocusState.ACTIVE) return
        val now = System.currentTimeMillis()
        val deltaSec = ((now - active.startedAtMillis).coerceAtLeast(0L)) / 1000L
        trackingDao.updateFocusSession(
            active.copy(
                activeDurationSeconds = active.activeDurationSeconds + deltaSec,
                startedAtMillis = now,
                status = FocusState.PAUSED,
                updatedAt = now
            )
        )
    }

    suspend fun resumeActiveFocus() {
        val active = trackingDao.getActiveFocusSessionOnce() ?: return
        if (active.status != FocusState.PAUSED) return
        val now = System.currentTimeMillis()
        val pausedDeltaSec = ((now - active.startedAtMillis).coerceAtLeast(0L)) / 1000L
        trackingDao.updateFocusSession(
            active.copy(
                pausedDurationSeconds = active.pausedDurationSeconds + pausedDeltaSec,
                startedAtMillis = now,
                status = FocusState.ACTIVE,
                updatedAt = now
            )
        )
    }

    suspend fun endActiveFocus(completed: Boolean, reason: String = "User ended session") {
        val active = trackingDao.getActiveFocusSessionOnce() ?: return
        val now = System.currentTimeMillis()
        val activeBonus = if (active.status == FocusState.ACTIVE) {
            ((now - active.startedAtMillis).coerceAtLeast(0L)) / 1000L
        } else {
            0L
        }
        val pausedBonus = if (active.status == FocusState.PAUSED) {
            ((now - active.startedAtMillis).coerceAtLeast(0L)) / 1000L
        } else {
            0L
        }
        trackingDao.updateFocusSession(
            active.copy(
                endedAtMillis = now,
                activeDurationSeconds = active.activeDurationSeconds + activeBonus,
                pausedDurationSeconds = active.pausedDurationSeconds + pausedBonus,
                status = if (completed) FocusState.COMPLETED else FocusState.EXITED_EARLY,
                exitReason = reason,
                updatedAt = now
            )
        )
    }

    suspend fun rescueMissedSessionsToday(): Int {
        val todayKey = DateTimeUtils.todayDateKey()
        val now = System.currentTimeMillis()
        val sessions = sessionDao.getSessionsForDateOnce(todayKey)

        val overdueFlexible = sessions.filter { session ->
            val isMissedOrOverdue = session.status == SessionStatus.MISSED ||
                ((session.status == SessionStatus.UPCOMING || session.status == SessionStatus.READY) &&
                    session.plannedEndMillis < now)
            isMissedOrOverdue && session.elasticityType != ElasticityType.FIXED
        }

        if (overdueFlexible.isEmpty()) return 0

        var cursorMillis = now + 10 * 60_000L
        overdueFlexible.forEach { session ->
            val durationMillis = session.plannedDurationMinutes.coerceAtLeast(15) * 60_000L
            sessionDao.updateSession(
                session.copy(
                    plannedStartMillis = cursorMillis,
                    plannedEndMillis = cursorMillis + durationMillis,
                    status = SessionStatus.RESCHEDULED,
                    updatedAt = now
                )
            )
            cursorMillis += durationMillis + 10 * 60_000L
        }
        return overdueFlexible.size
    }

    private suspend fun getOrCreateSubjectId(subjectName: String): Long {
        val existing = studyDao.findSubjectByName(subjectName)
        if (existing != null) return existing.id
        val now = System.currentTimeMillis()
        return studyDao.insertSubject(
            SubjectEntity(
                name = subjectName,
                createdAt = now,
                updatedAt = now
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

    private data class TrackingSnapshot(
        val sessions: List<StudySessionEntity>,
        val revisions: List<RevisionTaskEntity>,
        val activeFocus: FocusSessionEntity?,
        val settings: UserSettingsEntity
    )
}

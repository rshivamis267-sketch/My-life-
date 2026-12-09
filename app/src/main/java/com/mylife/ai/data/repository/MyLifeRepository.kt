package com.mylife.ai.data.repository

import com.mylife.ai.data.database.dao.SessionDao
import com.mylife.ai.data.database.dao.SettingsDao
import com.mylife.ai.data.database.dao.StudyDao
import com.mylife.ai.data.database.dao.TrackingDao
import com.mylife.ai.data.database.entity.ChapterEntity
import com.mylife.ai.data.database.entity.FocusSessionEntity
import com.mylife.ai.data.database.entity.MistakeLogEntity
import com.mylife.ai.data.database.entity.RevisionTaskEntity
import com.mylife.ai.data.database.entity.StudyNoteEntity
import com.mylife.ai.data.database.entity.StudyPartEntity
import com.mylife.ai.data.database.entity.StudySessionEntity
import com.mylife.ai.data.database.entity.SubjectEntity
import com.mylife.ai.data.database.entity.SubTaskEntity
import com.mylife.ai.data.database.entity.TopicEntity
import com.mylife.ai.data.database.entity.UserSettingsEntity
import com.mylife.ai.domain.model.ActiveFocusSummary
import com.mylife.ai.domain.model.ChapterStatsItem
import com.mylife.ai.domain.model.ConflictSeverity
import com.mylife.ai.domain.model.ElasticityType
import com.mylife.ai.domain.model.EnrichedRevisionItem
import com.mylife.ai.domain.model.EnrichedSessionItem
import com.mylife.ai.domain.model.FocusState
import com.mylife.ai.domain.model.HomeDashboardData
import com.mylife.ai.domain.model.HomeOverview
import com.mylife.ai.domain.model.MistakeLogItem
import com.mylife.ai.domain.model.MistakeType
import com.mylife.ai.domain.model.NoteCategory
import com.mylife.ai.domain.model.PartStatsItem
import com.mylife.ai.domain.model.ProgressOverview
import com.mylife.ai.domain.model.RecallRating
import com.mylife.ai.domain.model.ScheduleConflict
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.domain.model.StudyNoteItem
import com.mylife.ai.domain.model.StudyVaultData
import com.mylife.ai.domain.model.SubTaskDraft
import com.mylife.ai.domain.model.SubTaskItemModel
import com.mylife.ai.domain.model.SubjectStatsItem
import com.mylife.ai.domain.model.TaskType
import com.mylife.ai.domain.model.TimetableSessionModel
import com.mylife.ai.domain.model.TopicItemModel
import com.mylife.ai.domain.model.TopicRevisionHistoryItem
import com.mylife.ai.domain.usecase.HomeDashboardEngine
import com.mylife.ai.domain.usecase.StudyMasteryEngine
import com.mylife.ai.domain.usecase.TimetableConflictEngine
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

    // --- PHASE 4: ADVANCED TIMETABLE & HYBRID MODE ---

    fun observeAllTimetableSessions(): Flow<List<TimetableSessionModel>> {
        return combine(
            sessionDao.observeAllSessions(),
            sessionDao.observeAllSubTasks(),
            studyDao.observeSubjects(),
            studyDao.observeChapters(),
            studyDao.observeTopics()
        ) { sessions, allSubTasks, subjects, chapters, topics ->
            val subjectsById = subjects.associateBy { it.id }
            val chaptersById = chapters.associateBy { it.id }
            val topicsById = topics.associateBy { it.id }
            val subTasksBySession = allSubTasks.groupBy { it.sessionId }

            sessions.map { session ->
                val enriched = EnrichedSessionItem(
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
                val subTaskModels = subTasksBySession[session.id].orEmpty().map { sub ->
                    SubTaskItemModel(
                        id = sub.id,
                        sessionId = sub.sessionId,
                        title = sub.title,
                        plannedStartMillis = sub.plannedStartMillis,
                        plannedEndMillis = sub.plannedEndMillis,
                        actualStartMillis = sub.actualStartMillis,
                        actualEndMillis = sub.actualEndMillis,
                        status = sub.status,
                        note = sub.note,
                        orderIndex = sub.orderIndex
                    )
                }
                TimetableSessionModel(
                    session = enriched,
                    dateKey = session.dateKey,
                    isHybridMode = session.isHybridMode || subTaskModels.isNotEmpty(),
                    subTasks = subTaskModels,
                    startDelayMinutes = TimetableConflictEngine.computeStartDelayMinutes(
                        session.plannedStartMillis,
                        session.actualStartMillis
                    ),
                    finishVarianceMinutes = TimetableConflictEngine.computeFinishVarianceMinutes(
                        session.plannedEndMillis,
                        session.actualEndMillis
                    )
                )
            }
        }
    }

    suspend fun checkSessionConflicts(
        dateKey: String,
        startMillis: Long,
        durationMinutes: Int,
        taskType: TaskType,
        ignoreSessionId: Long? = null
    ): Pair<List<ScheduleConflict>, Long> {
        val existingOnDay = sessionDao.getSessionsForDateOnce(dateKey)
        val settings = settingsDao.getSettingsOnce() ?: UserSettingsEntity()
        val endMillis = startMillis + (durationMinutes.coerceIn(5, 480) * 60_000L)

        val conflicts = TimetableConflictEngine.detectConflicts(
            candidateStartMillis = startMillis,
            candidateEndMillis = endMillis,
            taskType = taskType,
            existingSessionsOnDay = existingOnDay,
            ignoreSessionId = ignoreSessionId,
            wakeUpTime = settings.wakeUpTime,
            sleepTime = settings.sleepTime
        )
        val suggestedStart = TimetableConflictEngine.findNextFreeSlotMillis(
            desiredStartMillis = startMillis,
            durationMinutes = durationMinutes,
            existingSessionsOnDay = existingOnDay,
            ignoreSessionId = ignoreSessionId,
            bufferMinutes = 5
        )
        return conflicts to suggestedStart
    }

    suspend fun saveTimetableSession(
        id: Long? = null,
        title: String,
        dateKey: String,
        subjectName: String,
        taskType: TaskType,
        elasticityType: ElasticityType,
        priorityScore: Int,
        startMillis: Long,
        durationMinutes: Int,
        isHybridMode: Boolean,
        subTaskDrafts: List<SubTaskDraft>,
        notes: String
    ): Long {
        val cleanTitle = title.trim()
        val cleanDuration = durationMinutes.coerceIn(5, 480)
        val endMillis = startMillis + (cleanDuration * 60_000L)
        val now = System.currentTimeMillis()
        val subjectId = if (subjectName.isNotBlank()) getOrCreateSubjectId(subjectName.trim()) else null

        val sessionId = if (id == null) {
            sessionDao.insertSession(
                StudySessionEntity(
                    title = cleanTitle,
                    dateKey = dateKey,
                    taskType = taskType,
                    elasticityType = elasticityType,
                    priorityScore = priorityScore.coerceIn(1, 100),
                    subjectId = subjectId,
                    plannedStartMillis = startMillis,
                    plannedEndMillis = endMillis,
                    plannedDurationMinutes = cleanDuration,
                    status = if (startMillis <= now && dateKey == DateTimeUtils.todayDateKey()) {
                        SessionStatus.READY
                    } else {
                        SessionStatus.UPCOMING
                    },
                    isHybridMode = isHybridMode || subTaskDrafts.isNotEmpty(),
                    notes = notes.trim(),
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else {
            val existing = sessionDao.getSessionById(id)
            if (existing != null) {
                sessionDao.updateSession(
                    existing.copy(
                        title = cleanTitle,
                        dateKey = dateKey,
                        taskType = taskType,
                        elasticityType = elasticityType,
                        priorityScore = priorityScore.coerceIn(1, 100),
                        subjectId = subjectId,
                        plannedStartMillis = startMillis,
                        plannedEndMillis = endMillis,
                        plannedDurationMinutes = cleanDuration,
                        isHybridMode = isHybridMode || subTaskDrafts.isNotEmpty(),
                        notes = notes.trim(),
                        updatedAt = now
                    )
                )
            }
            id
        }

        if (isHybridMode && subTaskDrafts.isNotEmpty()) {
            sessionDao.deleteSubTasksForSession(sessionId)
            var cursor = startMillis
            subTaskDrafts.forEachIndexed { index, draft ->
                val subDurationMillis = draft.durationMinutes.coerceIn(1, 240) * 60_000L
                sessionDao.insertSubTask(
                    SubTaskEntity(
                        sessionId = sessionId,
                        title = draft.title.trim(),
                        plannedStartMillis = cursor,
                        plannedEndMillis = cursor + subDurationMillis,
                        status = SessionStatus.UPCOMING,
                        note = draft.note.trim(),
                        orderIndex = index,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                cursor += subDurationMillis
            }
        } else if (!isHybridMode && id != null) {
            sessionDao.deleteSubTasksForSession(sessionId)
        }

        return sessionId
    }

    suspend fun addSubTaskToSession(
        sessionId: Long,
        title: String,
        durationMinutes: Int,
        note: String = ""
    ) {
        val parent = sessionDao.getSessionById(sessionId) ?: return
        val existingSubs = sessionDao.getSubTasksForSessionOnce(sessionId)
        val start = existingSubs.lastOrNull()?.plannedEndMillis ?: parent.plannedStartMillis
        val end = start + (durationMinutes.coerceIn(1, 240) * 60_000L)
        val now = System.currentTimeMillis()

        sessionDao.insertSubTask(
            SubTaskEntity(
                sessionId = sessionId,
                title = title.trim(),
                plannedStartMillis = start,
                plannedEndMillis = end,
                status = SessionStatus.UPCOMING,
                note = note.trim(),
                orderIndex = existingSubs.size,
                createdAt = now,
                updatedAt = now
            )
        )
        if (!parent.isHybridMode) {
            sessionDao.updateSession(parent.copy(isHybridMode = true, updatedAt = now))
        }
    }

    suspend fun toggleSubTaskCompleted(subTaskId: Long) {
        val sub = sessionDao.getSubTaskById(subTaskId) ?: return
        val now = System.currentTimeMillis()
        val markDone = sub.status != SessionStatus.COMPLETED

        sessionDao.updateSubTask(
            sub.copy(
                status = if (markDone) SessionStatus.COMPLETED else SessionStatus.UPCOMING,
                actualStartMillis = if (markDone) (sub.actualStartMillis ?: now) else null,
                actualEndMillis = if (markDone) now else null,
                updatedAt = now
            )
        )

        // Sync parent session progress automatically
        val parent = sessionDao.getSessionById(sub.sessionId) ?: return
        val allSubs = sessionDao.getSubTasksForSessionOnce(sub.sessionId)
        if (allSubs.isEmpty()) return

        val doneCount = allSubs.count { it.status == SessionStatus.COMPLETED }
        val completedPlannedMins = allSubs
            .filter { it.status == SessionStatus.COMPLETED }
            .sumOf { ((it.plannedEndMillis - it.plannedStartMillis).coerceAtLeast(60_000L) / 60_000L).toInt() }

        val updatedStatus = when {
            doneCount == allSubs.size -> SessionStatus.COMPLETED
            doneCount > 0 && parent.status != SessionStatus.RUNNING -> SessionStatus.PARTIALLY_COMPLETED
            doneCount == 0 && parent.status == SessionStatus.COMPLETED -> SessionStatus.READY
            else -> parent.status
        }

        sessionDao.updateSession(
            parent.copy(
                status = updatedStatus,
                actualStartMillis = parent.actualStartMillis ?: if (doneCount > 0) now else null,
                actualEndMillis = if (doneCount == allSubs.size) now else parent.actualEndMillis,
                actualDurationMinutes = maxOf(parent.actualDurationMinutes, completedPlannedMins),
                actualDurationSeconds = maxOf(parent.actualDurationSeconds, completedPlannedMins * 60L),
                updatedAt = now
            )
        )
    }

    suspend fun deleteSubTask(subTaskId: Long) {
        val sub = sessionDao.getSubTaskById(subTaskId) ?: return
        sessionDao.deleteSubTask(sub)
    }

    suspend fun completeSessionWithReview(
        sessionId: Long,
        outcomeStatus: SessionStatus,
        actualMinutes: Int,
        difficulty: Int,
        understanding: Int,
        incompleteReason: String
    ) {
        val session = sessionDao.getSessionById(sessionId) ?: return
        val now = System.currentTimeMillis()
        val safeMinutes = actualMinutes.coerceAtLeast(0)

        val reviewLine = buildString {
            append("[Review] ${outcomeStatus.name.replace("_", " ")} • Actual ${safeMinutes}m")
            append(" • Difficulty $difficulty% • Understanding $understanding%")
            if (incompleteReason.isNotBlank()) append(" • Reason: ${incompleteReason.trim()}")
        }
        val mergedNotes = if (session.notes.isBlank()) reviewLine else "${session.notes}\n$reviewLine"

        sessionDao.updateSession(
            session.copy(
                actualEndMillis = now,
                actualStartMillis = null,
                actualDurationMinutes = safeMinutes,
                actualDurationSeconds = safeMinutes * 60L,
                status = outcomeStatus,
                notes = mergedNotes,
                updatedAt = now
            )
        )
    }

    suspend fun shiftSessionSafely(
        sessionId: Long,
        shiftMinutes: Int,
        allowConflictOverride: Boolean = false
    ): Result<StudySessionEntity> {
        val session = sessionDao.getSessionById(sessionId)
            ?: return Result.failure(IllegalArgumentException("Session not found."))

        if (session.elasticityType == ElasticityType.FIXED) {
            return Result.failure(
                IllegalStateException("This session is FIXED. Edit its time manually if you want to move it.")
            )
        }

        val shiftMillis = shiftMinutes * 60_000L
        val newStart = session.plannedStartMillis + shiftMillis
        val newEnd = session.plannedEndMillis + shiftMillis

        if (!allowConflictOverride) {
            val existingOnDay = sessionDao.getSessionsForDateOnce(session.dateKey)
            val blocking = TimetableConflictEngine.detectConflicts(
                candidateStartMillis = newStart,
                candidateEndMillis = newEnd,
                taskType = session.taskType,
                existingSessionsOnDay = existingOnDay,
                ignoreSessionId = session.id
            ).filter { it.severity == ConflictSeverity.BLOCKING }

            if (blocking.isNotEmpty()) {
                return Result.failure(IllegalStateException(blocking.first().message))
            }
        }

        val now = System.currentTimeMillis()
        val updated = session.copy(
            plannedStartMillis = newStart,
            plannedEndMillis = newEnd,
            status = SessionStatus.RESCHEDULED,
            updatedAt = now
        )
        sessionDao.updateSession(updated)

        // Shift linked Hybrid Mode subtasks by the exact same delta
        val subs = sessionDao.getSubTasksForSessionOnce(session.id)
        subs.forEach { sub ->
            sessionDao.updateSubTask(
                sub.copy(
                    plannedStartMillis = sub.plannedStartMillis + shiftMillis,
                    plannedEndMillis = sub.plannedEndMillis + shiftMillis,
                    updatedAt = now
                )
            )
        }

        return Result.success(updated)
    }

    // --- EXISTING PHASE 1, 2 & 3 METHODS (PRESERVED) ---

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

    fun observeStudyVaultData(): Flow<StudyVaultData> {
        val hierarchyFlow = combine(
            studyDao.observeSubjects(),
            studyDao.observeChapters(),
            studyDao.observeStudyParts(),
            studyDao.observeTopics()
        ) { subjects, chapters, parts, topics ->
            HierarchySnapshot(subjects, chapters, parts, topics)
        }

        val extrasFlow = combine(
            studyDao.observeAllNotes(),
            studyDao.observeAllMistakes(),
            trackingDao.observeAllRevisions(),
            sessionDao.observeAllSessions()
        ) { notes, mistakes, revisions, sessions ->
            VaultExtrasSnapshot(notes, mistakes, revisions, sessions)
        }

        return combine(hierarchyFlow, extrasFlow) { hierarchy, extras ->
            val subjectsById = hierarchy.subjects.associateBy { it.id }
            val chaptersById = hierarchy.chapters.associateBy { it.id }
            val partsById = hierarchy.parts.associateBy { it.id }
            val topicsById = hierarchy.topics.associateBy { it.id }

            val notesByTopic = extras.notes.groupBy { it.topicId }
            val revisionsByTopic = extras.revisions.groupBy { it.topicId }

            val subjectStats = hierarchy.subjects.map { subject ->
                val subChapters = hierarchy.chapters.filter { it.subjectId == subject.id }
                val subChapterIds = subChapters.map { it.id }.toSet()
                val subParts = hierarchy.parts.filter { it.chapterId in subChapterIds }
                val subTopics = hierarchy.topics.filter { it.subjectId == subject.id }
                val sessionMinutes = extras.sessions
                    .filter { it.subjectId == subject.id }
                    .sumOf { it.actualDurationMinutes }
                val topicMinutes = subTopics.sumOf { it.totalTimeSpentMinutes }
                val pendingRevs = extras.revisions.count { it.subjectId == subject.id && !it.isCompleted }
                val unresolvedMistakes = extras.mistakes.count { it.subjectId == subject.id && !it.isResolved }

                SubjectStatsItem(
                    id = subject.id,
                    name = subject.name,
                    colorHex = subject.colorHex,
                    examImportance = subject.examImportance,
                    personalWeakness = subject.personalWeakness,
                    targetCompletionMillis = subject.targetCompletionMillis,
                    examTags = subject.examTags,
                    orderIndex = subject.orderIndex,
                    totalChapters = subChapters.size,
                    completedChapters = subChapters.count { it.isCompleted },
                    totalParts = subParts.size,
                    totalTopics = subTopics.size,
                    completedTopics = subTopics.count { it.isCompleted },
                    actualStudyMinutes = sessionMinutes + topicMinutes,
                    pendingRevisions = pendingRevs,
                    unresolvedMistakes = unresolvedMistakes
                )
            }

            val chapterStats = hierarchy.chapters.map { chapter ->
                val chParts = hierarchy.parts.filter { it.chapterId == chapter.id }
                val chTopics = hierarchy.topics.filter { it.chapterId == chapter.id }
                ChapterStatsItem(
                    id = chapter.id,
                    subjectId = chapter.subjectId,
                    name = chapter.name,
                    orderIndex = chapter.orderIndex,
                    isCompleted = chapter.isCompleted,
                    totalParts = chParts.size,
                    totalTopics = chTopics.size,
                    completedTopics = chTopics.count { it.isCompleted }
                )
            }

            val partStats = hierarchy.parts.map { part ->
                val parentChapter = chaptersById[part.chapterId]
                val pTopics = hierarchy.topics.filter { it.partId == part.id }
                PartStatsItem(
                    id = part.id,
                    chapterId = part.chapterId,
                    subjectId = parentChapter?.subjectId ?: 0L,
                    name = part.name,
                    orderIndex = part.orderIndex,
                    isCompleted = part.isCompleted,
                    totalTopics = pTopics.size,
                    completedTopics = pTopics.count { it.isCompleted }
                )
            }

            val topicItems = hierarchy.topics.map { topic ->
                val topicRevs = revisionsByTopic[topic.id].orEmpty()
                val nextDue = topicRevs.firstOrNull { !it.isCompleted }?.dueAtMillis ?: topic.nextRevisionAt
                TopicItemModel(
                    id = topic.id,
                    partId = topic.partId,
                    chapterId = topic.chapterId,
                    subjectId = topic.subjectId,
                    subjectName = subjectsById[topic.subjectId]?.name ?: "Subject",
                    chapterName = chaptersById[topic.chapterId]?.name ?: "Chapter",
                    partName = partsById[topic.partId]?.name ?: "Part",
                    title = topic.title,
                    understandingScore = topic.understandingScore,
                    recallScore = topic.recallScore,
                    practiceScore = topic.practiceScore,
                    retentionScore = topic.retentionScore,
                    difficultyLevel = topic.difficultyLevel,
                    totalTimeSpentMinutes = topic.totalTimeSpentMinutes,
                    practiceQuestionsSolved = topic.practiceQuestionsSolved,
                    isCompleted = topic.isCompleted,
                    lastStudiedAt = topic.lastStudiedAt,
                    nextRevisionAt = nextDue,
                    orderIndex = topic.orderIndex,
                    mastery = StudyMasteryEngine.evaluateTopicMastery(
                        understanding = topic.understandingScore,
                        recall = topic.recallScore,
                        practice = topic.practiceScore,
                        retention = topic.retentionScore
                    ),
                    notesCount = notesByTopic[topic.id]?.size ?: 0,
                    completedRevisionsCount = topicRevs.count { it.isCompleted },
                    pendingRevisionsCount = topicRevs.count { !it.isCompleted }
                )
            }

            val noteItems = extras.notes.map { note ->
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
            }

            val mistakeItems = extras.mistakes.map { mistake ->
                MistakeLogItem(
                    id = mistake.id,
                    subjectId = mistake.subjectId,
                    chapterId = mistake.chapterId,
                    topicId = mistake.topicId,
                    subjectName = subjectsById[mistake.subjectId]?.name ?: "Subject",
                    chapterName = mistake.chapterId?.let { chaptersById[it]?.name },
                    topicTitle = mistake.topicId?.let { topicsById[it]?.title },
                    mistakeType = mistake.mistakeType,
                    description = mistake.description,
                    correctExplanation = mistake.correctExplanation,
                    repetitionCount = mistake.repetitionCount,
                    isResolved = mistake.isResolved,
                    createdAt = mistake.createdAt
                )
            }

            val revisionHistoryMap = revisionsByTopic.mapValues { (_, list) ->
                list.map { rev ->
                    TopicRevisionHistoryItem(
                        id = rev.id,
                        revisionStep = rev.revisionStep,
                        dueAtMillis = rev.dueAtMillis,
                        completedAtMillis = rev.completedAtMillis,
                        isCompleted = rev.isCompleted,
                        recallRating = rev.recallRating
                    )
                }
            }

            StudyVaultData(
                subjects = subjectStats,
                chapters = chapterStats,
                parts = partStats,
                topics = topicItems,
                notes = noteItems,
                mistakes = mistakeItems,
                revisionHistoryByTopic = revisionHistoryMap
            )
        }
    }

    suspend fun createOrUpdateSubject(
        id: Long? = null,
        name: String,
        colorHex: String,
        examImportance: Int,
        personalWeakness: Int,
        examTags: String,
        targetCompletionMillis: Long?
    ): Result<Long> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Subject name cannot be empty."))

        val duplicate = studyDao.findSubjectByName(cleanName)
        if (duplicate != null && duplicate.id != id) {
            return Result.failure(IllegalArgumentException("Subject \"$cleanName\" already exists."))
        }

        val now = System.currentTimeMillis()
        return if (id == null) {
            val nextOrder = studyDao.getSubjectsOrdered().size
            val insertedId = studyDao.insertSubject(
                SubjectEntity(
                    name = cleanName,
                    colorHex = colorHex,
                    examImportance = examImportance.coerceIn(0, 100),
                    personalWeakness = personalWeakness.coerceIn(0, 100),
                    targetCompletionMillis = targetCompletionMillis,
                    examTags = examTags.trim(),
                    orderIndex = nextOrder,
                    createdAt = now,
                    updatedAt = now
                )
            )
            Result.success(insertedId)
        } else {
            val existing = studyDao.getSubjectById(id)
                ?: return Result.failure(IllegalArgumentException("Subject not found."))
            studyDao.updateSubject(
                existing.copy(
                    name = cleanName,
                    colorHex = colorHex,
                    examImportance = examImportance.coerceIn(0, 100),
                    personalWeakness = personalWeakness.coerceIn(0, 100),
                    targetCompletionMillis = targetCompletionMillis,
                    examTags = examTags.trim(),
                    updatedAt = now
                )
            )
            Result.success(id)
        }
    }

    suspend fun deleteSubject(subjectId: Long) {
        val existing = studyDao.getSubjectById(subjectId) ?: return
        studyDao.deleteSubject(existing)
    }

    suspend fun reorderSubject(subjectId: Long, moveUp: Boolean) {
        val list = studyDao.getSubjectsOrdered()
        val index = list.indexOfFirst { it.id == subjectId }
        val target = if (moveUp) index - 1 else index + 1
        if (index < 0 || target !in list.indices) return
        val mutable = list.toMutableList()
        val item = mutable.removeAt(index)
        mutable.add(target, item)
        val now = System.currentTimeMillis()
        mutable.forEachIndexed { i, sub ->
            if (sub.orderIndex != i) {
                studyDao.updateSubject(sub.copy(orderIndex = i, updatedAt = now))
            }
        }
    }

    suspend fun createOrUpdateChapter(
        id: Long? = null,
        subjectId: Long,
        name: String
    ): Result<Long> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Chapter name cannot be empty."))

        val duplicate = studyDao.findChapterByName(subjectId, cleanName)
        if (duplicate != null && duplicate.id != id) {
            return Result.failure(IllegalArgumentException("Chapter \"$cleanName\" already exists in this subject."))
        }

        val now = System.currentTimeMillis()
        return if (id == null) {
            val nextOrder = studyDao.getChaptersForSubjectOrdered(subjectId).size
            val insertedId = studyDao.insertChapter(
                ChapterEntity(
                    subjectId = subjectId,
                    name = cleanName,
                    orderIndex = nextOrder,
                    createdAt = now,
                    updatedAt = now
                )
            )
            Result.success(insertedId)
        } else {
            val existing = studyDao.getChapterById(id)
                ?: return Result.failure(IllegalArgumentException("Chapter not found."))
            studyDao.updateChapter(existing.copy(name = cleanName, updatedAt = now))
            Result.success(id)
        }
    }

    suspend fun toggleChapterCompleted(chapterId: Long) {
        val existing = studyDao.getChapterById(chapterId) ?: return
        studyDao.updateChapter(
            existing.copy(
                isCompleted = !existing.isCompleted,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteChapter(chapterId: Long) {
        val existing = studyDao.getChapterById(chapterId) ?: return
        studyDao.deleteChapter(existing)
    }

    suspend fun reorderChapter(subjectId: Long, chapterId: Long, moveUp: Boolean) {
        val list = studyDao.getChaptersForSubjectOrdered(subjectId)
        val index = list.indexOfFirst { it.id == chapterId }
        val target = if (moveUp) index - 1 else index + 1
        if (index < 0 || target !in list.indices) return
        val mutable = list.toMutableList()
        val item = mutable.removeAt(index)
        mutable.add(target, item)
        val now = System.currentTimeMillis()
        mutable.forEachIndexed { i, ch ->
            if (ch.orderIndex != i) {
                studyDao.updateChapter(ch.copy(orderIndex = i, updatedAt = now))
            }
        }
    }

    suspend fun createOrUpdatePart(
        id: Long? = null,
        chapterId: Long,
        name: String
    ): Result<Long> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Part name cannot be empty."))

        val duplicate = studyDao.findPartByName(chapterId, cleanName)
        if (duplicate != null && duplicate.id != id) {
            return Result.failure(IllegalArgumentException("Part \"$cleanName\" already exists in this chapter."))
        }

        val now = System.currentTimeMillis()
        return if (id == null) {
            val nextOrder = studyDao.getPartsForChapterOrdered(chapterId).size
            val insertedId = studyDao.insertStudyPart(
                StudyPartEntity(
                    chapterId = chapterId,
                    name = cleanName,
                    orderIndex = nextOrder,
                    createdAt = now,
                    updatedAt = now
                )
            )
            Result.success(insertedId)
        } else {
            val existing = studyDao.getPartById(id)
                ?: return Result.failure(IllegalArgumentException("Part not found."))
            studyDao.updateStudyPart(existing.copy(name = cleanName, updatedAt = now))
            Result.success(id)
        }
    }

    suspend fun togglePartCompleted(partId: Long) {
        val existing = studyDao.getPartById(partId) ?: return
        studyDao.updateStudyPart(
            existing.copy(
                isCompleted = !existing.isCompleted,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deletePart(partId: Long) {
        val existing = studyDao.getPartById(partId) ?: return
        studyDao.deleteStudyPart(existing)
    }

    suspend fun reorderPart(chapterId: Long, partId: Long, moveUp: Boolean) {
        val list = studyDao.getPartsForChapterOrdered(chapterId)
        val index = list.indexOfFirst { it.id == partId }
        val target = if (moveUp) index - 1 else index + 1
        if (index < 0 || target !in list.indices) return
        val mutable = list.toMutableList()
        val item = mutable.removeAt(index)
        mutable.add(target, item)
        val now = System.currentTimeMillis()
        mutable.forEachIndexed { i, part ->
            if (part.orderIndex != i) {
                studyDao.updateStudyPart(part.copy(orderIndex = i, updatedAt = now))
            }
        }
    }

    suspend fun createOrUpdateTopic(
        id: Long? = null,
        subjectId: Long,
        chapterId: Long,
        partId: Long,
        title: String,
        difficultyLevel: Int = 50
    ): Result<Long> {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Topic title cannot be empty."))

        val duplicate = studyDao.findTopicByTitle(partId, cleanTitle)
        if (duplicate != null && duplicate.id != id) {
            return Result.failure(IllegalArgumentException("Topic \"$cleanTitle\" already exists in this part."))
        }

        val now = System.currentTimeMillis()
        return if (id == null) {
            val nextOrder = studyDao.getTopicsForPartOrdered(partId).size
            val insertedId = studyDao.insertTopic(
                TopicEntity(
                    partId = partId,
                    chapterId = chapterId,
                    subjectId = subjectId,
                    title = cleanTitle,
                    difficultyLevel = difficultyLevel.coerceIn(0, 100),
                    orderIndex = nextOrder,
                    createdAt = now,
                    updatedAt = now
                )
            )
            Result.success(insertedId)
        } else {
            val existing = studyDao.getTopicById(id)
                ?: return Result.failure(IllegalArgumentException("Topic not found."))
            studyDao.updateTopic(
                existing.copy(
                    title = cleanTitle,
                    difficultyLevel = difficultyLevel.coerceIn(0, 100),
                    updatedAt = now
                )
            )
            Result.success(id)
        }
    }

    suspend fun deleteTopic(topicId: Long) {
        val existing = studyDao.getTopicById(topicId) ?: return
        studyDao.deleteTopic(existing)
    }

    suspend fun reorderTopic(partId: Long, topicId: Long, moveUp: Boolean) {
        val list = studyDao.getTopicsForPartOrdered(partId)
        val index = list.indexOfFirst { it.id == topicId }
        val target = if (moveUp) index - 1 else index + 1
        if (index < 0 || target !in list.indices) return
        val mutable = list.toMutableList()
        val item = mutable.removeAt(index)
        mutable.add(target, item)
        val now = System.currentTimeMillis()
        mutable.forEachIndexed { i, topic ->
            if (topic.orderIndex != i) {
                studyDao.updateTopic(topic.copy(orderIndex = i, updatedAt = now))
            }
        }
    }

    suspend fun saveTopicLearningReview(
        topicId: Long,
        understandingScore: Int,
        recallScore: Int,
        practiceScore: Int,
        retentionScore: Int,
        difficultyLevel: Int,
        addedPracticeQuestions: Int,
        addedStudyMinutes: Int,
        markCompleted: Boolean,
        scheduleRevision: Boolean
    ) {
        val existing = studyDao.getTopicById(topicId) ?: return
        val now = System.currentTimeMillis()
        val dueTomorrow = now + 86_400_000L

        val nextRev = if (scheduleRevision) dueTomorrow else existing.nextRevisionAt

        studyDao.updateTopic(
            existing.copy(
                understandingScore = understandingScore.coerceIn(0, 100),
                recallScore = recallScore.coerceIn(0, 100),
                practiceScore = practiceScore.coerceIn(0, 100),
                retentionScore = retentionScore.coerceIn(0, 100),
                difficultyLevel = difficultyLevel.coerceIn(0, 100),
                practiceQuestionsSolved = existing.practiceQuestionsSolved + addedPracticeQuestions.coerceAtLeast(0),
                totalTimeSpentMinutes = existing.totalTimeSpentMinutes + addedStudyMinutes.coerceAtLeast(0),
                isCompleted = markCompleted,
                lastStudiedAt = now,
                nextRevisionAt = nextRev,
                updatedAt = now
            )
        )

        if (scheduleRevision && trackingDao.countPendingRevisionsForTopic(topicId) == 0) {
            trackingDao.insertRevisionTask(
                RevisionTaskEntity(
                    topicId = topicId,
                    subjectId = existing.subjectId,
                    revisionStep = 1,
                    dueAtMillis = dueTomorrow,
                    urgencyScore = (100 - recallScore.coerceIn(0, 100)).coerceIn(30, 95),
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }

    suspend fun saveNote(
        id: Long? = null,
        subjectId: Long,
        chapterId: Long?,
        topicId: Long,
        category: NoteCategory,
        title: String,
        content: String
    ) {
        val now = System.currentTimeMillis()
        if (id == null) {
            studyDao.insertNote(
                StudyNoteEntity(
                    subjectId = subjectId,
                    chapterId = chapterId,
                    topicId = topicId,
                    category = category,
                    title = title.trim().ifBlank { category.label },
                    content = content.trim(),
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else {
            val existing = studyDao.getNoteById(id) ?: return
            studyDao.updateNote(
                existing.copy(
                    category = category,
                    title = title.trim().ifBlank { category.label },
                    content = content.trim(),
                    updatedAt = now
                )
            )
        }
    }

    suspend fun deleteNote(noteId: Long) {
        val existing = studyDao.getNoteById(noteId) ?: return
        studyDao.deleteNote(existing)
    }

    suspend fun saveMistake(
        id: Long? = null,
        subjectId: Long,
        chapterId: Long?,
        topicId: Long?,
        mistakeType: MistakeType,
        description: String,
        correctExplanation: String
    ) {
        val now = System.currentTimeMillis()
        if (id == null) {
            studyDao.insertMistake(
                MistakeLogEntity(
                    subjectId = subjectId,
                    chapterId = chapterId,
                    topicId = topicId,
                    mistakeType = mistakeType,
                    description = description.trim(),
                    correctExplanation = correctExplanation.trim(),
                    repetitionCount = 1,
                    isResolved = false,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else {
            val existing = studyDao.getMistakeById(id) ?: return
            studyDao.updateMistake(
                existing.copy(
                    subjectId = subjectId,
                    chapterId = chapterId,
                    topicId = topicId,
                    mistakeType = mistakeType,
                    description = description.trim(),
                    correctExplanation = correctExplanation.trim(),
                    updatedAt = now
                )
            )
        }
    }

    suspend fun incrementMistakeRepetition(mistakeId: Long) {
        val existing = studyDao.getMistakeById(mistakeId) ?: return
        studyDao.updateMistake(
            existing.copy(
                repetitionCount = existing.repetitionCount + 1,
                isResolved = false,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleMistakeResolved(mistakeId: Long) {
        val existing = studyDao.getMistakeById(mistakeId) ?: return
        studyDao.updateMistake(
            existing.copy(
                isResolved = !existing.isResolved,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteMistake(mistakeId: Long) {
        val existing = studyDao.getMistakeById(mistakeId) ?: return
        studyDao.deleteMistake(existing)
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

    private data class HierarchySnapshot(
        val subjects: List<SubjectEntity>,
        val chapters: List<ChapterEntity>,
        val parts: List<StudyPartEntity>,
        val topics: List<TopicEntity>
    )

    private data class VaultExtrasSnapshot(
        val notes: List<StudyNoteEntity>,
        val mistakes: List<MistakeLogEntity>,
        val revisions: List<RevisionTaskEntity>,
        val sessions: List<StudySessionEntity>
    )
}

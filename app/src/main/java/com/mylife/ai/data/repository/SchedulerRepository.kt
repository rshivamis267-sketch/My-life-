package com.mylife.ai.data.repository

import com.mylife.ai.data.database.dao.SessionDao
import com.mylife.ai.data.database.dao.SettingsDao
import com.mylife.ai.data.database.dao.StudyDao
import com.mylife.ai.data.database.dao.TrackingDao
import com.mylife.ai.data.database.entity.MistakeLogEntity
import com.mylife.ai.data.database.entity.RevisionTaskEntity
import com.mylife.ai.data.database.entity.StudyNoteEntity
import com.mylife.ai.data.database.entity.StudySessionEntity
import com.mylife.ai.data.database.entity.SubjectEntity
import com.mylife.ai.data.database.entity.TopicEntity
import com.mylife.ai.data.database.entity.UserSettingsEntity
import com.mylife.ai.domain.model.ElasticityType
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.domain.model.TaskType
import com.mylife.ai.domain.scheduler.CollisionResolution
import com.mylife.ai.domain.scheduler.IntelligentSchedulerEngine
import com.mylife.ai.domain.scheduler.MicroTaskSuggestion
import com.mylife.ai.domain.scheduler.OverplanningAudit
import com.mylife.ai.domain.scheduler.PlannedSlotProposal
import com.mylife.ai.domain.scheduler.PriorityAndDependencyEngine
import com.mylife.ai.domain.scheduler.PriorityInput
import com.mylife.ai.domain.scheduler.RecoveryOptionPlan
import com.mylife.ai.domain.scheduler.ScoredCandidate
import com.mylife.ai.utils.DateTimeUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class MentorIntelligenceSnapshot(
    val settings: UserSettingsEntity = UserSettingsEntity(),
    val rankedCandidates: List<ScoredCandidate> = emptyList(),
    val blockedByDependency: List<PriorityInput> = emptyList(),
    val collisionResolution: CollisionResolution? = null,
    val recoveryOptions: List<RecoveryOptionPlan> = emptyList(),
    val microTasks: List<MicroTaskSuggestion> = emptyList(),
    val overplanningAudit: OverplanningAudit = OverplanningAudit(false, 0, 480, emptyList()),
    val todaySessions: List<StudySessionEntity> = emptyList(),
    val missedTodaySessions: List<StudySessionEntity> = emptyList(),
    val dueRevisionsCount: Int = 0,
    val weakSubjectNames: List<String> = emptyList(),
    val weakTopicSummaries: List<String> = emptyList(),
    val unresolvedMistakesCount: Int = 0,
    val upcomingWeekLoadByDate: Map<String, Int> = emptyMap(),
    val totalSubjects: Int = 0,
    val totalTopics: Int = 0
)

class SchedulerRepository(
    private val studyDao: StudyDao,
    private val sessionDao: SessionDao,
    private val trackingDao: TrackingDao,
    private val settingsDao: SettingsDao
) {

    fun observeMentorIntelligenceSnapshot(): Flow<MentorIntelligenceSnapshot> {
        val academicFlow = combine(
            studyDao.observeSubjects(),
            studyDao.observeTopics(),
            studyDao.observeAllNotes(),
            studyDao.observeAllMistakes()
        ) { subjects, topics, notes, mistakes ->
            AcademicBundle(subjects, topics, notes, mistakes)
        }

        val scheduleFlow = combine(
            sessionDao.observeAllSessions(),
            trackingDao.observePendingRevisions(),
            settingsDao.observeSettings().map { it ?: UserSettingsEntity() }
        ) { sessions, revisions, settings ->
            ScheduleBundle(sessions, revisions, settings)
        }

        return combine(academicFlow, scheduleFlow) { academic, schedule ->
            buildSnapshot(academic, schedule)
        }
    }

    suspend fun getSnapshotOnce(): MentorIntelligenceSnapshot =
        observeMentorIntelligenceSnapshot().first()

    suspend fun proposeDayPlan(maxMinutesOverride: Int? = null): List<PlannedSlotProposal> {
        val snapshot = getSnapshotOnce()
        val todayKey = DateTimeUtils.todayDateKey()
        val candidates = snapshot.rankedCandidates.map { it.input }
        return IntelligentSchedulerEngine.planDay(
            dateKey = todayKey,
            candidates = candidates,
            existingSessionsOnDay = snapshot.todaySessions,
            settings = snapshot.settings,
            nowMillis = System.currentTimeMillis(),
            maxStudyMinutesOverride = maxMinutesOverride
        )
    }

    suspend fun proposeMinimumViableDay(budgetMinutes: Int = 120): List<PlannedSlotProposal> {
        val snapshot = getSnapshotOnce()
        val todayKey = DateTimeUtils.todayDateKey()
        val candidates = snapshot.rankedCandidates.map { it.input }
        return IntelligentSchedulerEngine.buildMinimumViableDay(
            dateKey = todayKey,
            candidates = candidates,
            existingSessionsOnDay = snapshot.todaySessions,
            settings = snapshot.settings,
            nowMillis = System.currentTimeMillis(),
            budgetMinutes = budgetMinutes
        )
    }

    suspend fun proposeRevisionPlan(): List<PlannedSlotProposal> {
        val snapshot = getSnapshotOnce()
        val todayKey = DateTimeUtils.todayDateKey()
        val revisionCandidates = snapshot.rankedCandidates
            .map { it.input }
            .filter { it.taskType == TaskType.REVISION }
        return IntelligentSchedulerEngine.planDay(
            dateKey = todayKey,
            candidates = revisionCandidates,
            existingSessionsOnDay = snapshot.todaySessions,
            settings = snapshot.settings,
            nowMillis = System.currentTimeMillis(),
            maxStudyMinutesOverride = 120
        )
    }

    /**
     * Safely applies user-confirmed slot proposals.
     * Strict safety rules: never modifies COMPLETED or FIXED sessions.
     */
    suspend fun applySlotProposals(proposals: List<PlannedSlotProposal>): List<StudySessionEntity> {
        val now = System.currentTimeMillis()
        val saved = mutableListOf<StudySessionEntity>()

        for (proposal in proposals) {
            if (proposal.existingSessionId != null) {
                val existing = sessionDao.getSessionById(proposal.existingSessionId) ?: continue
                if (existing.status == SessionStatus.COMPLETED || existing.elasticityType == ElasticityType.FIXED) {
                    continue
                }
                val updated = existing.copy(
                    dateKey = proposal.dateKey,
                    plannedStartMillis = proposal.startMillis,
                    plannedEndMillis = proposal.endMillis,
                    plannedDurationMinutes = proposal.durationMinutes,
                    status = SessionStatus.RESCHEDULED,
                    updatedAt = now
                )
                sessionDao.updateSession(updated)
                saved.add(updated)
            } else {
                val entity = StudySessionEntity(
                    title = proposal.title,
                    dateKey = proposal.dateKey,
                    taskType = proposal.taskType,
                    elasticityType = proposal.elasticityType,
                    priorityScore = proposal.priorityScore,
                    subjectId = proposal.subjectId,
                    topicId = proposal.topicId,
                    plannedStartMillis = proposal.startMillis,
                    plannedEndMillis = proposal.endMillis,
                    plannedDurationMinutes = proposal.durationMinutes,
                    status = SessionStatus.UPCOMING,
                    notes = proposal.reason,
                    createdAt = now,
                    updatedAt = now
                )
                val insertedId = sessionDao.insertSession(entity)
                saved.add(entity.copy(id = insertedId))
            }
        }
        return saved
    }

    suspend fun applyRecoveryOption(plan: RecoveryOptionPlan): Pair<List<StudySessionEntity>, Int> {
        val savedSessions = applySlotProposals(plan.proposals)
        val now = System.currentTimeMillis()
        var deferredCount = 0

        for (sessionId in plan.deferredSessionIds) {
            val existing = sessionDao.getSessionById(sessionId) ?: continue
            if (existing.status == SessionStatus.COMPLETED || existing.elasticityType == ElasticityType.FIXED) {
                continue
            }
            sessionDao.updateSession(
                existing.copy(
                    status = SessionStatus.SKIPPED,
                    updatedAt = now
                )
            )
            deferredCount++
        }
        return savedSessions to deferredCount
    }

    suspend fun scheduleMicroTask(micro: MicroTaskSuggestion): StudySessionEntity {
        val now = System.currentTimeMillis()
        val entity = StudySessionEntity(
            title = micro.title,
            dateKey = micro.dateKey,
            taskType = TaskType.REVISION,
            elasticityType = ElasticityType.OPTIONAL,
            priorityScore = 65,
            plannedStartMillis = micro.startMillis,
            plannedEndMillis = micro.endMillis,
            plannedDurationMinutes = micro.suggestedMinutes,
            status = SessionStatus.UPCOMING,
            notes = "Invisible Time Bank (${micro.category}): ${micro.reason}",
            createdAt = now,
            updatedAt = now
        )
        val id = sessionDao.insertSession(entity)
        return entity.copy(id = id)
    }

    private fun buildSnapshot(
        academic: AcademicBundle,
        schedule: ScheduleBundle
    ): MentorIntelligenceSnapshot {
        val now = System.currentTimeMillis()
        val todayKey = DateTimeUtils.todayDateKey()
        val endOfToday = DateTimeUtils.endOfTodayMillis()

        val subjectsById = academic.subjects.associateBy { it.id }
        val topicsById = academic.topics.associateBy { it.id }

        val sessionsByDate = schedule.sessions.groupBy { it.dateKey }
        val todaySessions = sessionsByDate[todayKey].orEmpty().sortedBy { it.plannedStartMillis }

        val missedToday = todaySessions.filter { s ->
            s.status == SessionStatus.MISSED ||
                ((s.status == SessionStatus.UPCOMING || s.status == SessionStatus.READY) && s.plannedEndMillis < now)
        }

        val candidates = mutableListOf<PriorityInput>()

        // 1. Pending revisions due today or overdue
        val dueRevisions = schedule.revisions.filter { it.dueAtMillis <= endOfToday }
        dueRevisions.forEach { rev ->
            val subject = subjectsById[rev.subjectId]
            val topic = topicsById[rev.topicId]
            val overdueDays = ((now - rev.dueAtMillis).coerceAtLeast(0L) / 86_400_000L).toInt()
            val deadlineDays = subject?.targetCompletionMillis?.let {
                ((it - now) / 86_400_000L).toInt()
            }
            val revUrgency = (75 + overdueDays * 8).coerceIn(60, 100)
            val forgetRisk = (100 - (topic?.retentionScore ?: 40) + overdueDays * 5).coerceIn(30, 100)

            candidates.add(
                PriorityInput(
                    key = "rev_${rev.id}",
                    title = "Revise: ${topic?.title ?: "Topic #${rev.topicId}"}",
                    subjectId = rev.subjectId,
                    subjectName = subject?.name,
                    topicId = rev.topicId,
                    taskType = TaskType.REVISION,
                    elasticityType = ElasticityType.FLEXIBLE,
                    estimatedMinutes = 30,
                    examImportance = subject?.examImportance ?: 65,
                    personalWeakness = subject?.personalWeakness ?: 60,
                    revisionUrgency = revUrgency,
                    deadlineDaysRemaining = deadlineDays,
                    dependencyReadiness = 100,
                    forgettingRisk = forgetRisk
                )
            )
        }

        // 2. Incomplete topics (enforcing explicit prerequisiteTopicId dependencies)
        academic.topics.filter { !it.isCompleted }.forEach { topic ->
            val subject = subjectsById[topic.subjectId]
            val prereq = topic.prerequisiteTopicId?.let { topicsById[it] }
            val isBlocked = prereq != null && !prereq.isCompleted
            val deadlineDays = subject?.targetCompletionMillis?.let {
                ((it - now) / 86_400_000L).toInt()
            }
            val topicWeakness = maxOf(
                subject?.personalWeakness ?: 50,
                100 - ((topic.understandingScore + topic.recallScore) / 2)
            ).coerceIn(0, 100)

            candidates.add(
                PriorityInput(
                    key = "topic_${topic.id}",
                    title = "${subject?.name ?: "Study"}: ${topic.title}",
                    subjectId = topic.subjectId,
                    subjectName = subject?.name,
                    topicId = topic.id,
                    taskType = TaskType.STUDY,
                    elasticityType = ElasticityType.FLEXIBLE,
                    estimatedMinutes = if (topic.difficultyLevel >= 70) 60 else 45,
                    examImportance = subject?.examImportance ?: 60,
                    personalWeakness = topicWeakness,
                    revisionUrgency = if (topic.lastStudiedAt != null && topic.recallScore < 50) 60 else 20,
                    deadlineDaysRemaining = deadlineDays,
                    dependencyReadiness = if (isBlocked) 0 else 100,
                    forgettingRisk = (100 - topic.retentionScore).coerceIn(10, 90),
                    isBlockedByPrerequisite = isBlocked,
                    prerequisiteTitle = prereq?.title
                )
            )
        }

        // 3. Subjects that don't yet have incomplete topics
        val coveredSubjectIds = candidates.mapNotNull { it.subjectId }.toSet()
        academic.subjects.filter { it.id !in coveredSubjectIds }.forEach { subject ->
            val deadlineDays = subject.targetCompletionMillis?.let {
                ((it - now) / 86_400_000L).toInt()
            }
            candidates.add(
                PriorityInput(
                    key = "sub_${subject.id}",
                    title = "Study ${subject.name}",
                    subjectId = subject.id,
                    subjectName = subject.name,
                    taskType = TaskType.STUDY,
                    elasticityType = ElasticityType.FLEXIBLE,
                    estimatedMinutes = 45,
                    examImportance = subject.examImportance,
                    personalWeakness = subject.personalWeakness,
                    revisionUrgency = 15,
                    deadlineDaysRemaining = deadlineDays,
                    dependencyReadiness = 100,
                    forgettingRisk = 25
                )
            )
        }

        val (_, blocked) = PriorityAndDependencyEngine.partitionByDependency(candidates)
        val ranked = PriorityAndDependencyEngine.rankCandidates(candidates)
        val collision = PriorityAndDependencyEngine.resolvePriorityCollision(candidates)

        val recoveryOptions = IntelligentSchedulerEngine.buildTimeCollapseRecoveryOptions(
            todayDateKey = todayKey,
            todaySessions = todaySessions,
            upcomingWeekSessionsByDate = sessionsByDate,
            settings = schedule.settings,
            nowMillis = now
        )

        val weakestTopic = academic.topics
            .filter { !it.isCompleted || it.recallScore < 60 }
            .minByOrNull { it.recallScore + it.understandingScore }

        val unresolvedMistakes = academic.mistakes.count { !it.isResolved }
        val microTasks = IntelligentSchedulerEngine.findInvisibleTimeBankSlots(
            dateKey = todayKey,
            existingSessionsOnDay = todaySessions,
            weakTopicTitle = weakestTopic?.title,
            unresolvedMistakesCount = unresolvedMistakes,
            notesCount = academic.notes.size,
            settings = schedule.settings,
            nowMillis = now
        )

        val audit = IntelligentSchedulerEngine.auditAntiOverplanning(
            daySessions = todaySessions,
            settings = schedule.settings
        )

        val weakSubjects = academic.subjects
            .filter { it.personalWeakness >= 60 }
            .sortedByDescending { it.personalWeakness }
            .map { "${it.name} (Weakness ${it.personalWeakness}%, Imp ${it.examImportance}%)" }

        val weakTopicSummaries = academic.topics
            .sortedBy { it.recallScore + it.understandingScore }
            .take(5)
            .map { t ->
                val sub = subjectsById[t.subjectId]?.name ?: "Subject"
                "$sub • ${t.title} (Recall ${t.recallScore}%, Understanding ${t.understandingScore}%)"
            }

        val todayLocal = DateTimeUtils.parseDateKey(todayKey)
        val upcomingLoad = (0L..6L).associate { offset ->
            val key = DateTimeUtils.dateKeyFor(todayLocal.plusDays(offset))
            val mins = sessionsByDate[key].orEmpty()
                .filter { it.status != SessionStatus.SKIPPED }
                .sumOf { it.plannedDurationMinutes }
            key to mins
        }

        return MentorIntelligenceSnapshot(
            settings = schedule.settings,
            rankedCandidates = ranked,
            blockedByDependency = blocked,
            collisionResolution = collision,
            recoveryOptions = recoveryOptions,
            microTasks = microTasks,
            overplanningAudit = audit,
            todaySessions = todaySessions,
            missedTodaySessions = missedToday,
            dueRevisionsCount = dueRevisions.size,
            weakSubjectNames = weakSubjects,
            weakTopicSummaries = weakTopicSummaries,
            unresolvedMistakesCount = unresolvedMistakes,
            upcomingWeekLoadByDate = upcomingLoad,
            totalSubjects = academic.subjects.size,
            totalTopics = academic.topics.size
        )
    }

    private data class AcademicBundle(
        val subjects: List<SubjectEntity>,
        val topics: List<TopicEntity>,
        val notes: List<StudyNoteEntity>,
        val mistakes: List<MistakeLogEntity>
    )

    private data class ScheduleBundle(
        val sessions: List<StudySessionEntity>,
        val revisions: List<RevisionTaskEntity>,
        val settings: UserSettingsEntity
    )
}

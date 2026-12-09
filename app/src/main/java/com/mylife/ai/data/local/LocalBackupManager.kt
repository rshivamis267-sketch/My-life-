package com.mylife.ai.data.local

import com.mylife.ai.data.database.MyLifeDatabase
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
import com.mylife.ai.domain.model.ElasticityType
import com.mylife.ai.domain.model.FocusState
import com.mylife.ai.domain.model.MistakeType
import com.mylife.ai.domain.model.NoteCategory
import com.mylife.ai.domain.model.RecallRating
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.domain.model.TaskType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BackupPreview(
    val formatVersion: Int,
    val exportedAtMillis: Long,
    val subjectsCount: Int,
    val topicsCount: Int,
    val sessionsCount: Int,
    val notesCount: Int,
    val revisionsCount: Int
)

class LocalBackupManager(
    private val database: MyLifeDatabase
) {

    suspend fun exportToJson(): String = withContext(Dispatchers.IO) {
        val studyDao = database.studyDao()
        val sessionDao = database.sessionDao()
        val trackingDao = database.trackingDao()
        val settingsDao = database.settingsDao()

        val subjects = studyDao.observeSubjects().first()
        val chapters = studyDao.observeChapters().first()
        val parts = studyDao.observeStudyParts().first()
        val topics = studyDao.observeTopics().first()
        val notes = studyDao.observeAllNotes().first()
        val mistakes = studyDao.observeAllMistakes().first()
        val sessions = sessionDao.observeAllSessions().first()
        val subTasks = sessionDao.observeAllSubTasks().first()
        val revisions = trackingDao.observeAllRevisions().first()
        val focusSessions = trackingDao.observeFocusHistory(500).first()
        val settings = settingsDao.getSettingsOnce() ?: UserSettingsEntity()

        JSONObject().apply {
            put("app", APP_SIGNATURE)
            put("formatVersion", BACKUP_FORMAT_VERSION)
            put("exportedAtMillis", System.currentTimeMillis())

            put(
                "settings",
                JSONObject().apply {
                    put("dailyStudyGoalMinutes", settings.dailyStudyGoalMinutes)
                    put("dailyAvailableHours", settings.dailyAvailableHours)
                    put("wakeUpTime", settings.wakeUpTime)
                    put("sleepTime", settings.sleepTime)
                    put("preSessionReminderMinutes", settings.preSessionReminderMinutes)
                    put("notificationsEnabled", settings.notificationsEnabled)
                    put("greetingsEnabled", settings.greetingsEnabled)
                    put("focusSilenceNotifications", settings.focusSilenceNotifications)
                    put("amoledThemeEnabled", settings.amoledThemeEnabled)
                    put("cloudAiEnabled", settings.cloudAiEnabled)
                }
            )

            put(
                "subjects",
                JSONArray().apply {
                    subjects.forEach { s ->
                        put(
                            JSONObject().apply {
                                put("id", s.id)
                                put("name", s.name)
                                put("colorHex", s.colorHex)
                                put("iconName", s.iconName)
                                put("examImportance", s.examImportance)
                                put("personalWeakness", s.personalWeakness)
                                put("targetCompletionMillis", s.targetCompletionMillis ?: JSONObject.NULL)
                                put("examTags", s.examTags)
                                put("orderIndex", s.orderIndex)
                                put("createdAt", s.createdAt)
                                put("updatedAt", s.updatedAt)
                            }
                        )
                    }
                }
            )

            put(
                "chapters",
                JSONArray().apply {
                    chapters.forEach { c ->
                        put(
                            JSONObject().apply {
                                put("id", c.id)
                                put("subjectId", c.subjectId)
                                put("name", c.name)
                                put("orderIndex", c.orderIndex)
                                put("isCompleted", c.isCompleted)
                                put("createdAt", c.createdAt)
                                put("updatedAt", c.updatedAt)
                            }
                        )
                    }
                }
            )

            put(
                "studyParts",
                JSONArray().apply {
                    parts.forEach { p ->
                        put(
                            JSONObject().apply {
                                put("id", p.id)
                                put("chapterId", p.chapterId)
                                put("name", p.name)
                                put("orderIndex", p.orderIndex)
                                put("isCompleted", p.isCompleted)
                                put("createdAt", p.createdAt)
                                put("updatedAt", p.updatedAt)
                            }
                        )
                    }
                }
            )

            put(
                "topics",
                JSONArray().apply {
                    topics.forEach { t ->
                        put(
                            JSONObject().apply {
                                put("id", t.id)
                                put("partId", t.partId)
                                put("chapterId", t.chapterId)
                                put("subjectId", t.subjectId)
                                put("title", t.title)
                                put("understandingScore", t.understandingScore)
                                put("recallScore", t.recallScore)
                                put("practiceScore", t.practiceScore)
                                put("retentionScore", t.retentionScore)
                                put("difficultyLevel", t.difficultyLevel)
                                put("totalTimeSpentMinutes", t.totalTimeSpentMinutes)
                                put("practiceQuestionsSolved", t.practiceQuestionsSolved)
                                put("notes", t.notes)
                                put("isCompleted", t.isCompleted)
                                put("lastStudiedAt", t.lastStudiedAt ?: JSONObject.NULL)
                                put("nextRevisionAt", t.nextRevisionAt ?: JSONObject.NULL)
                                put("prerequisiteTopicId", t.prerequisiteTopicId ?: JSONObject.NULL)
                                put("orderIndex", t.orderIndex)
                                put("createdAt", t.createdAt)
                                put("updatedAt", t.updatedAt)
                            }
                        )
                    }
                }
            )

            put(
                "notes",
                JSONArray().apply {
                    notes.forEach { n ->
                        put(
                            JSONObject().apply {
                                put("id", n.id)
                                put("subjectId", n.subjectId)
                                put("chapterId", n.chapterId ?: JSONObject.NULL)
                                put("topicId", n.topicId)
                                put("category", n.category.name)
                                put("title", n.title)
                                put("content", n.content)
                                put("createdAt", n.createdAt)
                                put("updatedAt", n.updatedAt)
                            }
                        )
                    }
                }
            )

            put(
                "mistakes",
                JSONArray().apply {
                    mistakes.forEach { m ->
                        put(
                            JSONObject().apply {
                                put("id", m.id)
                                put("subjectId", m.subjectId)
                                put("chapterId", m.chapterId ?: JSONObject.NULL)
                                put("topicId", m.topicId ?: JSONObject.NULL)
                                put("mistakeType", m.mistakeType.name)
                                put("description", m.description)
                                put("correctExplanation", m.correctExplanation)
                                put("repetitionCount", m.repetitionCount)
                                put("isResolved", m.isResolved)
                                put("createdAt", m.createdAt)
                                put("updatedAt", m.updatedAt)
                            }
                        )
                    }
                }
            )

            put(
                "sessions",
                JSONArray().apply {
                    sessions.forEach { s ->
                        put(
                            JSONObject().apply {
                                put("id", s.id)
                                put("title", s.title)
                                put("dateKey", s.dateKey)
                                put("taskType", s.taskType.name)
                                put("elasticityType", s.elasticityType.name)
                                put("priorityScore", s.priorityScore)
                                put("subjectId", s.subjectId ?: JSONObject.NULL)
                                put("chapterId", s.chapterId ?: JSONObject.NULL)
                                put("topicId", s.topicId ?: JSONObject.NULL)
                                put("plannedStartMillis", s.plannedStartMillis)
                                put("plannedEndMillis", s.plannedEndMillis)
                                put("plannedDurationMinutes", s.plannedDurationMinutes)
                                put("actualStartMillis", s.actualStartMillis ?: JSONObject.NULL)
                                put("actualEndMillis", s.actualEndMillis ?: JSONObject.NULL)
                                put("actualDurationMinutes", s.actualDurationMinutes)
                                put("actualDurationSeconds", s.actualDurationSeconds)
                                put("status", s.status.name)
                                put("isHybridMode", s.isHybridMode)
                                put("notes", s.notes)
                                put("createdAt", s.createdAt)
                                put("updatedAt", s.updatedAt)
                            }
                        )
                    }
                }
            )

            put(
                "subTasks",
                JSONArray().apply {
                    subTasks.forEach { sub ->
                        put(
                            JSONObject().apply {
                                put("id", sub.id)
                                put("sessionId", sub.sessionId)
                                put("title", sub.title)
                                put("plannedStartMillis", sub.plannedStartMillis)
                                put("plannedEndMillis", sub.plannedEndMillis)
                                put("actualStartMillis", sub.actualStartMillis ?: JSONObject.NULL)
                                put("actualEndMillis", sub.actualEndMillis ?: JSONObject.NULL)
                                put("status", sub.status.name)
                                put("note", sub.note)
                                put("orderIndex", sub.orderIndex)
                                put("createdAt", sub.createdAt)
                                put("updatedAt", sub.updatedAt)
                            }
                        )
                    }
                }
            )

            put(
                "revisions",
                JSONArray().apply {
                    revisions.forEach { r ->
                        put(
                            JSONObject().apply {
                                put("id", r.id)
                                put("topicId", r.topicId)
                                put("subjectId", r.subjectId)
                                put("revisionStep", r.revisionStep)
                                put("dueAtMillis", r.dueAtMillis)
                                put("completedAtMillis", r.completedAtMillis ?: JSONObject.NULL)
                                put("isCompleted", r.isCompleted)
                                put("recallRating", r.recallRating?.name ?: JSONObject.NULL)
                                put("failedCount", r.failedCount)
                                put("urgencyScore", r.urgencyScore)
                                put("createdAt", r.createdAt)
                                put("updatedAt", r.updatedAt)
                            }
                        )
                    }
                }
            )

            put(
                "focusSessions",
                JSONArray().apply {
                    focusSessions.forEach { f ->
                        put(
                            JSONObject().apply {
                                put("id", f.id)
                                put("studySessionId", f.studySessionId ?: JSONObject.NULL)
                                put("subjectId", f.subjectId ?: JSONObject.NULL)
                                put("topicId", f.topicId ?: JSONObject.NULL)
                                put("title", f.title)
                                put("objective", f.objective)
                                put("plannedDurationSeconds", f.plannedDurationSeconds)
                                put("activeDurationSeconds", f.activeDurationSeconds)
                                put("pausedDurationSeconds", f.pausedDurationSeconds)
                                put("startedAtMillis", f.startedAtMillis)
                                put("endedAtMillis", f.endedAtMillis ?: JSONObject.NULL)
                                put("status", f.status.name)
                                put("exitReason", f.exitReason ?: JSONObject.NULL)
                                put("createdAt", f.createdAt)
                                put("updatedAt", f.updatedAt)
                            }
                        )
                    }
                }
            )
        }.toString(2)
    }

    fun validateBackupJson(rawJson: String): Result<BackupPreview> = runCatching {
        val root = JSONObject(rawJson)
        val app = root.optString("app")
        val version = root.optInt("formatVersion", -1)
        require(app == APP_SIGNATURE) { "Invalid backup file: missing MYLIFE_AI signature." }
        require(version in 1..BACKUP_FORMAT_VERSION) { "Unsupported backup format version ($version)." }
        require(root.has("subjects") && root.has("sessions")) { "Backup JSON is missing required data sections." }

        BackupPreview(
            formatVersion = version,
            exportedAtMillis = root.optLong("exportedAtMillis", 0L),
            subjectsCount = root.optJSONArray("subjects")?.length() ?: 0,
            topicsCount = root.optJSONArray("topics")?.length() ?: 0,
            sessionsCount = root.optJSONArray("sessions")?.length() ?: 0,
            notesCount = root.optJSONArray("notes")?.length() ?: 0,
            revisionsCount = root.optJSONArray("revisions")?.length() ?: 0
        )
    }

    suspend fun restoreFromValidatedJson(rawJson: String): Result<BackupPreview> = withContext(Dispatchers.IO) {
        val previewResult = validateBackupJson(rawJson)
        if (previewResult.isFailure) return@withContext previewResult

        runCatching {
            val root = JSONObject(rawJson)
            val studyDao = database.studyDao()
            val sessionDao = database.sessionDao()
            val trackingDao = database.trackingDao()
            val settingsDao = database.settingsDao()

            // Parse all lists first BEFORE clearing tables so partial corruption never wipes data
            val subjects = parseArray(root.optJSONArray("subjects")) { o ->
                SubjectEntity(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    colorHex = o.optString("colorHex", "#A855F7"),
                    iconName = o.optString("iconName", "Book"),
                    examImportance = o.optInt("examImportance", 50),
                    personalWeakness = o.optInt("personalWeakness", 50),
                    targetCompletionMillis = o.optNullableLong("targetCompletionMillis"),
                    examTags = o.optString("examTags", ""),
                    orderIndex = o.optInt("orderIndex", 0),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }

            val chapters = parseArray(root.optJSONArray("chapters")) { o ->
                ChapterEntity(
                    id = o.getLong("id"),
                    subjectId = o.getLong("subjectId"),
                    name = o.getString("name"),
                    orderIndex = o.optInt("orderIndex", 0),
                    isCompleted = o.optBoolean("isCompleted", false),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }

            val parts = parseArray(root.optJSONArray("studyParts")) { o ->
                StudyPartEntity(
                    id = o.getLong("id"),
                    chapterId = o.getLong("chapterId"),
                    name = o.getString("name"),
                    orderIndex = o.optInt("orderIndex", 0),
                    isCompleted = o.optBoolean("isCompleted", false),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }

            val topics = parseArray(root.optJSONArray("topics")) { o ->
                TopicEntity(
                    id = o.getLong("id"),
                    partId = o.getLong("partId"),
                    chapterId = o.getLong("chapterId"),
                    subjectId = o.getLong("subjectId"),
                    title = o.getString("title"),
                    understandingScore = o.optInt("understandingScore", 0),
                    recallScore = o.optInt("recallScore", 0),
                    practiceScore = o.optInt("practiceScore", 0),
                    retentionScore = o.optInt("retentionScore", 0),
                    difficultyLevel = o.optInt("difficultyLevel", 50),
                    totalTimeSpentMinutes = o.optInt("totalTimeSpentMinutes", 0),
                    practiceQuestionsSolved = o.optInt("practiceQuestionsSolved", 0),
                    notes = o.optString("notes", ""),
                    isCompleted = o.optBoolean("isCompleted", false),
                    lastStudiedAt = o.optNullableLong("lastStudiedAt"),
                    nextRevisionAt = o.optNullableLong("nextRevisionAt"),
                    prerequisiteTopicId = o.optNullableLong("prerequisiteTopicId"),
                    orderIndex = o.optInt("orderIndex", 0),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }

            val notes = parseArray(root.optJSONArray("notes")) { o ->
                StudyNoteEntity(
                    id = o.getLong("id"),
                    subjectId = o.getLong("subjectId"),
                    chapterId = o.optNullableLong("chapterId"),
                    topicId = o.getLong("topicId"),
                    category = runCatching { NoteCategory.valueOf(o.optString("category")) }.getOrDefault(NoteCategory.GENERAL_NOTE),
                    title = o.optString("title", ""),
                    content = o.optString("content", ""),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }

            val mistakes = parseArray(root.optJSONArray("mistakes")) { o ->
                MistakeLogEntity(
                    id = o.getLong("id"),
                    subjectId = o.getLong("subjectId"),
                    chapterId = o.optNullableLong("chapterId"),
                    topicId = o.optNullableLong("topicId"),
                    mistakeType = runCatching { MistakeType.valueOf(o.optString("mistakeType")) }.getOrDefault(MistakeType.CONCEPTUAL_ERROR),
                    description = o.optString("description", ""),
                    correctExplanation = o.optString("correctExplanation", ""),
                    repetitionCount = o.optInt("repetitionCount", 1),
                    isResolved = o.optBoolean("isResolved", false),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }

            val sessions = parseArray(root.optJSONArray("sessions")) { o ->
                StudySessionEntity(
                    id = o.getLong("id"),
                    title = o.getString("title"),
                    dateKey = o.getString("dateKey"),
                    taskType = runCatching { TaskType.valueOf(o.optString("taskType")) }.getOrDefault(TaskType.STUDY),
                    elasticityType = runCatching { ElasticityType.valueOf(o.optString("elasticityType")) }.getOrDefault(ElasticityType.FLEXIBLE),
                    priorityScore = o.optInt("priorityScore", 50),
                    subjectId = o.optNullableLong("subjectId"),
                    chapterId = o.optNullableLong("chapterId"),
                    topicId = o.optNullableLong("topicId"),
                    plannedStartMillis = o.getLong("plannedStartMillis"),
                    plannedEndMillis = o.getLong("plannedEndMillis"),
                    plannedDurationMinutes = o.getInt("plannedDurationMinutes"),
                    actualStartMillis = o.optNullableLong("actualStartMillis"),
                    actualEndMillis = o.optNullableLong("actualEndMillis"),
                    actualDurationMinutes = o.optInt("actualDurationMinutes", 0),
                    actualDurationSeconds = o.optLong("actualDurationSeconds", 0L),
                    status = runCatching { SessionStatus.valueOf(o.optString("status")) }.getOrDefault(SessionStatus.UPCOMING),
                    isHybridMode = o.optBoolean("isHybridMode", false),
                    notes = o.optString("notes", ""),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }

            val subTasks = parseArray(root.optJSONArray("subTasks")) { o ->
                SubTaskEntity(
                    id = o.getLong("id"),
                    sessionId = o.getLong("sessionId"),
                    title = o.getString("title"),
                    plannedStartMillis = o.getLong("plannedStartMillis"),
                    plannedEndMillis = o.getLong("plannedEndMillis"),
                    actualStartMillis = o.optNullableLong("actualStartMillis"),
                    actualEndMillis = o.optNullableLong("actualEndMillis"),
                    status = runCatching { SessionStatus.valueOf(o.optString("status")) }.getOrDefault(SessionStatus.UPCOMING),
                    note = o.optString("note", ""),
                    orderIndex = o.optInt("orderIndex", 0),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }

            val revisions = parseArray(root.optJSONArray("revisions")) { o ->
                RevisionTaskEntity(
                    id = o.getLong("id"),
                    topicId = o.getLong("topicId"),
                    subjectId = o.getLong("subjectId"),
                    revisionStep = o.optInt("revisionStep", 1),
                    dueAtMillis = o.getLong("dueAtMillis"),
                    completedAtMillis = o.optNullableLong("completedAtMillis"),
                    isCompleted = o.optBoolean("isCompleted", false),
                    recallRating = o.optNullableString("recallRating")?.let { r ->
                        runCatching { RecallRating.valueOf(r) }.getOrNull()
                    },
                    failedCount = o.optInt("failedCount", 0),
                    urgencyScore = o.optInt("urgencyScore", 50),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }

            val focusSessions = parseArray(root.optJSONArray("focusSessions")) { o ->
                FocusSessionEntity(
                    id = o.getLong("id"),
                    studySessionId = o.optNullableLong("studySessionId"),
                    subjectId = o.optNullableLong("subjectId"),
                    topicId = o.optNullableLong("topicId"),
                    title = o.getString("title"),
                    objective = o.optString("objective", ""),
                    plannedDurationSeconds = o.optLong("plannedDurationSeconds", 1800L),
                    activeDurationSeconds = o.optLong("activeDurationSeconds", 0L),
                    pausedDurationSeconds = o.optLong("pausedDurationSeconds", 0L),
                    startedAtMillis = o.optLong("startedAtMillis", System.currentTimeMillis()),
                    endedAtMillis = o.optNullableLong("endedAtMillis"),
                    status = runCatching { FocusState.valueOf(o.optString("status")) }.getOrDefault(FocusState.COMPLETED),
                    exitReason = o.optNullableString("exitReason"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }

            val settingsObj = root.optJSONObject("settings")
            val restoredSettings = if (settingsObj != null) {
                UserSettingsEntity(
                    id = 1,
                    dailyStudyGoalMinutes = settingsObj.optInt("dailyStudyGoalMinutes", 360),
                    dailyAvailableHours = settingsObj.optInt("dailyAvailableHours", 8),
                    wakeUpTime = settingsObj.optString("wakeUpTime", "06:00"),
                    sleepTime = settingsObj.optString("sleepTime", "23:00"),
                    preSessionReminderMinutes = settingsObj.optInt("preSessionReminderMinutes", 5),
                    notificationsEnabled = settingsObj.optBoolean("notificationsEnabled", true),
                    greetingsEnabled = settingsObj.optBoolean("greetingsEnabled", true),
                    focusSilenceNotifications = settingsObj.optBoolean("focusSilenceNotifications", false),
                    amoledThemeEnabled = settingsObj.optBoolean("amoledThemeEnabled", true),
                    cloudAiEnabled = settingsObj.optBoolean("cloudAiEnabled", false)
                )
            } else {
                UserSettingsEntity()
            }

            // Replace atomically in strict parent-to-child FK order
            database.clearAllTables()
            settingsDao.upsertSettings(restoredSettings)
            subjects.forEach { studyDao.insertSubject(it) }
            chapters.forEach { studyDao.insertChapter(it) }
            parts.forEach { studyDao.insertStudyPart(it) }
            topics.forEach { studyDao.insertTopic(it) }
            notes.forEach { studyDao.insertNote(it) }
            mistakes.forEach { studyDao.insertMistake(it) }
            sessions.forEach { sessionDao.insertSession(it) }
            subTasks.forEach { sessionDao.insertSubTask(it) }
            revisions.forEach { trackingDao.insertRevisionTask(it) }
            focusSessions.forEach { trackingDao.insertFocusSession(it) }

            previewResult.getOrThrow()
        }
    }

    suspend fun resetApplicationData() = withContext(Dispatchers.IO) {
        database.clearAllTables()
        database.settingsDao().upsertSettings(UserSettingsEntity())
    }

    private fun <T> parseArray(array: JSONArray?, mapper: (JSONObject) -> T): List<T> {
        if (array == null) return emptyList()
        return List(array.length()) { index -> mapper(array.getJSONObject(index)) }
    }

    private fun JSONObject.optNullableLong(key: String): Long? =
        if (!has(key) || isNull(key)) null else optLong(key)

    private fun JSONObject.optNullableString(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key)

    companion object {
        const val APP_SIGNATURE = "MYLIFE_AI"
        const val BACKUP_FORMAT_VERSION = 1
    }
}

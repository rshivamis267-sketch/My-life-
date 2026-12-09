package com.mylife.ai.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mylife.ai.data.database.entity.ChapterEntity
import com.mylife.ai.data.database.entity.DailyStatisticsEntity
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
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyDao {
    @Query("SELECT * FROM subjects ORDER BY orderIndex ASC, createdAt ASC")
    fun observeSubjects(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM chapters ORDER BY orderIndex ASC, createdAt ASC")
    fun observeChapters(): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM study_parts ORDER BY orderIndex ASC, createdAt ASC")
    fun observeStudyParts(): Flow<List<StudyPartEntity>>

    @Query("SELECT * FROM topics ORDER BY orderIndex ASC, createdAt ASC")
    fun observeTopics(): Flow<List<TopicEntity>>

    @Query("SELECT * FROM study_notes ORDER BY updatedAt DESC")
    fun observeAllNotes(): Flow<List<StudyNoteEntity>>

    @Query("SELECT * FROM weakness_mistakes ORDER BY isResolved ASC, repetitionCount DESC, updatedAt DESC")
    fun observeAllMistakes(): Flow<List<MistakeLogEntity>>

    @Query("SELECT COUNT(*) FROM subjects")
    fun observeSubjectCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM chapters")
    fun observeChapterCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM study_parts")
    fun observePartCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM topics")
    fun observeTopicCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM topics WHERE isCompleted = 1")
    fun observeCompletedTopicCount(): Flow<Int>

    @Query("SELECT * FROM subjects WHERE id = :id LIMIT 1")
    suspend fun getSubjectById(id: Long): SubjectEntity?

    @Query("SELECT * FROM chapters WHERE id = :id LIMIT 1")
    suspend fun getChapterById(id: Long): ChapterEntity?

    @Query("SELECT * FROM study_parts WHERE id = :id LIMIT 1")
    suspend fun getPartById(id: Long): StudyPartEntity?

    @Query("SELECT * FROM topics WHERE id = :id LIMIT 1")
    suspend fun getTopicById(id: Long): TopicEntity?

    @Query("SELECT * FROM study_notes WHERE id = :id LIMIT 1")
    suspend fun getNoteById(id: Long): StudyNoteEntity?

    @Query("SELECT * FROM weakness_mistakes WHERE id = :id LIMIT 1")
    suspend fun getMistakeById(id: Long): MistakeLogEntity?

    @Query("SELECT * FROM subjects ORDER BY orderIndex ASC, createdAt ASC")
    suspend fun getSubjectsOrdered(): List<SubjectEntity>

    @Query("SELECT * FROM chapters WHERE subjectId = :subjectId ORDER BY orderIndex ASC, createdAt ASC")
    suspend fun getChaptersForSubjectOrdered(subjectId: Long): List<ChapterEntity>

    @Query("SELECT * FROM study_parts WHERE chapterId = :chapterId ORDER BY orderIndex ASC, createdAt ASC")
    suspend fun getPartsForChapterOrdered(chapterId: Long): List<StudyPartEntity>

    @Query("SELECT * FROM topics WHERE partId = :partId ORDER BY orderIndex ASC, createdAt ASC")
    suspend fun getTopicsForPartOrdered(partId: Long): List<TopicEntity>

    @Query("SELECT * FROM subjects WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findSubjectByName(name: String): SubjectEntity?

    @Query("SELECT * FROM chapters WHERE subjectId = :subjectId AND LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findChapterByName(subjectId: Long, name: String): ChapterEntity?

    @Query("SELECT * FROM study_parts WHERE chapterId = :chapterId AND LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findPartByName(chapterId: Long, name: String): StudyPartEntity?

    @Query("SELECT * FROM topics WHERE partId = :partId AND LOWER(title) = LOWER(:title) LIMIT 1")
    suspend fun findTopicByTitle(partId: Long, title: String): TopicEntity?

    @Query("SELECT * FROM chapters WHERE subjectId = :subjectId ORDER BY orderIndex ASC LIMIT 1")
    suspend fun findFirstChapterForSubject(subjectId: Long): ChapterEntity?

    @Query("SELECT * FROM study_parts WHERE chapterId = :chapterId ORDER BY orderIndex ASC LIMIT 1")
    suspend fun findFirstPartForChapter(chapterId: Long): StudyPartEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSubject(subject: SubjectEntity): Long

    @Update
    suspend fun updateSubject(subject: SubjectEntity)

    @Delete
    suspend fun deleteSubject(subject: SubjectEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertChapter(chapter: ChapterEntity): Long

    @Update
    suspend fun updateChapter(chapter: ChapterEntity)

    @Delete
    suspend fun deleteChapter(chapter: ChapterEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertStudyPart(part: StudyPartEntity): Long

    @Update
    suspend fun updateStudyPart(part: StudyPartEntity)

    @Delete
    suspend fun deleteStudyPart(part: StudyPartEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTopic(topic: TopicEntity): Long

    @Update
    suspend fun updateTopic(topic: TopicEntity)

    @Delete
    suspend fun deleteTopic(topic: TopicEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: StudyNoteEntity): Long

    @Update
    suspend fun updateNote(note: StudyNoteEntity)

    @Delete
    suspend fun deleteNote(note: StudyNoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMistake(mistake: MistakeLogEntity): Long

    @Update
    suspend fun updateMistake(mistake: MistakeLogEntity)

    @Delete
    suspend fun deleteMistake(mistake: MistakeLogEntity)
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM study_sessions ORDER BY plannedStartMillis ASC")
    fun observeAllSessions(): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions WHERE dateKey = :dateKey ORDER BY plannedStartMillis ASC")
    fun observeSessionsForDate(dateKey: String): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions WHERE id = :id LIMIT 1")
    suspend fun getSessionById(id: Long): StudySessionEntity?

    @Query("SELECT COALESCE(SUM(plannedDurationMinutes), 0) FROM study_sessions WHERE dateKey = :dateKey")
    fun observePlannedMinutesForDate(dateKey: String): Flow<Int>

    @Query("SELECT COALESCE(SUM(actualDurationMinutes), 0) FROM study_sessions WHERE dateKey = :dateKey")
    fun observeActualMinutesForDate(dateKey: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM study_sessions WHERE dateKey = :dateKey AND status = 'COMPLETED'")
    fun observeCompletedSessionCountForDate(dateKey: String): Flow<Int>

    @Query(
        "SELECT COUNT(*) FROM study_sessions " +
            "WHERE dateKey = :dateKey AND status IN ('UPCOMING', 'READY', 'RUNNING', 'PAUSED', 'PARTIALLY_COMPLETED', 'RESCHEDULED')"
    )
    fun observePendingSessionCountForDate(dateKey: String): Flow<Int>

    @Query(
        "SELECT * FROM study_sessions " +
            "WHERE dateKey = :dateKey AND status IN ('UPCOMING', 'READY', 'RUNNING', 'PAUSED') " +
            "ORDER BY plannedStartMillis ASC LIMIT 1"
    )
    fun observeNextSessionForDate(dateKey: String): Flow<StudySessionEntity?>

    @Query("SELECT COUNT(*) FROM study_sessions WHERE status = 'COMPLETED'")
    fun observeTotalCompletedSessions(): Flow<Int>

    @Query("SELECT COALESCE(SUM(actualDurationMinutes), 0) FROM study_sessions WHERE dateKey >= :fromDateKey")
    fun observeActualMinutesSince(fromDateKey: String): Flow<Int>

    @Query(
        "SELECT COUNT(DISTINCT dateKey) FROM study_sessions " +
            "WHERE dateKey >= :fromDateKey AND actualDurationMinutes > 0"
    )
    fun observeActiveDaysSince(fromDateKey: String): Flow<Int>

    @Query("SELECT * FROM study_sessions WHERE dateKey = :dateKey ORDER BY plannedStartMillis ASC")
    suspend fun getSessionsForDateOnce(dateKey: String): List<StudySessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: StudySessionEntity): Long

    @Update
    suspend fun updateSession(session: StudySessionEntity)

    @Delete
    suspend fun deleteSession(session: StudySessionEntity)

    @Query("SELECT * FROM sub_tasks ORDER BY orderIndex ASC, plannedStartMillis ASC")
    fun observeAllSubTasks(): Flow<List<SubTaskEntity>>

    @Query("SELECT * FROM sub_tasks WHERE sessionId = :sessionId ORDER BY orderIndex ASC, plannedStartMillis ASC")
    suspend fun getSubTasksForSessionOnce(sessionId: Long): List<SubTaskEntity>

    @Query("SELECT * FROM sub_tasks WHERE id = :id LIMIT 1")
    suspend fun getSubTaskById(id: Long): SubTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubTask(subTask: SubTaskEntity): Long

    @Update
    suspend fun updateSubTask(subTask: SubTaskEntity)

    @Delete
    suspend fun deleteSubTask(subTask: SubTaskEntity)

    @Query("DELETE FROM sub_tasks WHERE sessionId = :sessionId")
    suspend fun deleteSubTasksForSession(sessionId: Long)
}

@Dao
interface TrackingDao {
    @Query("SELECT * FROM revision_tasks ORDER BY dueAtMillis ASC")
    fun observeAllRevisions(): Flow<List<RevisionTaskEntity>>

    @Query("SELECT COUNT(*) FROM revision_tasks WHERE isCompleted = 0 AND dueAtMillis <= :endOfTodayMillis")
    fun observeDueRevisionCount(endOfTodayMillis: Long): Flow<Int>

    @Query("SELECT * FROM revision_tasks WHERE isCompleted = 0 ORDER BY dueAtMillis ASC")
    fun observePendingRevisions(): Flow<List<RevisionTaskEntity>>

    @Query("SELECT * FROM revision_tasks WHERE id = :id LIMIT 1")
    suspend fun getRevisionById(id: Long): RevisionTaskEntity?

    @Query("SELECT COUNT(*) FROM revision_tasks WHERE topicId = :topicId AND isCompleted = 0")
    suspend fun countPendingRevisionsForTopic(topicId: Long): Int

    @Query("SELECT COUNT(*) FROM revision_tasks")
    fun observeTotalRevisionCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM revision_tasks WHERE isCompleted = 1")
    fun observeCompletedRevisionCount(): Flow<Int>

    @Query(
        "SELECT * FROM focus_sessions " +
            "WHERE status IN ('ACTIVE', 'PAUSED') " +
            "ORDER BY startedAtMillis DESC LIMIT 1"
    )
    fun observeActiveFocusSession(): Flow<FocusSessionEntity?>

    @Query(
        "SELECT * FROM focus_sessions " +
            "WHERE status IN ('ACTIVE', 'PAUSED') " +
            "ORDER BY startedAtMillis DESC LIMIT 1"
    )
    suspend fun getActiveFocusSessionOnce(): FocusSessionEntity?

    @Query("SELECT * FROM focus_sessions ORDER BY createdAt DESC LIMIT :limit")
    fun observeFocusHistory(limit: Int = 30): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM daily_statistics ORDER BY dateKey DESC LIMIT :limit")
    fun observeRecentDailyStatistics(limit: Int = 7): Flow<List<DailyStatisticsEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRevisionTask(task: RevisionTaskEntity): Long

    @Update
    suspend fun updateRevisionTask(task: RevisionTaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFocusSession(session: FocusSessionEntity): Long

    @Update
    suspend fun updateFocusSession(session: FocusSessionEntity)
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM user_settings WHERE id = 1")
    fun observeSettings(): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings WHERE id = 1")
    suspend fun getSettingsOnce(): UserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: UserSettingsEntity)
}

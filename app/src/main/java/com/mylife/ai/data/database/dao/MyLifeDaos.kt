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
import com.mylife.ai.data.database.entity.RevisionTaskEntity
import com.mylife.ai.data.database.entity.StudyPartEntity
import com.mylife.ai.data.database.entity.StudySessionEntity
import com.mylife.ai.data.database.entity.SubjectEntity
import com.mylife.ai.data.database.entity.TopicEntity
import com.mylife.ai.data.database.entity.UserSettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyDao {
    @Query("SELECT * FROM subjects ORDER BY orderIndex ASC, createdAt ASC")
    fun observeSubjects(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM chapters ORDER BY orderIndex ASC, createdAt ASC")
    fun observeChapters(): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM topics ORDER BY updatedAt DESC")
    fun observeTopics(): Flow<List<TopicEntity>>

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

    @Query("SELECT * FROM subjects WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findSubjectByName(name: String): SubjectEntity?

    @Query("SELECT * FROM chapters WHERE subjectId = :subjectId ORDER BY orderIndex ASC LIMIT 1")
    suspend fun findFirstChapterForSubject(subjectId: Long): ChapterEntity?

    @Query("SELECT * FROM study_parts WHERE chapterId = :chapterId ORDER BY orderIndex ASC LIMIT 1")
    suspend fun findFirstPartForChapter(chapterId: Long): StudyPartEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSubject(subject: SubjectEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertChapter(chapter: ChapterEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertStudyPart(part: StudyPartEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTopic(topic: TopicEntity): Long
}

@Dao
interface SessionDao {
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
}

@Dao
interface TrackingDao {
    @Query("SELECT COUNT(*) FROM revision_tasks WHERE isCompleted = 0 AND dueAtMillis <= :endOfTodayMillis")
    fun observeDueRevisionCount(endOfTodayMillis: Long): Flow<Int>

    @Query("SELECT * FROM revision_tasks WHERE isCompleted = 0 ORDER BY dueAtMillis ASC")
    fun observePendingRevisions(): Flow<List<RevisionTaskEntity>>

    @Query("SELECT * FROM revision_tasks WHERE id = :id LIMIT 1")
    suspend fun getRevisionById(id: Long): RevisionTaskEntity?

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

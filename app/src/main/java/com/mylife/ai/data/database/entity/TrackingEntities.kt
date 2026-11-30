package com.mylife.ai.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mylife.ai.domain.model.FocusState
import com.mylife.ai.domain.model.RecallRating

@Entity(
    tableName = "revision_tasks",
    foreignKeys = [
        ForeignKey(
            entity = TopicEntity::class,
            parentColumns = ["id"],
            childColumns = ["topicId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["topicId"]),
        Index(value = ["subjectId"]),
        Index(value = ["dueAtMillis"]),
        Index(value = ["isCompleted"])
    ]
)
data class RevisionTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val topicId: Long,
    val subjectId: Long,
    val revisionStep: Int = 1,
    val dueAtMillis: Long,
    val completedAtMillis: Long? = null,
    val isCompleted: Boolean = false,
    val recallRating: RecallRating? = null,
    val failedCount: Int = 0,
    val urgencyScore: Int = 50,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "focus_sessions",
    foreignKeys = [
        ForeignKey(
            entity = StudySessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["studySessionId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = TopicEntity::class,
            parentColumns = ["id"],
            childColumns = ["topicId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["studySessionId"]),
        Index(value = ["subjectId"]),
        Index(value = ["topicId"]),
        Index(value = ["startedAtMillis"]),
        Index(value = ["status"])
    ]
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val studySessionId: Long? = null,
    val subjectId: Long? = null,
    val topicId: Long? = null,
    val title: String,
    val objective: String = "",
    val plannedDurationSeconds: Long,
    val activeDurationSeconds: Long = 0L,
    val pausedDurationSeconds: Long = 0L,
    val startedAtMillis: Long,
    val endedAtMillis: Long? = null,
    val status: FocusState = FocusState.ACTIVE,
    val exitReason: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val dailyStudyGoalMinutes: Int = 360,
    val dailyAvailableHours: Int = 8,
    val wakeUpTime: String = "06:00",
    val sleepTime: String = "23:00",
    val preSessionReminderMinutes: Int = 5,
    val notificationsEnabled: Boolean = true,
    val greetingsEnabled: Boolean = true,
    val focusSilenceNotifications: Boolean = false,
    val amoledThemeEnabled: Boolean = true,
    val cloudAiEnabled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_statistics")
data class DailyStatisticsEntity(
    @PrimaryKey val dateKey: String,
    val plannedStudyMinutes: Int = 0,
    val actualStudyMinutes: Int = 0,
    val focusMinutes: Int = 0,
    val sessionsPlanned: Int = 0,
    val sessionsCompleted: Int = 0,
    val sessionsMissed: Int = 0,
    val revisionsCompleted: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

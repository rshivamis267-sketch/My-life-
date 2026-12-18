package com.mylife.ai.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mylife.ai.domain.model.ElasticityType
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.domain.model.TaskType

@Entity(
    tableName = "study_sessions",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = ChapterEntity::class,
            parentColumns = ["id"],
            childColumns = ["chapterId"],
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
        Index(value = ["dateKey"]),
        Index(value = ["status"]),
        Index(value = ["plannedStartMillis"]),
        Index(value = ["subjectId"]),
        Index(value = ["chapterId"]),
        Index(value = ["topicId"]),
        Index(value = ["isDefaultTemplate"])
    ]
)
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val dateKey: String,
    val taskType: TaskType = TaskType.STUDY,
    val elasticityType: ElasticityType = ElasticityType.FLEXIBLE,
    val priorityScore: Int = 50,
    val subjectId: Long? = null,
    val chapterId: Long? = null,
    val topicId: Long? = null,
    val plannedStartMillis: Long,
    val plannedEndMillis: Long,
    val plannedDurationMinutes: Int,
    val actualStartMillis: Long? = null,
    val actualEndMillis: Long? = null,
    val actualDurationMinutes: Int = 0,
    val actualDurationSeconds: Long = 0L,
    val status: SessionStatus = SessionStatus.UPCOMING,
    val isHybridMode: Boolean = false,
    val isDefaultTemplate: Boolean = false,
    val myTimeNote: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sub_tasks",
    foreignKeys = [
        ForeignKey(
            entity = StudySessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["sessionId"]),
        Index(value = ["orderIndex"])
    ]
)
data class SubTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val title: String,
    val plannedStartMillis: Long,
    val plannedEndMillis: Long,
    val actualStartMillis: Long? = null,
    val actualEndMillis: Long? = null,
    val status: SessionStatus = SessionStatus.UPCOMING,
    val note: String = "",
    val orderIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "time_bank_entries",
    indices = [
        Index(value = ["dateKey"]),
        Index(value = ["createdAt"])
    ]
)
data class TimeBankEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateKey: String,
    val minutesDelta: Int, // +ve = saved/deposit, -ve = used/withdraw
    val reason: String,
    val sessionId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

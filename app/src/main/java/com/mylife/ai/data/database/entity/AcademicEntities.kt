package com.mylife.ai.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mylife.ai.domain.model.MistakeType
import com.mylife.ai.domain.model.NoteCategory

@Entity(
    tableName = "subjects",
    indices = [
        Index(value = ["name"]),
        Index(value = ["orderIndex"])
    ]
)
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val colorHex: String = "#A855F7",
    val iconName: String = "Book",
    val examImportance: Int = 50,
    val personalWeakness: Int = 50,
    val targetCompletionMillis: Long? = null,
    val examTags: String = "",
    val orderIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chapters",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["subjectId"]),
        Index(value = ["orderIndex"])
    ]
)
data class ChapterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val subjectId: Long,
    val name: String,
    val orderIndex: Int = 0,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "study_parts",
    foreignKeys = [
        ForeignKey(
            entity = ChapterEntity::class,
            parentColumns = ["id"],
            childColumns = ["chapterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["chapterId"]),
        Index(value = ["orderIndex"])
    ]
)
data class StudyPartEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val chapterId: Long,
    val name: String,
    val orderIndex: Int = 0,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "topics",
    foreignKeys = [
        ForeignKey(
            entity = StudyPartEntity::class,
            parentColumns = ["id"],
            childColumns = ["partId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ChapterEntity::class,
            parentColumns = ["id"],
            childColumns = ["chapterId"],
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
        Index(value = ["partId"]),
        Index(value = ["chapterId"]),
        Index(value = ["subjectId"]),
        Index(value = ["nextRevisionAt"]),
        Index(value = ["orderIndex"])
    ]
)
data class TopicEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val partId: Long,
    val chapterId: Long,
    val subjectId: Long,
    val title: String,
    val understandingScore: Int = 0,
    val recallScore: Int = 0,
    val practiceScore: Int = 0,
    val retentionScore: Int = 0,
    val difficultyLevel: Int = 50,
    val totalTimeSpentMinutes: Int = 0,
    val practiceQuestionsSolved: Int = 0,
    val notes: String = "",
    val isCompleted: Boolean = false,
    val lastStudiedAt: Long? = null,
    val nextRevisionAt: Long? = null,
    val prerequisiteTopicId: Long? = null,
    val orderIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "study_notes",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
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
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["subjectId"]),
        Index(value = ["chapterId"]),
        Index(value = ["topicId"]),
        Index(value = ["category"])
    ]
)
data class StudyNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val subjectId: Long,
    val chapterId: Long? = null,
    val topicId: Long,
    val category: NoteCategory = NoteCategory.GENERAL_NOTE,
    val title: String,
    val content: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "weakness_mistakes",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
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
        Index(value = ["subjectId"]),
        Index(value = ["chapterId"]),
        Index(value = ["topicId"]),
        Index(value = ["mistakeType"]),
        Index(value = ["isResolved"])
    ]
)
data class MistakeLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val subjectId: Long,
    val chapterId: Long? = null,
    val topicId: Long? = null,
    val mistakeType: MistakeType = MistakeType.CONCEPTUAL_ERROR,
    val description: String,
    val correctExplanation: String = "",
    val repetitionCount: Int = 1,
    val isResolved: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

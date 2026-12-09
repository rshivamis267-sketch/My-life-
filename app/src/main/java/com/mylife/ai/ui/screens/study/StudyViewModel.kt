package com.mylife.ai.ui.screens.study

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.ai.data.repository.MyLifeRepository
import com.mylife.ai.domain.model.MistakeType
import com.mylife.ai.domain.model.NoteCategory
import com.mylife.ai.domain.model.StudyVaultData
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StudyViewModel(
    private val repository: MyLifeRepository
) : ViewModel() {

    val vaultData: StateFlow<StudyVaultData> = repository
        .observeStudyVaultData()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = StudyVaultData()
        )

    fun saveSubject(
        id: Long?,
        name: String,
        colorHex: String,
        examImportance: Int,
        personalWeakness: Int,
        examTags: String,
        targetCompletionMillis: Long?,
        onDone: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.createOrUpdateSubject(
                id = id,
                name = name,
                colorHex = colorHex,
                examImportance = examImportance,
                personalWeakness = personalWeakness,
                examTags = examTags,
                targetCompletionMillis = targetCompletionMillis
            )
            result.fold(
                onSuccess = {
                    onDone(if (id == null) "Subject \"$name\" added." else "Subject \"$name\" updated.")
                },
                onFailure = { err ->
                    onDone(err.message ?: "Could not save subject.")
                }
            )
        }
    }

    fun deleteSubject(subjectId: Long, subjectName: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repository.deleteSubject(subjectId)
            onDone("Deleted subject \"$subjectName\" and its child records.")
        }
    }

    fun reorderSubject(subjectId: Long, moveUp: Boolean) {
        viewModelScope.launch { repository.reorderSubject(subjectId, moveUp) }
    }

    fun saveChapter(id: Long?, subjectId: Long, name: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val result = repository.createOrUpdateChapter(id = id, subjectId = subjectId, name = name)
            result.fold(
                onSuccess = {
                    onDone(if (id == null) "Chapter \"$name\" added." else "Chapter \"$name\" updated.")
                },
                onFailure = { err -> onDone(err.message ?: "Could not save chapter.") }
            )
        }
    }

    fun toggleChapterCompleted(chapterId: Long) {
        viewModelScope.launch { repository.toggleChapterCompleted(chapterId) }
    }

    fun deleteChapter(chapterId: Long, chapterName: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repository.deleteChapter(chapterId)
            onDone("Deleted chapter \"$chapterName\".")
        }
    }

    fun reorderChapter(subjectId: Long, chapterId: Long, moveUp: Boolean) {
        viewModelScope.launch { repository.reorderChapter(subjectId, chapterId, moveUp) }
    }

    fun savePart(id: Long?, chapterId: Long, name: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val result = repository.createOrUpdatePart(id = id, chapterId = chapterId, name = name)
            result.fold(
                onSuccess = {
                    onDone(if (id == null) "Part \"$name\" added." else "Part \"$name\" updated.")
                },
                onFailure = { err -> onDone(err.message ?: "Could not save part.") }
            )
        }
    }

    fun togglePartCompleted(partId: Long) {
        viewModelScope.launch { repository.togglePartCompleted(partId) }
    }

    fun deletePart(partId: Long, partName: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repository.deletePart(partId)
            onDone("Deleted part \"$partName\".")
        }
    }

    fun reorderPart(chapterId: Long, partId: Long, moveUp: Boolean) {
        viewModelScope.launch { repository.reorderPart(chapterId, partId, moveUp) }
    }

    fun saveTopic(
        id: Long?,
        subjectId: Long,
        chapterId: Long,
        partId: Long,
        title: String,
        difficultyLevel: Int,
        onDone: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.createOrUpdateTopic(
                id = id,
                subjectId = subjectId,
                chapterId = chapterId,
                partId = partId,
                title = title,
                difficultyLevel = difficultyLevel
            )
            result.fold(
                onSuccess = {
                    onDone(if (id == null) "Topic \"$title\" added." else "Topic \"$title\" updated.")
                },
                onFailure = { err -> onDone(err.message ?: "Could not save topic.") }
            )
        }
    }

    fun deleteTopic(topicId: Long, topicTitle: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repository.deleteTopic(topicId)
            onDone("Deleted topic \"$topicTitle\".")
        }
    }

    fun reorderTopic(partId: Long, topicId: Long, moveUp: Boolean) {
        viewModelScope.launch { repository.reorderTopic(partId, topicId, moveUp) }
    }

    fun submitLearningReview(
        topicId: Long,
        understandingScore: Int,
        recallScore: Int,
        practiceScore: Int,
        retentionScore: Int,
        difficultyLevel: Int,
        addedPracticeQuestions: Int,
        addedStudyMinutes: Int,
        markCompleted: Boolean,
        scheduleRevision: Boolean,
        onDone: (String) -> Unit
    ) {
        viewModelScope.launch {
            repository.saveTopicLearningReview(
                topicId = topicId,
                understandingScore = understandingScore,
                recallScore = recallScore,
                practiceScore = practiceScore,
                retentionScore = retentionScore,
                difficultyLevel = difficultyLevel,
                addedPracticeQuestions = addedPracticeQuestions,
                addedStudyMinutes = addedStudyMinutes,
                markCompleted = markCompleted,
                scheduleRevision = scheduleRevision
            )
            onDone(
                if (scheduleRevision) "Learning review saved & Day+1 revision scheduled."
                else "Learning review saved."
            )
        }
    }

    fun saveNote(
        id: Long?,
        subjectId: Long,
        chapterId: Long?,
        topicId: Long,
        category: NoteCategory,
        title: String,
        content: String,
        onDone: (String) -> Unit
    ) {
        viewModelScope.launch {
            repository.saveNote(
                id = id,
                subjectId = subjectId,
                chapterId = chapterId,
                topicId = topicId,
                category = category,
                title = title,
                content = content
            )
            onDone(if (id == null) "${category.label} saved." else "Note updated.")
        }
    }

    fun deleteNote(noteId: Long, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repository.deleteNote(noteId)
            onDone("Note deleted.")
        }
    }

    fun saveMistake(
        id: Long?,
        subjectId: Long,
        chapterId: Long?,
        topicId: Long?,
        mistakeType: MistakeType,
        description: String,
        correctExplanation: String,
        onDone: (String) -> Unit
    ) {
        viewModelScope.launch {
            repository.saveMistake(
                id = id,
                subjectId = subjectId,
                chapterId = chapterId,
                topicId = topicId,
                mistakeType = mistakeType,
                description = description,
                correctExplanation = correctExplanation
            )
            onDone(if (id == null) "Mistake logged to Weakness Log." else "Mistake updated.")
        }
    }

    fun repeatMistake(mistakeId: Long, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repository.incrementMistakeRepetition(mistakeId)
            onDone("Mistake repetition count incremented.")
        }
    }

    fun toggleMistakeResolved(mistakeId: Long, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repository.toggleMistakeResolved(mistakeId)
            onDone("Mistake status updated.")
        }
    }

    fun deleteMistake(mistakeId: Long, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repository.deleteMistake(mistakeId)
            onDone("Mistake removed from Weakness Log.")
        }
    }
}

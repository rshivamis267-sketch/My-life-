package com.mylife.ai.ui.screens.timetable

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.ai.data.database.entity.StudySessionEntity
import com.mylife.ai.data.database.entity.UserSettingsEntity
import com.mylife.ai.data.repository.MyLifeRepository
import com.mylife.ai.domain.model.ElasticityType
import com.mylife.ai.domain.model.ScheduleConflict
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.domain.model.SubTaskDraft
import com.mylife.ai.domain.model.TaskType
import com.mylife.ai.domain.model.TimetableSessionModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TimetableUiState(
    val allSessions: List<TimetableSessionModel> = emptyList(),
    val settings: UserSettingsEntity = UserSettingsEntity(),
    val subjectNames: List<String> = emptyList()
)

class TimetableViewModel(
    private val repository: MyLifeRepository
) : ViewModel() {

    val todaySessions: StateFlow<List<StudySessionEntity>> = repository
        .observeSessionsForDate()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val uiState: StateFlow<TimetableUiState> = combine(
        repository.observeAllTimetableSessions(),
        repository.observeSettings(),
        repository.observeSubjects()
    ) { sessions, settings, subjects ->
        TimetableUiState(
            allSessions = sessions,
            settings = settings,
            subjectNames = subjects.map { it.name }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TimetableUiState()
    )

    fun checkConflictsAndSave(
        id: Long?,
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
        notes: String,
        forceSave: Boolean = false,
        onConflictsFound: (conflicts: List<ScheduleConflict>, suggestedStartMillis: Long) -> Unit,
        onSaved: (sessionId: Long, savedStartMillis: Long, reminderMinutes: Int, remindersEnabled: Boolean) -> Unit
    ) {
        viewModelScope.launch {
            if (!forceSave) {
                val (conflicts, suggestedStart) = repository.checkSessionConflicts(
                    dateKey = dateKey,
                    startMillis = startMillis,
                    durationMinutes = durationMinutes,
                    taskType = taskType,
                    ignoreSessionId = id
                )
                if (conflicts.isNotEmpty()) {
                    onConflictsFound(conflicts, suggestedStart)
                    return@launch
                }
            }

            val savedId = repository.saveTimetableSession(
                id = id,
                title = title,
                dateKey = dateKey,
                subjectName = subjectName,
                taskType = taskType,
                elasticityType = elasticityType,
                priorityScore = priorityScore,
                startMillis = startMillis,
                durationMinutes = durationMinutes,
                isHybridMode = isHybridMode,
                subTaskDrafts = subTaskDrafts,
                notes = notes
            )
            val currentSettings = uiState.value.settings
            onSaved(
                savedId,
                startMillis,
                currentSettings.preSessionReminderMinutes,
                currentSettings.notificationsEnabled
            )
        }
    }

    fun startSession(sessionId: Long, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repository.startSession(sessionId)
            onDone("Session started.")
        }
    }

    fun pauseSession(sessionId: Long, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repository.pauseSession(sessionId)
            onDone("Session paused.")
        }
    }

    fun resumeSession(sessionId: Long, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repository.resumeSession(sessionId)
            onDone("Session resumed.")
        }
    }

    fun completeWithReview(
        sessionId: Long,
        outcomeStatus: SessionStatus,
        actualMinutes: Int,
        difficulty: Int,
        understanding: Int,
        incompleteReason: String,
        onDone: (String) -> Unit
    ) {
        viewModelScope.launch {
            repository.completeSessionWithReview(
                sessionId = sessionId,
                outcomeStatus = outcomeStatus,
                actualMinutes = actualMinutes,
                difficulty = difficulty,
                understanding = understanding,
                incompleteReason = incompleteReason
            )
            onDone("Session review saved (${outcomeStatus.name.replace("_", " ")}).")
        }
    }

    fun shiftSession(
        sessionId: Long,
        shiftMinutes: Int,
        onShifted: (sessionId: Long, title: String, newStartMillis: Long, reminderMins: Int, enabled: Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.shiftSessionSafely(sessionId, shiftMinutes)
            result.fold(
                onSuccess = { updated ->
                    val s = uiState.value.settings
                    onShifted(
                        updated.id,
                        updated.title,
                        updated.plannedStartMillis,
                        s.preSessionReminderMinutes,
                        s.notificationsEnabled
                    )
                },
                onFailure = { err ->
                    onError(err.message ?: "Could not shift session.")
                }
            )
        }
    }

    fun skipSession(sessionId: Long, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repository.skipSession(sessionId)
            onDone("Session marked skipped.")
        }
    }

    fun deleteSession(sessionId: Long, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
            onDone("Session deleted.")
        }
    }

    fun addSubTask(sessionId: Long, title: String, durationMinutes: Int, note: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repository.addSubTaskToSession(sessionId, title, durationMinutes, note)
            onDone("Subtask \"$title\" added.")
        }
    }

    fun toggleSubTask(subTaskId: Long) {
        viewModelScope.launch {
            repository.toggleSubTaskCompleted(subTaskId)
        }
    }

    fun deleteSubTask(subTaskId: Long, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repository.deleteSubTask(subTaskId)
            onDone("Subtask deleted.")
        }
    }
}

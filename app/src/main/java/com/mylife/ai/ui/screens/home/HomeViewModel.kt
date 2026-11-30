package com.mylife.ai.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.ai.data.database.entity.UserSettingsEntity
import com.mylife.ai.data.repository.MyLifeRepository
import com.mylife.ai.domain.model.ElasticityType
import com.mylife.ai.domain.model.HomeDashboardData
import com.mylife.ai.domain.model.HomeOverview
import com.mylife.ai.domain.model.TaskType
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val overview: HomeOverview = HomeOverview(),
    val dashboard: HomeDashboardData = HomeDashboardData(),
    val settings: UserSettingsEntity = UserSettingsEntity()
)

class HomeViewModel(
    private val repository: MyLifeRepository
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        repository.observeHomeOverview(),
        repository.observeHomeDashboardData(),
        repository.observeSettings()
    ) { overview, dashboard, settings ->
        HomeUiState(
            overview = overview,
            dashboard = dashboard,
            settings = settings
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

    fun addQuickSession(
        title: String,
        subjectName: String,
        startMillis: Long,
        durationMinutes: Int,
        priorityScore: Int,
        taskType: TaskType = TaskType.STUDY,
        elasticityType: ElasticityType = ElasticityType.FLEXIBLE,
        onDone: (String) -> Unit
    ) {
        viewModelScope.launch {
            repository.addQuickStudySession(
                title = title,
                subjectName = subjectName,
                startMillis = startMillis,
                durationMinutes = durationMinutes,
                priorityScore = priorityScore,
                taskType = taskType,
                elasticityType = elasticityType
            )
            onDone("Study session \"$title\" added to today's schedule.")
        }
    }

    fun addQuickTopic(
        subjectName: String,
        chapterName: String,
        topicTitle: String,
        scheduleInitialRevision: Boolean,
        onDone: (String) -> Unit
    ) {
        viewModelScope.launch {
            repository.addQuickTopic(
                subjectName = subjectName,
                chapterName = chapterName,
                topicTitle = topicTitle,
                scheduleInitialRevision = scheduleInitialRevision
            )
            onDone("Topic \"$topicTitle\" saved${if (scheduleInitialRevision) " with Day+1 revision" else ""}.")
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

    fun completeSession(sessionId: Long, partialMinutes: Int? = null, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repository.completeSession(sessionId, partialMinutes)
            onDone(
                if (partialMinutes != null) {
                    "Session marked partially completed (${partialMinutes}m recorded)."
                } else {
                    "Session marked completed."
                }
            )
        }
    }

    fun rescheduleSession(sessionId: Long, shiftMinutes: Int, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repository.rescheduleSession(sessionId, shiftMinutes)
            onDone("Session rescheduled by +${shiftMinutes} minutes.")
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

    fun completeRevision(revisionId: Long, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repository.completeRevision(revisionId)
            onDone("Revision marked completed.")
        }
    }

    fun startFocus(
        title: String,
        durationMinutes: Int,
        studySessionId: Long? = null,
        onDone: (String) -> Unit
    ) {
        viewModelScope.launch {
            repository.startQuickFocus(
                title = title,
                durationMinutes = durationMinutes,
                studySessionId = studySessionId
            )
            onDone("Focus Mode started for $durationMinutes min.")
        }
    }

    fun endFocus(completed: Boolean, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repository.endActiveFocus(
                completed = completed,
                reason = if (completed) "Completed focus goal" else "Ended from Home dashboard"
            )
            onDone(if (completed) "Focus session completed." else "Focus session ended.")
        }
    }

    fun rescueMyDay(onDone: (String) -> Unit) {
        viewModelScope.launch {
            val rescuedCount = repository.rescueMissedSessionsToday()
            if (rescuedCount > 0) {
                onDone("Rescued $rescuedCount overdue flexible session(s) into upcoming slots.")
            } else {
                onDone("No overdue flexible sessions found today. Your schedule is on track.")
            }
        }
    }
}

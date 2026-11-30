package com.mylife.ai.ui.screens.study

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.ai.data.database.entity.SubjectEntity
import com.mylife.ai.data.repository.MyLifeRepository
import com.mylife.ai.domain.model.ProgressOverview
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class StudyUiState(
    val subjects: List<SubjectEntity> = emptyList(),
    val overview: ProgressOverview = ProgressOverview()
)

class StudyViewModel(
    repository: MyLifeRepository
) : ViewModel() {

    val uiState: StateFlow<StudyUiState> = combine(
        repository.observeSubjects(),
        repository.observeProgressOverview()
    ) { subjects, overview ->
        StudyUiState(subjects = subjects, overview = overview)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StudyUiState()
    )
}

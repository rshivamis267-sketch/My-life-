package com.mylife.ai.ui.screens.timetable

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.ai.data.database.entity.StudySessionEntity
import com.mylife.ai.data.repository.MyLifeRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class TimetableViewModel(
    repository: MyLifeRepository
) : ViewModel() {

    val todaySessions: StateFlow<List<StudySessionEntity>> = repository
        .observeSessionsForDate()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )
}

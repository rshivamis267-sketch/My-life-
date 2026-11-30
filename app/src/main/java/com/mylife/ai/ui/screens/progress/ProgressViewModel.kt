package com.mylife.ai.ui.screens.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.ai.data.repository.MyLifeRepository
import com.mylife.ai.domain.model.ProgressOverview
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class ProgressViewModel(
    repository: MyLifeRepository
) : ViewModel() {

    val overview: StateFlow<ProgressOverview> = repository
        .observeProgressOverview()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ProgressOverview()
        )
}

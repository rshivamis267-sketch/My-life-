package com.mylife.ai.ui.screens.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.ai.data.repository.AnalyticsRepository
import com.mylife.ai.data.repository.FullProgressAnalytics
import com.mylife.ai.data.repository.MyLifeRepository
import com.mylife.ai.domain.model.ProgressOverview
import com.mylife.ai.domain.usecase.SessionAutopsyFactor
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProgressViewModel(
    repository: MyLifeRepository,
    private val analyticsRepository: AnalyticsRepository
) : ViewModel() {

    val overview: StateFlow<ProgressOverview> = repository
        .observeProgressOverview()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ProgressOverview()
        )

    val analytics: StateFlow<FullProgressAnalytics> = analyticsRepository
        .observeFullAnalytics()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = FullProgressAnalytics()
        )

    fun submitAutopsy(
        sessionId: Long,
        factors: List<SessionAutopsyFactor>,
        customNote: String,
        onDone: (String) -> Unit
    ) {
        viewModelScope.launch {
            analyticsRepository.recordSessionAutopsy(sessionId, factors, customNote)
            onDone("Session autopsy recorded to improve future planning.")
        }
    }
}

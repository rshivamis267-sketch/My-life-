package com.mylife.ai.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.ai.data.database.entity.UserSettingsEntity
import com.mylife.ai.data.repository.MyLifeRepository
import com.mylife.ai.domain.model.HomeOverview
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val overview: HomeOverview = HomeOverview(),
    val settings: UserSettingsEntity = UserSettingsEntity()
)

class HomeViewModel(
    repository: MyLifeRepository
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        repository.observeHomeOverview(),
        repository.observeSettings()
    ) { overview, settings ->
        HomeUiState(overview = overview, settings = settings)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )
}

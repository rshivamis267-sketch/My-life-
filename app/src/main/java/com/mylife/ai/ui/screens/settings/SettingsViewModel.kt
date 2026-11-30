package com.mylife.ai.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.ai.data.database.entity.UserSettingsEntity
import com.mylife.ai.data.repository.MyLifeRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val repository: MyLifeRepository
) : ViewModel() {

    val settings: StateFlow<UserSettingsEntity> = repository
        .observeSettings()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserSettingsEntity()
        )

    fun adjustDailyGoalMinutes(deltaMinutes: Int) {
        val current = settings.value
        val updated = (current.dailyStudyGoalMinutes + deltaMinutes).coerceIn(30, 960)
        persist(current.copy(dailyStudyGoalMinutes = updated))
    }

    fun adjustDailyAvailableHours(deltaHours: Int) {
        val current = settings.value
        val updated = (current.dailyAvailableHours + deltaHours).coerceIn(1, 18)
        persist(current.copy(dailyAvailableHours = updated))
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        persist(settings.value.copy(notificationsEnabled = enabled))
    }

    fun setGreetingsEnabled(enabled: Boolean) {
        persist(settings.value.copy(greetingsEnabled = enabled))
    }

    fun setFocusSilenceNotifications(enabled: Boolean) {
        persist(settings.value.copy(focusSilenceNotifications = enabled))
    }

    fun setCloudAiEnabled(enabled: Boolean) {
        persist(settings.value.copy(cloudAiEnabled = enabled))
    }

    private fun persist(updated: UserSettingsEntity) {
        viewModelScope.launch {
            repository.saveSettings(updated)
        }
    }
}

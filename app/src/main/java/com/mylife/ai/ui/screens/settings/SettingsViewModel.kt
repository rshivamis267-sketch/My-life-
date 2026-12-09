package com.mylife.ai.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.ai.ai.AiProvider
import com.mylife.ai.ai.AiProviderConfig
import com.mylife.ai.data.database.entity.UserSettingsEntity
import com.mylife.ai.data.local.BackupPreview
import com.mylife.ai.data.local.LocalBackupManager
import com.mylife.ai.data.repository.MyLifeRepository
import com.mylife.ai.utils.DateTimeUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

class SettingsViewModel(
    private val repository: MyLifeRepository,
    private val backupManager: LocalBackupManager,
    private val aiProvider: AiProvider
) : ViewModel() {

    val settings: StateFlow<UserSettingsEntity> = repository
        .observeSettings()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserSettingsEntity()
        )

    private val _aiConfig = MutableStateFlow(aiProvider.getConfig())
    val aiConfig: StateFlow<AiProviderConfig> = _aiConfig.asStateFlow()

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

    fun updateSleepSchedule(wakeHour24: Int, wakeMinute: Int, sleepHour24: Int, sleepMinute: Int, onDone: (String) -> Unit) {
        val wakeStr = String.format(Locale.US, "%02d:%02d", wakeHour24.coerceIn(0, 23), wakeMinute.coerceIn(0, 59))
        val sleepStr = String.format(Locale.US, "%02d:%02d", sleepHour24.coerceIn(0, 23), sleepMinute.coerceIn(0, 59))
        persist(settings.value.copy(wakeUpTime = wakeStr, sleepTime = sleepStr))
        onDone("Sleep window saved (Wake $wakeStr • Sleep $sleepStr).")
    }

    fun setPreSessionReminderMinutes(minutes: Int) {
        persist(settings.value.copy(preSessionReminderMinutes = minutes.coerceIn(1, 30)))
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
        val currentAi = _aiConfig.value
        aiProvider.saveConfig(
            cloudEnabled = enabled,
            endpointUrl = currentAi.endpointUrl,
            modelName = currentAi.modelName,
            apiKey = null
        )
        _aiConfig.value = aiProvider.getConfig()
        persist(settings.value.copy(cloudAiEnabled = enabled))
    }

    fun saveAiProviderSettings(
        cloudEnabled: Boolean,
        endpointUrl: String,
        modelName: String,
        newApiKey: String?,
        onDone: (String) -> Unit
    ) {
        aiProvider.saveConfig(
            cloudEnabled = cloudEnabled,
            endpointUrl = endpointUrl,
            modelName = modelName,
            apiKey = newApiKey
        )
        _aiConfig.value = aiProvider.getConfig()
        persist(settings.value.copy(cloudAiEnabled = cloudEnabled))
        onDone(
            if (cloudEnabled) "Optional Cloud AI settings saved locally."
            else "Cloud AI disabled. Offline-first mode active."
        )
    }

    fun clearAiApiKey(onDone: (String) -> Unit) {
        aiProvider.clearApiKey()
        _aiConfig.value = aiProvider.getConfig()
        persist(settings.value.copy(cloudAiEnabled = false))
        onDone("Stored API key cleared permanently.")
    }

    fun exportBackupJson(
        onReady: (jsonContent: String, suggestedFileName: String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            runCatching { backupManager.exportToJson() }
                .onSuccess { json ->
                    val name = "MYLIFE_AI_Backup_${DateTimeUtils.todayDateKey()}.json"
                    onReady(json, name)
                }
                .onFailure { err ->
                    onError(err.message ?: "Backup export failed.")
                }
        }
    }

    fun validateBackupJson(rawJson: String): Result<BackupPreview> =
        backupManager.validateBackupJson(rawJson)

    fun restoreFromValidatedJson(
        rawJson: String,
        onSuccess: (BackupPreview) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            backupManager.restoreFromValidatedJson(rawJson)
                .onSuccess { preview -> onSuccess(preview) }
                .onFailure { err -> onError(err.message ?: "Restore failed.") }
        }
    }

    fun resetApplicationData(onDone: (String) -> Unit) {
        viewModelScope.launch {
            backupManager.resetApplicationData()
            aiProvider.clearApiKey()
            _aiConfig.value = aiProvider.getConfig()
            onDone("All local application data has been reset cleanly.")
        }
    }

    private fun persist(updated: UserSettingsEntity) {
        viewModelScope.launch {
            repository.saveSettings(updated)
        }
    }
}

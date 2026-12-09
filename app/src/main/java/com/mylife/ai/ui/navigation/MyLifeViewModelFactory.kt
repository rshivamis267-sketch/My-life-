package com.mylife.ai.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.mylife.ai.data.local.AppContainer
import com.mylife.ai.ui.screens.home.HomeViewModel
import com.mylife.ai.ui.screens.mentor.AiMentorViewModel
import com.mylife.ai.ui.screens.progress.ProgressViewModel
import com.mylife.ai.ui.screens.revision.RevisionViewModel
import com.mylife.ai.ui.screens.settings.SettingsViewModel
import com.mylife.ai.ui.screens.study.StudyViewModel
import com.mylife.ai.ui.screens.timetable.TimetableViewModel

class MyLifeViewModelFactory(
    private val container: AppContainer
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(HomeViewModel::class.java) ->
                HomeViewModel(container.repository, container.focusRepository) as T
            modelClass.isAssignableFrom(TimetableViewModel::class.java) ->
                TimetableViewModel(container.repository) as T
            modelClass.isAssignableFrom(StudyViewModel::class.java) ->
                StudyViewModel(container.repository) as T
            modelClass.isAssignableFrom(AiMentorViewModel::class.java) ->
                AiMentorViewModel(container.schedulerRepository, container.aiProvider) as T
            modelClass.isAssignableFrom(RevisionViewModel::class.java) ->
                RevisionViewModel(container.revisionRepository) as T
            modelClass.isAssignableFrom(ProgressViewModel::class.java) ->
                ProgressViewModel(container.repository, container.analyticsRepository) as T
            modelClass.isAssignableFrom(SettingsViewModel::class.java) ->
                SettingsViewModel(container.repository, container.backupManager, container.aiProvider) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

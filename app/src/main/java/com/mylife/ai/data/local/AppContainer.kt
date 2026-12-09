package com.mylife.ai.data.local

import android.content.Context
import com.mylife.ai.ai.AiProvider
import com.mylife.ai.ai.HybridAiProvider
import com.mylife.ai.data.database.MyLifeDatabase
import com.mylife.ai.data.repository.AnalyticsRepository
import com.mylife.ai.data.repository.FocusRepository
import com.mylife.ai.data.repository.MyLifeRepository
import com.mylife.ai.data.repository.RevisionRepository
import com.mylife.ai.data.repository.SchedulerRepository

class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val database: MyLifeDatabase by lazy {
        MyLifeDatabase.getInstance(appContext)
    }

    val repository: MyLifeRepository by lazy {
        MyLifeRepository(
            studyDao = database.studyDao(),
            sessionDao = database.sessionDao(),
            trackingDao = database.trackingDao(),
            settingsDao = database.settingsDao()
        )
    }

    val schedulerRepository: SchedulerRepository by lazy {
        SchedulerRepository(
            studyDao = database.studyDao(),
            sessionDao = database.sessionDao(),
            trackingDao = database.trackingDao(),
            settingsDao = database.settingsDao()
        )
    }

    val focusRepository: FocusRepository by lazy {
        FocusRepository(
            trackingDao = database.trackingDao()
        )
    }

    val revisionRepository: RevisionRepository by lazy {
        RevisionRepository(
            context = appContext,
            studyDao = database.studyDao(),
            trackingDao = database.trackingDao()
        )
    }

    val analyticsRepository: AnalyticsRepository by lazy {
        AnalyticsRepository(
            studyDao = database.studyDao(),
            sessionDao = database.sessionDao(),
            trackingDao = database.trackingDao()
        )
    }

    val backupManager: LocalBackupManager by lazy {
        LocalBackupManager(database = database)
    }

    val aiProvider: AiProvider by lazy {
        HybridAiProvider(context = appContext)
    }
}

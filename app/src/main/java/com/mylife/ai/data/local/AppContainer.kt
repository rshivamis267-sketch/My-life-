package com.mylife.ai.data.local

import android.content.Context
import com.mylife.ai.data.database.MyLifeDatabase
import com.mylife.ai.data.repository.FocusRepository
import com.mylife.ai.data.repository.MyLifeRepository
import com.mylife.ai.data.repository.SchedulerRepository

class AppContainer(context: Context) {

    val database: MyLifeDatabase by lazy {
        MyLifeDatabase.getInstance(context)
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
}

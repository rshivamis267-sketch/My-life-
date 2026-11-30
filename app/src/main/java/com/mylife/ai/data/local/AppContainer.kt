package com.mylife.ai.data.local

import android.content.Context
import com.mylife.ai.data.database.MyLifeDatabase
import com.mylife.ai.data.repository.MyLifeRepository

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
}

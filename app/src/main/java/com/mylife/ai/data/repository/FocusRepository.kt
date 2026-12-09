package com.mylife.ai.data.repository

import com.mylife.ai.data.database.dao.TrackingDao
import com.mylife.ai.data.database.entity.FocusSessionEntity
import kotlinx.coroutines.flow.Flow

class FocusRepository(
    private val trackingDao: TrackingDao
) {

    fun observeFocusHistory(limit: Int = 30): Flow<List<FocusSessionEntity>> =
        trackingDao.observeFocusHistory(limit)

    fun observeActiveFocus(): Flow<FocusSessionEntity?> =
        trackingDao.observeActiveFocusSession()
}

package com.mylife.ai.data.database

import androidx.room.TypeConverter
import com.mylife.ai.domain.model.ElasticityType
import com.mylife.ai.domain.model.FocusState
import com.mylife.ai.domain.model.RecallRating
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.domain.model.TaskType

class Converters {

    @TypeConverter
    fun fromTaskType(value: TaskType): String = value.name

    @TypeConverter
    fun toTaskType(value: String): TaskType =
        runCatching { TaskType.valueOf(value) }.getOrDefault(TaskType.STUDY)

    @TypeConverter
    fun fromSessionStatus(value: SessionStatus): String = value.name

    @TypeConverter
    fun toSessionStatus(value: String): SessionStatus =
        runCatching { SessionStatus.valueOf(value) }.getOrDefault(SessionStatus.UPCOMING)

    @TypeConverter
    fun fromElasticityType(value: ElasticityType): String = value.name

    @TypeConverter
    fun toElasticityType(value: String): ElasticityType =
        runCatching { ElasticityType.valueOf(value) }.getOrDefault(ElasticityType.FLEXIBLE)

    @TypeConverter
    fun fromRecallRating(value: RecallRating?): String? = value?.name

    @TypeConverter
    fun toRecallRating(value: String?): RecallRating? =
        value?.let { runCatching { RecallRating.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromFocusState(value: FocusState): String = value.name

    @TypeConverter
    fun toFocusState(value: String): FocusState =
        runCatching { FocusState.valueOf(value) }.getOrDefault(FocusState.ACTIVE)
}

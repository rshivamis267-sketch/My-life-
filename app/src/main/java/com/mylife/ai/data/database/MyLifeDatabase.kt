package com.mylife.ai.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mylife.ai.data.database.dao.SessionDao
import com.mylife.ai.data.database.dao.SettingsDao
import com.mylife.ai.data.database.dao.StudyDao
import com.mylife.ai.data.database.dao.TrackingDao
import com.mylife.ai.data.database.entity.ChapterEntity
import com.mylife.ai.data.database.entity.DailyStatisticsEntity
import com.mylife.ai.data.database.entity.FocusSessionEntity
import com.mylife.ai.data.database.entity.RevisionTaskEntity
import com.mylife.ai.data.database.entity.StudyPartEntity
import com.mylife.ai.data.database.entity.StudySessionEntity
import com.mylife.ai.data.database.entity.SubjectEntity
import com.mylife.ai.data.database.entity.SubTaskEntity
import com.mylife.ai.data.database.entity.TopicEntity
import com.mylife.ai.data.database.entity.UserSettingsEntity

@Database(
    entities = [
        SubjectEntity::class,
        ChapterEntity::class,
        StudyPartEntity::class,
        TopicEntity::class,
        StudySessionEntity::class,
        SubTaskEntity::class,
        RevisionTaskEntity::class,
        FocusSessionEntity::class,
        UserSettingsEntity::class,
        DailyStatisticsEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class MyLifeDatabase : RoomDatabase() {

    abstract fun studyDao(): StudyDao
    abstract fun sessionDao(): SessionDao
    abstract fun trackingDao(): TrackingDao
    abstract fun settingsDao(): SettingsDao

    companion object {
        private const val DATABASE_NAME = "mylife_ai.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE study_sessions ADD COLUMN actualDurationSeconds INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "UPDATE study_sessions SET actualDurationSeconds = actualDurationMinutes * 60 " +
                        "WHERE actualDurationSeconds = 0 AND actualDurationMinutes > 0"
                )
            }
        }

        @Volatile
        private var INSTANCE: MyLifeDatabase? = null

        fun getInstance(context: Context): MyLifeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MyLifeDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

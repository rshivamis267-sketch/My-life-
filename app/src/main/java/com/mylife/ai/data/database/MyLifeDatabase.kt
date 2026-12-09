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
import com.mylife.ai.data.database.entity.MistakeLogEntity
import com.mylife.ai.data.database.entity.RevisionTaskEntity
import com.mylife.ai.data.database.entity.StudyNoteEntity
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
        StudyNoteEntity::class,
        MistakeLogEntity::class,
        StudySessionEntity::class,
        SubTaskEntity::class,
        RevisionTaskEntity::class,
        FocusSessionEntity::class,
        UserSettingsEntity::class,
        DailyStatisticsEntity::class
    ],
    version = 4,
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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE subjects ADD COLUMN examTags TEXT NOT NULL DEFAULT ''"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_notes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `subjectId` INTEGER NOT NULL,
                        `chapterId` INTEGER,
                        `topicId` INTEGER NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`subjectId`) REFERENCES `subjects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`chapterId`) REFERENCES `chapters`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
                        FOREIGN KEY(`topicId`) REFERENCES `topics`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_notes_subjectId` ON `study_notes` (`subjectId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_notes_chapterId` ON `study_notes` (`chapterId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_notes_topicId` ON `study_notes` (`topicId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_notes_category` ON `study_notes` (`category`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `weakness_mistakes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `subjectId` INTEGER NOT NULL,
                        `chapterId` INTEGER,
                        `topicId` INTEGER,
                        `mistakeType` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `correctExplanation` TEXT NOT NULL,
                        `repetitionCount` INTEGER NOT NULL,
                        `isResolved` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`subjectId`) REFERENCES `subjects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`chapterId`) REFERENCES `chapters`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
                        FOREIGN KEY(`topicId`) REFERENCES `topics`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_weakness_mistakes_subjectId` ON `weakness_mistakes` (`subjectId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_weakness_mistakes_chapterId` ON `weakness_mistakes` (`chapterId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_weakness_mistakes_topicId` ON `weakness_mistakes` (`topicId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_weakness_mistakes_mistakeType` ON `weakness_mistakes` (`mistakeType`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_weakness_mistakes_isResolved` ON `weakness_mistakes` (`isResolved`)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE topics ADD COLUMN prerequisiteTopicId INTEGER")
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
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE study_sessions ADD COLUMN isDefaultTemplate INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE study_sessions ADD COLUMN myTimeNote TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_sessions_isDefaultTemplate` ON `study_sessions` (`isDefaultTemplate`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `time_bank_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `minutesDelta` INTEGER NOT NULL,
                        `reason` TEXT NOT NULL,
                        `sessionId` INTEGER,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_time_bank_entries_dateKey` ON `time_bank_entries` (`dateKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_time_bank_entries_createdAt` ON `time_bank_entries` (`createdAt`)")
            }
        }

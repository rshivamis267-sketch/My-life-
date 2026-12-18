@Query("SELECT * FROM study_sessions WHERE isDefaultTemplate = 1 ORDER BY plannedStartMillis ASC")
    fun observeDefaultTemplateSessions(): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions WHERE isDefaultTemplate = 1 ORDER BY plannedStartMillis ASC")
    suspend fun getDefaultTemplateSessionsOnce(): List<StudySessionEntity>

    @Query("SELECT COUNT(*) FROM study_sessions WHERE dateKey = :dateKey AND isDefaultTemplate = 0")
    suspend fun countNonTemplateSessionsForDate(dateKey: String): Int

    @Query("SELECT COALESCE(SUM(minutesDelta), 0) FROM time_bank_entries")
    fun observeTimeBankBalanceMinutes(): Flow<Int>

    @Query("SELECT * FROM time_bank_entries ORDER BY createdAt DESC LIMIT 50")
    fun observeTimeBankEntries(): Flow<List<TimeBankEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimeBankEntry(entry: TimeBankEntryEntity): Long

    @Delete
    suspend fun deleteTimeBankEntry(entry: TimeBankEntryEntity)

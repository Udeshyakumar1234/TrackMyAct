package com.example.habit.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackerDao {
    @Upsert
    suspend fun save(row: HabitGroup)

    @Query("SELECT * FROM HabitGroup ORDER BY sortOrder, id")
    fun observeHabitGroup(): Flow<List<HabitGroup>>

    @Upsert
    suspend fun save(row: Habit)

    @Query("SELECT * FROM Habit ORDER BY id")
    fun observeHabit(): Flow<List<Habit>>

    @Upsert
    suspend fun save(row: DayProgress)

    @Query("SELECT * FROM DayProgress ORDER BY habitId")
    fun observeDayProgress(): Flow<List<DayProgress>>
    @Query("SELECT * FROM DayProgress WHERE epochDay=:day")
    fun manualDay(day: Long): Flow<List<DayProgress>>

    @Upsert
    suspend fun save(row: HealthDaily)

    @Query("SELECT * FROM HealthDaily ORDER BY epochDay")
    fun observeHealthDaily(): Flow<List<HealthDaily>>

    @Upsert
    suspend fun save(row: ExerciseSessionEntity)

    @Query("SELECT * FROM ExerciseSessionEntity ORDER BY hcId")
    fun observeExerciseSessionEntity(): Flow<List<ExerciseSessionEntity>>

    @Upsert
    suspend fun save(row: SleepSessionEntity)

    @Query("SELECT * FROM SleepSessionEntity ORDER BY hcId")
    fun observeSleepSessionEntity(): Flow<List<SleepSessionEntity>>

    @Upsert
    suspend fun save(row: ProductiveApp)

    @Query("SELECT * FROM ProductiveApp ORDER BY packageName")
    fun observeProductiveApp(): Flow<List<ProductiveApp>>

    @Upsert
    suspend fun save(row: AppUsageDaily)

    @Query("SELECT * FROM AppUsageDaily ORDER BY epochDay")
    fun observeAppUsageDaily(): Flow<List<AppUsageDaily>>

    @Upsert
    suspend fun save(row: FocusMode)

    @Query("SELECT * FROM FocusMode ORDER BY id")
    fun observeFocusMode(): Flow<List<FocusMode>>

    @Upsert
    suspend fun save(row: ModeSession)

    @Query("SELECT * FROM ModeSession ORDER BY startTs, id")
    fun observeModeSession(): Flow<List<ModeSession>>

    @androidx.room.Insert
    suspend fun insertMode(mode: FocusMode): Long

    @androidx.room.Insert
    suspend fun insertSession(session: ModeSession): Long

    @Query("SELECT * FROM FocusMode WHERE uuid=:uuid LIMIT 1")
    suspend fun mode(uuid: String): FocusMode?

    @Query("SELECT * FROM FocusMode WHERE id=:id")
    suspend fun modeById(id: Long): FocusMode?

    @Query("SELECT * FROM ModeSession WHERE endTs IS NULL LIMIT 1")
    suspend fun running(): ModeSession?
 
    @Query("SELECT * FROM ModeSession ORDER BY id DESC LIMIT 1")
    suspend fun latestSession(): ModeSession?

    @androidx.room.Delete
    suspend fun dropContinuation(session: ModeSession)

    @Query("SELECT * FROM Habit WHERE type='MODE_TIME'")
    suspend fun modeHabits(): List<Habit>

    @Query("SELECT * FROM ModeSession WHERE modeId=:id AND startTs >= :first AND startTs < :until")
    suspend fun modeRange(id: Long,first: Long,until: Long): List<ModeSession>

    @Query("SELECT * FROM ModeSession WHERE modeId=:id AND endTs=:end AND endReason='MIDNIGHT_SPLIT' LIMIT 1")
    suspend fun previousSlice(id: Long,end: Long): ModeSession?

    @Upsert
    suspend fun save(row: CheckInNote)

    @Query("SELECT * FROM CheckInNote ORDER BY id")
    fun observeCheckInNote(): Flow<List<CheckInNote>>
    @Query("SELECT * FROM CheckInNote WHERE epochDay=:day ORDER BY id")
    fun notesOn(day: Long): Flow<List<CheckInNote>>

    @Query("SELECT * FROM Habit WHERE type = 'APP_USAGE'")
    suspend fun usageHabits(): List<Habit>

    @Query("DELETE FROM ProductiveApp WHERE packageName=:pkg AND enabled=0")
    suspend fun deletePaused(pkg: String): Int

    @Query("DELETE FROM AppUsageDaily WHERE packageName=:pkg")
    suspend fun deleteUsageHistory(pkg: String)

    @Query("UPDATE CheckInNote SET habitId=0 WHERE habitId=:id")
    suspend fun makeNotesPersonal(id: Long)

    @Query("DELETE FROM DayProgress WHERE habitId=:id")
    suspend fun deleteProgressForHabit(id: Long)

    @Query("DELETE FROM Habit WHERE id=:id AND type='APP_USAGE'")
    suspend fun deleteUsageHabit(id: Long)

    @Query("SELECT * FROM ProductiveApp WHERE enabled = 1")
    suspend fun enabledApps(): List<ProductiveApp>

    @Query("SELECT * FROM AppUsageDaily WHERE packageName = :pkg AND epochDay = :day")
    suspend fun usage(pkg: String, day: Long): AppUsageDaily?

    @Query("SELECT * FROM DayProgress WHERE habitId = :id AND epochDay = :day")
    suspend fun progress(id: Long, day: Long): DayProgress?

    @Query("SELECT p.* FROM DayProgress p JOIN Habit h ON p.habitId=h.id WHERE h.type='APP_USAGE' AND p.epochDay >= :start")
    fun appProgress(start: Long): Flow<List<DayProgress>>

    @Query("SELECT * FROM HealthDaily WHERE epochDay = :day ORDER BY metric")
    fun healthOn(day: Long): Flow<List<HealthDaily>>

    @Query("SELECT * FROM ExerciseSessionEntity WHERE epochDay = :day ORDER BY startTs")
    fun workoutsOn(day: Long): Flow<List<ExerciseSessionEntity>>

    @Query("SELECT * FROM SleepSessionEntity WHERE wakeEpochDay = :day ORDER BY endTs")
    fun sleepOn(day: Long): Flow<List<SleepSessionEntity>>

    @Query("SELECT * FROM ExerciseSessionEntity WHERE hcId = :id")
    suspend fun workoutById(id: String): ExerciseSessionEntity?

    @Query("SELECT * FROM SleepSessionEntity WHERE hcId = :id")
    suspend fun sleepById(id: String): SleepSessionEntity?

    @Query("""SELECT epochDay FROM HealthDaily WHERE epochDay >= :first
        UNION SELECT epochDay FROM ExerciseSessionEntity WHERE epochDay >= :first
        UNION SELECT wakeEpochDay FROM SleepSessionEntity WHERE wakeEpochDay >= :first""")
    suspend fun healthDates(first: Long): List<Long>

    @Query("""SELECT epochDay, metric, value FROM HealthDaily WHERE epochDay BETWEEN :start AND :end
        UNION ALL SELECT epochDay, 'WORKOUT' AS metric, SUM(endTs - startTs) / 60000.0 AS value
        FROM ExerciseSessionEntity WHERE epochDay BETWEEN :start AND :end GROUP BY epochDay""")
    fun healthOverview(start: Long, end: Long): Flow<List<HealthDaily>>

    @Query("SELECT * FROM Habit WHERE type='HEALTH_METRIC' AND archived=0 ORDER BY id")
    suspend fun autoHabits(): List<Habit>

    @Query("SELECT * FROM Habit WHERE id=:id AND type='HEALTH_METRIC'")
    suspend fun autoHabit(id: Long): Habit?

    @Query("SELECT * FROM HabitGroup WHERE name=:name COLLATE NOCASE LIMIT 1")
    suspend fun findGroup(name: String): HabitGroup?

    @androidx.room.Insert
    suspend fun addGroup(group: HabitGroup): Long

    @androidx.room.Insert
    suspend fun addHabit(habit: Habit): Long

    @Query("""SELECT p.* FROM DayProgress p JOIN Habit h ON p.habitId=h.id
        WHERE h.type='HEALTH_METRIC' AND h.archived=0 AND p.epochDay BETWEEN :start AND :end""")
    fun autoProgress(start: Long, end: Long): Flow<List<DayProgress>>

    @Query("DELETE FROM DayProgress WHERE habitId=:id AND epochDay=:day AND manualOverride=1")
    suspend fun clearOverride(id: Long, day: Long)

    @Query("SELECT * FROM HealthDaily WHERE epochDay BETWEEN :start AND :end")
    suspend fun readings(start: Long, end: Long): List<HealthDaily>

    @Query("SELECT * FROM ExerciseSessionEntity WHERE epochDay BETWEEN :start AND :end")
    suspend fun sessions(start: Long, end: Long): List<ExerciseSessionEntity>

    @Query("SELECT * FROM SleepSessionEntity WHERE wakeEpochDay BETWEEN :start AND :end ORDER BY startTs")
    suspend fun nights(start: Long, end: Long): List<SleepSessionEntity>

    @Query("SELECT * FROM HealthDaily WHERE metric=:metric ORDER BY value DESC, epochDay DESC LIMIT 1")
    fun bestDaily(metric: String): Flow<HealthDaily?>

    @Query("""SELECT * FROM ExerciseSessionEntity WHERE type IN (:types) AND distanceM > 0
        ORDER BY distanceM DESC, epochDay DESC LIMIT 1""")
    fun longestRun(types: List<Int>): Flow<ExerciseSessionEntity?>

    @Query("""SELECT g.id, g.name, p.epochDay, AVG(p.ratio) AS ratio FROM HabitGroup g
        JOIN Habit h ON h.groupId=g.id LEFT JOIN DayProgress p ON p.habitId=h.id
        AND p.epochDay BETWEEN :start AND :end
        WHERE h.type='HEALTH_METRIC' AND h.archived=0 GROUP BY g.id,p.epochDay ORDER BY g.name""")
    fun healthGroups(start: Long, end: Long): Flow<List<GroupReading>>
}

data class GroupReading(val id: Long, val name: String, val epochDay: Long?, val ratio: Float?)

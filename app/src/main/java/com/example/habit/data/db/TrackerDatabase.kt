package com.example.habit.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        HabitGroup::class,
        Habit::class,
        DayProgress::class,
        HealthDaily::class,
        ExerciseSessionEntity::class,
        SleepSessionEntity::class,
        ProductiveApp::class,
        AppUsageDaily::class,
        FocusMode::class,
        ModeSession::class,
        CheckInNote::class,
    ],
    version = 1,
    exportSchema = true
)
abstract class TrackerDatabase : RoomDatabase() {
    abstract fun tracker(): TrackerDao
}

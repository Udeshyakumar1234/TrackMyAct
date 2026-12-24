package com.example.habit

import android.app.Application
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.conflate
import android.content.Context
import androidx.room.Room
import com.example.habit.data.db.TrackerDao
import com.example.habit.data.db.TrackerDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@HiltAndroidApp
class TrackMyAct : Application() {
    @javax.inject.Inject lateinit var db: TrackerDatabase
    override fun onCreate() {
        super.onCreate()
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob()+kotlinx.coroutines.Dispatchers.IO)
        scope.launch {
            db.invalidationTracker.createFlow("Habit","DayProgress","HabitGroup").conflate().collect {
                runCatching { com.example.habit.extras.HabitWidget.refresh(this@TrackMyAct) }
                runCatching { WatchState.push(this@TrackMyAct) }
            }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object StorageModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): TrackerDatabase =
        Room.databaseBuilder(context, TrackerDatabase::class.java, "tracker.db").build()

    @Provides
    fun tracker(database: TrackerDatabase): TrackerDao = database.tracker()
}

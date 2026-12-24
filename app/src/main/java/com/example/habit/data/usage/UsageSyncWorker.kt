package com.example.habit.data.usage

import android.content.Context
import androidx.work.*
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.*
import java.util.concurrent.TimeUnit

@EntryPoint
@InstallIn(SingletonComponent::class)
interface UsageDependencies {
    fun repository(): UsageRepository
    fun modes(): com.example.habit.data.modes.ModeRepository
}

class UsageSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        scheduleMidnight(applicationContext)
        EntryPointAccessors.fromApplication(applicationContext, UsageDependencies::class.java).modes().reconcile()
        runCatching { com.example.habit.WatchState.push(applicationContext) }
        val repo = EntryPointAccessors.fromApplication(applicationContext, UsageDependencies::class.java)
            .repository()
        try {
            repo.sync()
            if (repo.hasAccess() && com.example.habit.system.UsageNudge.time(applicationContext) >= 0) {
                com.example.habit.system.UsageNudge.postIfDue(applicationContext, repo.belowHalf())
            }
        } catch (_: SecurityException) {
            // Access can be withdrawn between the permission check and query.
        }
        return Result.success()
    }

    companion object {
        fun schedule(context: Context, immediate: Boolean = true) {
            val work = WorkManager.getInstance(context)
            work.enqueueUniquePeriodicWork("usage.periodic", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<UsageSyncWorker>(20, TimeUnit.MINUTES).build())
            scheduleMidnight(context)
            if (immediate) refresh(context)
        }

        fun refresh(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork("usage.refresh",
                ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<UsageSyncWorker>().build())
        }

        private fun scheduleMidnight(context: Context) {
            val now = ZonedDateTime.now()
            val next = now.toLocalDate().plusDays(1).atStartOfDay(now.zone).plusMinutes(2)
            WorkManager.getInstance(context).enqueueUniqueWork("usage.${next.toInstant()}",
                ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<UsageSyncWorker>()
                    .setInitialDelay(Duration.between(now, next)).build())
        }
    }
}

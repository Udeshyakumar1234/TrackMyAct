package com.example.habit.data.health

import android.content.Context
import androidx.work.*
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.currentCoroutineContext

@EntryPoint
@InstallIn(SingletonComponent::class)
interface HealthDependencies {
    fun healthRepository(): HealthRepository
}

object HealthWork {
    private const val PERIODIC = "health.hourly"
    private const val NOW = "health.refresh"
    private const val HISTORY_JOB = "health.history"

    fun configure(context: Context, enabled: Boolean) {
        val work = WorkManager.getInstance(context)
        if (enabled) {
            work.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<HealthSyncWorker>(60, TimeUnit.MINUTES)
                    .setInitialDelay(60, TimeUnit.MINUTES).build())
        } else {
            work.cancelUniqueWork(PERIODIC)
            work.cancelUniqueWork(NOW)
            work.cancelUniqueWork(HISTORY_JOB)
        }
    }

    fun refresh(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(NOW, ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<HealthSyncWorker>().build())
    }

    fun importHistory(context: Context, next: Boolean = false) {
        WorkManager.getInstance(context).enqueueUniqueWork(HISTORY_JOB,
            if (next) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<BackfillWorker>().build())
    }

    fun cancel(context: Context) = WorkManager.getInstance(context).cancelUniqueWork(HISTORY_JOB)

    fun pending(context: Context) = WorkManager.getInstance(context)
        .getWorkInfosForUniqueWorkFlow(HISTORY_JOB).map { jobs -> jobs.any { !it.state.isFinished } }
}

abstract class HealthWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    abstract suspend fun runImport(repository: HealthRepository)

    final override suspend fun doWork(): Result {
        val repo = EntryPointAccessors.fromApplication(applicationContext, HealthDependencies::class.java)
            .healthRepository()
        return try {
            runImport(repo)
            Result.success()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: SecurityException) {
            Result.success()
        } catch (_: Exception) {
            if (runAttemptCount < 4) Result.retry() else Result.failure()
        }
    }
}

class HealthSyncWorker(context: Context, params: WorkerParameters) : HealthWorker(context, params) {
    override suspend fun runImport(repository: HealthRepository) {
        repository.refresh(background = true)
    }
}

class BackfillWorker(context: Context, params: WorkerParameters) : HealthWorker(context, params) {
    override suspend fun runImport(repository: HealthRepository) {
        val more = repository.chunk(background = true) { plan ->
            setProgress(workDataOf("done" to plan.done, "total" to plan.total))
        }
        currentCoroutineContext().ensureActive()
        if (more) HealthWork.importHistory(applicationContext, next = true)
    }
}

package com.example.habit.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.changes.DeletionChange
import androidx.health.connect.client.changes.UpsertionChange
import androidx.health.connect.client.records.*
import androidx.health.connect.client.request.ChangesTokenRequest
import androidx.room.withTransaction
import com.example.habit.data.db.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.*
import javax.inject.Inject
import javax.inject.Singleton

data class ImportStatus(
    val lastSync: Long = 0,
    val plan: ImportPlan? = null,
    val syncing: Boolean = false,
    val importing: Boolean = false,
    val notice: String? = null
)

internal suspend fun TrackerDatabase.storeHealth(data: HealthDay) = withTransaction {
    val dao = tracker()
    data.totals.forEach { dao.save(it) }
    data.sleep.forEach { dao.save(it) }
    data.workouts.forEach { row ->
        val old = dao.workoutById(row.hcId)
        dao.save(row.copy(distanceM = row.distanceM ?: old?.distanceM,
            activeKcal = row.activeKcal ?: old?.activeKcal, avgHr = row.avgHr ?: old?.avgHr))
    }
    val days = data.totals.map { it.epochDay } + data.sleep.map { it.wakeEpochDay } +
        data.workouts.map { it.epochDay } + listOfNotNull(data.checkedDay)
    days.distinct().forEach { dao.updateAuto(it, data.exerciseChecked) }
}

@Singleton
class HealthRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val db: TrackerDatabase
) {
    // Only sync metadata goes in private preferences. All health values live in Room.
    private val prefs = context.getSharedPreferences("health-sync", Context.MODE_PRIVATE)
    private val lock = Mutex()
    private val state = MutableStateFlow(ImportStatus(prefs.getLong("last", 0), loadPlan()))
    val status = state.asStateFlow()

    private fun loadPlan(): ImportPlan? {
        val total = prefs.getInt("total", 0)
        if (total == 0) return null
        return ImportPlan(prefs.getLong("anchor", 0), total, prefs.getInt("done", 0))
    }

    private fun savePlan(plan: ImportPlan?) {
        check(prefs.edit().putInt("total", plan?.total ?: 0).putLong("anchor", plan?.anchor ?: 0)
            .putInt("done", plan?.done ?: 0).commit())
        state.update { it.copy(plan = plan) }
    }

    private suspend fun requireAccess(background: Boolean): HealthAccess {
        val access = HealthConnectGateway.access(context)
        if (access.failed) throw java.io.IOException("Provider unavailable")
        if (!access.connected || (background && !access.background)) throw SecurityException()
        return access
    }

    private suspend fun <T> guarded(block: suspend () -> T): T {
        try {
            return block()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (denied: SecurityException) {
            state.update { it.copy(notice = "Sync paused. Check read access in Health Connect settings.") }
            throw denied
        } catch (error: Exception) {
            state.update { it.copy(notice = "Sync paused. Health Connect may be busy. Try again later.") }
            throw error
        }
    }

    suspend fun refresh(background: Boolean) = withContext(Dispatchers.IO) {
        lock.withLock {
            state.update { it.copy(syncing = true, notice = null) }
            try {
                guarded {
                    val access = requireAccess(background)
                    val client = HealthConnectClient.getOrCreate(context)
                    val zone = ZoneId.systemDefault()
                    val today = LocalDate.now(zone).toEpochDay()
                    val reader = HealthReader(client, access.types, zone)
                    val changed = prefs.getStringSet("pendingDays", emptySet()).orEmpty()
                        .mapTo(mutableSetOf()) { it.toLong() }
                    val next = changes(client, access, zone, today, changed)
                    val days = recentDays(today, access.days, changed)
                    // Persist the cursor and the corresponding work atomically. A quota error
                    // or process restart resumes unfinished dates without replaying the whole log.
                    val remaining = days.mapTo(mutableSetOf()) { it.toString() }
                    check(prefs.edit().putString("token", next).putString("scope", scope(access))
                        .putStringSet("pendingDays", remaining.toSet()).commit())
                    for (day in days) {
                        ensureActive()
                        db.storeHealth(reader.read(day))
                        remaining.remove(day.toString())
                        check(prefs.edit().putStringSet("pendingDays", remaining.toSet()).commit())
                    }
                    val now = System.currentTimeMillis()
                    prefs.edit().putLong("last", now).apply()
                    state.update { it.copy(lastSync = now) }
                }
            } finally {
                state.update { it.copy(syncing = false) }
            }
        }
    }

    private fun scope(access: HealthAccess) = access.types.joinToString() + "/" + access.days

    private suspend fun changes(
        client: HealthConnectClient, access: HealthAccess, zone: ZoneId,
        today: Long, days: MutableSet<Long>
    ): String {
        val request = ChangesTokenRequest(access.types.map { it.recordClass }.toSet())
        val stored = prefs.getString("token", null)
        if (stored == null || prefs.getString("scope", null) != scope(access)) {
            return client.getChangesToken(request)
        }
        var token: String = stored
        var unknownDeletion = false
        val first = today - access.days + 1
        do {
            val page = client.getChanges(token)
            if (page.changesTokenExpired) {
                // A new cursor cannot recover the gap. Recheck previously imported dates.
                days.addAll(db.tracker().healthDates(first))
                return client.getChangesToken(request)
            }
            for (change in page.changes) {
                when (change) {
                    is DeletionChange -> {
                        val dao = db.tracker()
                        val date = dao.sleepById(change.recordId)?.wakeEpochDay
                            ?: dao.workoutById(change.recordId)?.epochDay
                        if (date != null) days.add(date)
                        else unknownDeletion = true
                    }
                    is UpsertionChange -> {
                        val (from, until) = when (val record = change.record) {
                            is StepsRecord -> record.startTime to record.endTime
                            is DistanceRecord -> record.startTime to record.endTime
                            is ActiveCaloriesBurnedRecord -> record.startTime to record.endTime
                            is HeartRateRecord -> record.startTime to record.endTime
                            is SleepSessionRecord -> {
                                days.add(record.endTime.dayAt(record.endZoneOffset ?: zone))
                                db.tracker().sleepById(record.metadata.id)?.let { days.add(it.wakeEpochDay) }
                                continue
                            }
                            is ExerciseSessionRecord -> {
                                days.add(record.startTime.dayAt(record.startZoneOffset ?: zone))
                                db.tracker().workoutById(record.metadata.id)?.let { days.add(it.epochDay) }
                                continue
                            }
                            else -> continue
                        }
                        val start = maxOf(from.dayAt(zone), first)
                        val end = minOf(until.minusNanos(1).dayAt(zone), today)
                        for (day in start..end) days.add(day)
                    }
                }
            }
            token = page.nextChangesToken
        } while (page.hasMore)
        // Health Connect supplies only an id on deletion. Daily aggregation stores no
        // raw sensor ids, so an unlocatable deletion needs one check of imported days.
        if (unknownDeletion) days.addAll(db.tracker().healthDates(first))
        return token
    }

    // One invocation handles at most 30 days. Commit the cursor only after Room succeeds.
    suspend fun chunk(background: Boolean, progress: suspend (ImportPlan) -> Unit): Boolean =
        withContext(Dispatchers.IO) {
            lock.withLock {
                state.update { it.copy(importing = true, notice = null) }
                try {
                    guarded {
                        val access = requireAccess(background)
                        val zone = ZoneId.systemDefault()
                        val today = LocalDate.now(zone).toEpochDay()
                        val reader = HealthReader(HealthConnectClient.getOrCreate(context), access.types, zone)
                        val saved = loadPlan()
                        var plan = if (saved != null && prefs.getString("planScope", null) == scope(access) &&
                            saved.anchor - saved.done > today - access.days) saved else {
                            val start = ImportPlan(today, access.days)
                            prefs.edit().putString("planScope", scope(access)).apply()
                            savePlan(start)
                            start
                        }
                        for (day in plan.chunk()) {
                            ensureActive()
                            if (day <= today - access.days) break
                            db.storeHealth(reader.read(day))
                            plan = plan.advance()
                            savePlan(plan)
                            progress(plan)
                        }
                        val more = plan.done < plan.total && plan.anchor - plan.done > today - access.days
                        if (!more) {
                            savePlan(null)
                            state.update { it.copy(notice = "History import complete.") }
                        }
                        more
                    }
                } finally {
                    state.update { it.copy(importing = false) }
                }
            }
        }
}

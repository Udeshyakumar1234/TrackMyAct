package com.example.habit.data.usage

import android.app.AppOpsManager
import android.app.usage.UsageEvents.Event
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import android.os.UserManager
import androidx.room.withTransaction
import com.example.habit.core.progress.RatioCalculator
import com.example.habit.core.time.DayBoundary
import com.example.habit.data.db.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Singleton
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.*
import javax.inject.Inject

fun Habit.appPackage(): String? = if (type != "APP_USAGE") null else
    runCatching { JSONObject(sourceConfigJson).getString("packageName") }.getOrNull()

@Singleton
class UsageRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val database: TrackerDatabase
) {
    private val dao = database.tracker()
    private val syncLock = Mutex()

    suspend fun removePaused(pkg: String) = syncLock.withLock {
        database.withTransaction {
            if (dao.deletePaused(pkg) == 0) return@withTransaction
            dao.deleteUsageHistory(pkg)
            for (habit in dao.usageHabits().filter { it.appPackage() == pkg }) {
                dao.makeNotesPersonal(habit.id)
                dao.deleteProgressForHabit(habit.id)
                dao.deleteUsageHabit(habit.id)
            }
        }
    }

    suspend fun updateApps(selection: List<ProductiveApp>) {
        database.withTransaction {
            val existing = dao.usageHabits().associateBy { it.appPackage() }
            for (app in selection) {
                val old = existing[app.packageName]
                val target = app.dailyTargetMin * 60000.0
                require(app.dailyTargetMin in 1..1440)
                val config = old?.let { JSONObject(it.sourceConfigJson) } ?: JSONObject()
                    .put("packageName", app.packageName)
                if (old != null && old.targetValue != target) {
                    val today = LocalDate.now().toEpochDay()
                    val targets = config.optJSONObject("targets") ?: JSONObject()
                    for (day in today - 1..today) {
                        if (!targets.has(day.toString())) targets.put(day.toString(), old.targetValue)
                    }
                    config.put("targets", targets)
                }
                val habit = old ?: Habit(groupId = null, name = app.label, type = "APP_USAGE",
                    targetValue = target, unit = "ms", scheduleJson = """{"type":"DAILY"}""",
                    sourceConfigJson = config.toString(), createdAt = System.currentTimeMillis())
                dao.save(app)
                dao.save(habit.copy(name = app.label, targetValue = target,
                    sourceConfigJson = config.toString(), archived = !app.enabled))
            }
        }
        UsageSyncWorker.refresh(context)
    }


    suspend fun belowHalf(): List<String> = database.withTransaction {
        val today = LocalDate.now().toEpochDay()
        dao.usageHabits().filterNot { it.archived }.filter { habit ->
            com.example.habit.core.apps.shouldNudge(dao.progress(habit.id, today)?.ratio)
        }.map { it.name }
    }

    fun hasAccess(): Boolean = context.getSystemService(AppOpsManager::class.java)
        .checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) ==
        AppOpsManager.MODE_ALLOWED

    private fun events(start: Long, end: Long, packages: Set<String>): List<UsageEvent>? {
        val stream = context.getSystemService(UsageStatsManager::class.java)
            .queryEvents(start, end) ?: return null
        val event = Event()
        return buildList {
            while (stream.getNextEvent(event)) {
                val kind = when (event.eventType) {
                    Event.ACTIVITY_RESUMED -> EventKind.RESUME
                    Event.ACTIVITY_PAUSED -> EventKind.PAUSE
                    Event.ACTIVITY_STOPPED -> EventKind.STOP
                    Event.SCREEN_INTERACTIVE -> EventKind.SCREEN_ON
                    Event.SCREEN_NON_INTERACTIVE -> EventKind.SCREEN_OFF
                    Event.DEVICE_SHUTDOWN -> EventKind.SHUTDOWN
                    else -> continue
                }
                val pkg = event.packageName.orEmpty()
                if (pkg in packages || kind == EventKind.SCREEN_ON || kind == EventKind.SCREEN_OFF || kind == EventKind.SHUTDOWN) {
                    add(UsageEvent(event.timeStamp, pkg, kind, event.className))
                }
            }
        }
    }

    // Serialize foreground catch-up with WorkManager so older snapshots never race a refresh.
    suspend fun sync(): Long? = syncLock.withLock { readAndPersist() }

    private suspend fun readAndPersist(): Long? = withContext(Dispatchers.IO) {
        if (!hasAccess() || !context.getSystemService(UserManager::class.java).isUserUnlocked) return@withContext null
        val packages = dao.enabledApps().mapTo(mutableSetOf()) { it.packageName }
        if (packages.isEmpty()) return@withContext null
        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val today = now.atZone(zone).toLocalDate().toEpochDay()
        val zones = ZoneHistory.record(context)
        val start = zones.values.minOf { DayBoundary.rangeFor(today - 1, it).first }
        val end = now.toEpochMilli()
        val raw = events(start - 86400000L, end, packages) ?: return@withContext null
        val totals = UsageEventParser.parseZones(raw, packages, start, end, zones)
        if (!hasAccess() || zone != ZoneId.systemDefault()) return@withContext null
        persist(today, end, packages, totals)
        end
    }

    suspend fun persist(
        today: Long, end: Long, packages: Set<String>, totals: Map<EpochDayAndPackage, Long>
    ) {
        database.withTransaction {
            val habits = dao.usageHabits().filterNot { it.archived }.groupBy { it.appPackage() }
            for (app in dao.enabledApps()) {
                if (app.packageName !in packages) continue
                for (day in today - 1..today) {
                    val key = EpochDayAndPackage(day, app.packageName)
                    val previous = dao.usage(app.packageName, day)
                    val measured = totals[key] ?: 0L
                    // A missing event history must not erase a previously measured session.
                    if (measured == 0L && previous != null && previous.foregroundMs > 0) continue
                    val savedTargets = habits[app.packageName]?.firstOrNull()?.let {
                        JSONObject(it.sourceConfigJson).optJSONObject("targets")
                    }
                    val target = previous?.targetMsSnapshot ?: savedTargets?.optLong(
                        day.toString(), app.dailyTargetMin * 60000L) ?: app.dailyTargetMin * 60000L
                    val linked = habits[app.packageName].orEmpty()
                    if (linked.any { (dao.progress(it.id, day)?.updatedAt ?: 0) > end }) continue
                    val row = AppUsageDaily(day, app.packageName, measured, target)
                    if (previous != row) dao.save(row)
                    for (habit in linked) {
                        val old = dao.progress(habit.id, day)
                        if (old?.manualOverride == true || (old != null && old.updatedAt > end)) continue
                        val goal = old?.targetSnapshot ?: target.toDouble()
                        val ratio = RatioCalculator.ratio(measured.toDouble(), goal, habit.type)
                        val progress = DayProgress(habit.id, day, measured.toDouble(), goal,
                            ratio, measured >= goal && goal > 0, false, old?.updatedAt ?: end)
                        if (old != progress) dao.save(progress.copy(updatedAt = end))
                    }
                }
            }
        }
    }
}

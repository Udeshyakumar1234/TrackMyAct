package com.example.habit.data.modes

import android.content.Context
import androidx.room.withTransaction
import com.example.habit.core.modes.*
import com.example.habit.core.progress.RatioCalculator
import com.example.habit.data.db.*
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.*
import java.util.UUID
import javax.inject.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

internal suspend fun TrackerDatabase.createMode(name: String, target: Int, limit: Int, pickup: Boolean = false): String = withTransaction {
    require(name.isNotBlank() && target in 1..1440 && limit in 1..1440)
    val uuid = UUID.randomUUID().toString()
    val id = tracker().insertMode(FocusMode(uuid = uuid,name = name.trim(),color = 0xff00795d.toInt(),
        icon = "Modes",dailyTargetMin = target,autoEndPolicy = if (pickup) "BOTH" else "TAP",maxSessionMin = limit))
    tracker().addHabit(Habit(groupId = null,name = name.trim(),type = "MODE_TIME",
        targetValue = target * 60000.0,unit = "ms",scheduleJson = """{"type":"DAILY"}""",
        sourceConfigJson = """{"modeId":$id}""",createdAt = System.currentTimeMillis()))
    uuid
}

private suspend fun TrackerDao.updateDay(mode: Long, day: Long, now: Long) {
    val habit = modeHabits().first { JSONObject(it.sourceConfigJson).getLong("modeId") == mode }
    val old = progress(habit.id,day)
    if (old?.manualOverride == true) return
    val date = LocalDate.ofEpochDay(day)
    val first = date.atStartOfDay().toInstant(ZoneOffset.MAX).toEpochMilli()
    val until = date.plusDays(1).atStartOfDay().toInstant(ZoneOffset.MIN).toEpochMilli()
    val done = modeRange(mode,first,until).filter {
        Instant.ofEpochMilli(it.startTs).atZone(ZoneId.of(it.zoneId)).toLocalDate() == date
    }.sumOf { ((it.endTs ?: now)-it.startTs).coerceAtLeast(0) }.toDouble()
    val goal = old?.targetSnapshot ?: habit.targetValue
    val ratio = RatioCalculator.ratio(done,goal,habit.type)
    if (old?.value != done) save(DayProgress(habit.id,day,done,goal,ratio,done >= goal,false,now))
}

internal data class ModeState(val mode: FocusMode?, val since: Long, val message: String)

internal suspend fun TrackerDatabase.transition(uuid: String?, reason: String, now: Long,
    zone: ZoneId, expectedRunning: Boolean? = null): ModeState = withTransaction {
    val dao = tracker()
    val request = uuid?.let { dao.mode(it) }
    val current = dao.running()
    val allowed = request != null && (expectedRunning == null || expectedRunning == (current?.modeId == request.id))
    val changed = mutableSetOf<Pair<Long,Long>>()
    current?.let { open ->
        val slices = splitFocus(open.startTs,now,ZoneId.of(open.zoneId))
        var row = open
        for (slice in slices.dropLast(1)) {
            dao.save(row.copy(endTs = slice.endTs,endReason = "MIDNIGHT_SPLIT"))
            changed.add(open.modeId to slice.epochDay)
            val next = open.copy(id = 0,startTs = slice.endTs)
            row = next.copy(id = dao.insertSession(next))
        }
        changed.add(open.modeId to slices.last().epochDay)
        if (allowed) {
            dao.save(row.copy(endTs = maxOf(now,row.startTs),endReason = reason))
        }
    }
    val message = when {
        uuid == null -> ""
        request == null -> "Unknown focus tag. Write a tag from Modes."
        !allowed -> "Mode already changed"
        nextMode(current?.modeId,request.id) == null -> "Stopped ${request.name}"
        else -> {
            val row = ModeSession(modeId = request.id,startTs = now,endTs = null,zoneId = zone.id,endReason = null)
            dao.insertSession(row)
            changed.add(request.id to Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toEpochDay())
            "Started ${request.name}"
        }
    }
    for ((mode,day) in changed) dao.updateDay(mode,day,now)
    val active = dao.running()
    var since = active?.startTs ?: 0L
    if (active != null) while (true) {
        val previous = dao.previousSlice(active.modeId,since) ?: break
        if (previous.startTs >= since) break
        since = previous.startTs
    }
    ModeState(active?.let { dao.modeById(it.modeId) },since,message)
}

@Singleton
class ModeRepository @Inject constructor(private val db: TrackerDatabase,
    @param:ApplicationContext private val context: Context) {
    private val mutex = Mutex()
    suspend fun create(name: String,target: Int,limit: Int, pickup: Boolean) = db.createMode(name,target,limit,pickup)
    suspend fun onTagTapped(uuid: String) = applyChange(uuid,"TAP")
    suspend fun manual(uuid: String,running: Boolean) = applyChange(uuid,"MANUAL",running)
    suspend fun reconcile() = applyChange(null,"")
    private suspend fun applyChange(uuid: String?, reason: String, running: Boolean? = null) = mutex.withLock {
        val now = System.currentTimeMillis()
        val result = db.transition(uuid,reason,now,ZoneId.systemDefault(),running)
        publish(result,now)
        result.message
    }
    private fun publish(state: ModeState, now: Long) {
        FocusNotifications.update(context,state,now)
        MotionService.sync(context,state)
    }

    suspend fun policy(mode: FocusMode, enabled: Boolean) = mutex.withLock {
        db.tracker().save(mode.copy(autoEndPolicy = if (enabled) "BOTH" else "TAP"))
        val now = System.currentTimeMillis()
        publish(db.transition(null,"",now,ZoneId.systemDefault()),now)
    }

    suspend fun pickup(id: Long, since: Long, at: Long) = mutex.withLock {
        val stopped = db.endPickup(id,since,at) ?: return@withLock
        publish(ModeState(null,0,""),at)
        MotionService.offerUndo(context,stopped)
    }

    suspend fun undo(id: Long) = mutex.withLock {
        val now = System.currentTimeMillis()
        db.undoPickup(id,now)?.let { publish(it,now) }
    }
}

internal suspend fun TrackerDatabase.endPickup(id: Long,since: Long,at: Long): ModeSession? = withTransaction {
    val dao = tracker()
    val mode = dao.modeById(id) ?: return@withTransaction null
    if (mode.autoEndPolicy !in listOf("BOTH","PICKUP")) return@withTransaction null
    val current = dao.running() ?: return@withTransaction null
    if (current.modeId != id || at < since) return@withTransaction null
    var first = current
    while (first.startTs > since) first = dao.previousSlice(id,first.startTs) ?: return@withTransaction null
    if (first.startTs != since) return@withTransaction null
    // A worker may have split the last 25 seconds at midnight.
    if (at < current.startTs) {
        val before = dao.previousSlice(id,current.startTs) ?: return@withTransaction null
        if (at < before.startTs) return@withTransaction null
        dao.dropContinuation(current)
        dao.save(before.copy(endTs = null,endReason = null))
        dao.updateDay(id,Instant.ofEpochMilli(current.startTs).atZone(ZoneId.of(current.zoneId)).toLocalDate().toEpochDay(),at)
    }
    transition(mode.uuid,"PICKUP",at,ZoneId.of(current.zoneId),true)
    dao.latestSession()
}

internal suspend fun TrackerDatabase.undoPickup(id: Long,now: Long): ModeState? = withTransaction {
    val last = tracker().latestSession() ?: return@withTransaction null
    if (last.id != id || last.endReason != "PICKUP" || tracker().running() != null) return@withTransaction null
    tracker().save(last.copy(endTs = null,endReason = null))
    transition(null,"",now,ZoneId.systemDefault())
}

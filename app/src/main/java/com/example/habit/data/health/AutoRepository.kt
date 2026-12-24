package com.example.habit.data.health

import androidx.room.withTransaction
import com.example.habit.core.health.*
import com.example.habit.data.db.*
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

private fun AutoGoal.json(): String = JSONObject().apply {
    put("metric", source.name)
    put("minMinutes", minMinutes)
    put("exerciseType", exerciseType)
    put("targets", JSONObject().also { obj -> targets.forEach { (day,value) -> obj.put(day.toString(),value) } })
}.toString()

fun Habit.rule(): AutoGoal {
    val config = JSONObject(sourceConfigJson)
    val targets = config.optJSONObject("targets")
    val changes = targets?.keys()?.asSequence()?.associate { it.toLong() to targets.getDouble(it) }
    return AutoGoal(Source.valueOf(config.getString("metric")), changes ?: mapOf(0L to targetValue),
        if (config.has("exerciseType")) config.getInt("exerciseType") else null, config.optInt("minMinutes"))
}

private suspend fun TrackerDao.inputs(first: Long, last: Long, exerciseChecked: Boolean = false): Map<Long,HealthInput> {
    val totals = readings(first,last).groupBy { it.epochDay }
    val workouts = sessions(first,last).groupBy { it.epochDay }
    val sleep = nights(first,last).groupBy { it.wakeEpochDay }
    val days = totals.keys + workouts.keys + sleep.keys + if (exerciseChecked) setOf(last) else emptySet()
    return days.associateWith { day ->
        HealthInput(totals[day].orEmpty().associate { it.metric to it.value },
            workouts[day]?.map { Exercise(it.type, it.endTs-it.startTs) } ?: if (exerciseChecked) emptyList() else null,
            sleep[day].orEmpty().map { Night(it.startTs,it.endTs,ZoneId.of(it.zoneId),it.totalMin) })
    }
}

private suspend fun TrackerDao.writeAuto(habit: Habit, goal: AutoGoal, day: Long, value: Double,
    manual: Boolean = false, restore: Boolean = false) {
    val old = progress(habit.id,day)
    if (old?.manualOverride == true && !manual && !restore) return
    val target = old?.targetSnapshot ?: goal.target(day)
    val ratio = goal.ratio(value,target)
    val row = DayProgress(habit.id, day, value, target, ratio, ratio >= 1f, manual, old?.updatedAt ?: 0)
    if (row != old) save(row.copy(updatedAt = System.currentTimeMillis()))
}

// Called in the same Room transaction as the corresponding Health Connect upserts.
internal suspend fun TrackerDao.updateAuto(day: Long, exerciseChecked: Boolean) {
    val habits = autoHabits()
    if (habits.isEmpty()) return
    val input = inputs(day,day,exerciseChecked)[day] ?: return
    for (habit in habits) {
        val goal = habit.rule()
        goal.value(input)?.let { writeAuto(habit,goal,day,it) }
    }
}

class AutoRepository @Inject constructor(private val database: TrackerDatabase) {
    private val dao = database.tracker()

    suspend fun create(name: String, group: String, source: Source, target: Int,
        type: Int?, minimum: Int, today: Long = LocalDate.now().toEpochDay()): Long = database.withTransaction {
        require(name.isNotBlank() && minimum >= 0 && valid(source,target))
        val label = group.trim().ifEmpty { "Health" }
        val groupId = dao.findGroup(label)?.id ?: dao.addGroup(HabitGroup(name = label,
            color = 0xff00795d.toInt(), icon = "health", sortOrder = 0, rule = "ALL"))
        val goal = AutoGoal(source, mapOf(0L to target.toDouble()),type,minimum)
        val habit = Habit(groupId = groupId, name = name.trim(), type = "HEALTH_METRIC",
            targetValue = target.toDouble(), unit = source.unit, scheduleJson = """{"type":"DAILY"}""",
            sourceConfigJson = goal.json(), createdAt = System.currentTimeMillis())
        val saved = habit.copy(id = dao.addHabit(habit))
        for ((day, input) in dao.inputs(today - 364, today)) {
            goal.value(input)?.let { dao.writeAuto(saved,goal,day,it) }
        }
        saved.id
    }

    suspend fun changeTarget(id: Long, target: Int, today: Long = LocalDate.now().toEpochDay()) =
        database.withTransaction {
            val habit = requireNotNull(dao.autoHabit(id))
            val goal = habit.rule()
            require(valid(goal.source,target))
            val updated = goal.copy(targets = goal.targets + ((today+1) to target.toDouble()))
            dao.save(habit.copy(targetValue = target.toDouble(), sourceConfigJson = updated.json()))
        }

    // Only an explicit restore can remove an override. Never fabricate a missing reading.
    suspend fun setOverride(id: Long, day: Long, value: Double?) = database.withTransaction {
        val habit = requireNotNull(dao.autoHabit(id))
        val goal = habit.rule()
        if (value != null) {
            require(value.isFinite() && value >= 0 && (!goal.source.isTime || value < 1440))
            dao.writeAuto(habit,goal,day,value,manual = true)
        } else {
            val raw = dao.inputs(day,day)[day]?.let(goal::value)
            if (raw == null) dao.clearOverride(id,day) else dao.writeAuto(habit,goal,day,raw,restore = true)
        }
    }

    suspend fun archive(id: Long) = database.withTransaction {
        dao.autoHabit(id)?.let { dao.save(it.copy(archived = true)) }
    }

    private fun valid(source: Source, n: Int) = if (source.isTime) n in 0..1439 else n > 0
}

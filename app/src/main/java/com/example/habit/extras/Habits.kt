package com.example.habit.extras

import android.content.*
import androidx.room.withTransaction
import com.example.habit.core.progress.*
import com.example.habit.data.db.*
import dagger.hilt.*
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.*
import kotlinx.coroutines.flow.first

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ExtrasAccess { fun database(): TrackerDatabase }

fun Context.database() = EntryPointAccessors.fromApplication(applicationContext,ExtrasAccess::class.java).database()
fun Context.options() = getSharedPreferences("extras",Context.MODE_PRIVATE)
fun today() = LocalDate.now().toEpochDay()
fun Habit.firstDay() = Instant.ofEpochMilli(createdAt).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
val Habit.manual get() = type in setOf("BOOLEAN","COUNT","DURATION")

fun SharedPreferences.grade(values: Map<Long,Float>,start: Long,end: Long): Score {
    val rest = getStringSet("rest",emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
    return score(values,start,end,rest,getLong("from",1)..getLong("until",0))
}

fun SharedPreferences.groupDays(group: HabitGroup, members: List<Habit>, days: Map<Long,Map<Long,Float>>,
                                end: Long): Map<Long,Float> {
    val start = members.minOfOrNull { it.firstDay() } ?: return emptyMap()
    return (start..end).associateWith { day ->
        val due = members.filter { it.firstDay() <= day }
        groupRatio(due.map { days[it.id]?.get(day) ?: 0f },group.rule,getInt("need${group.id}",1),
            due.map { getInt("weight${it.id}",1) })
    }
}

suspend fun TrackerDatabase.addManual(name: String,target: Int,group: String,type: String = if (target == 1) "BOOLEAN" else "COUNT") =
    withTransaction {
        require(name.isNotBlank() && name.length <= 80 && target in 1..1000000 && type in setOf("BOOLEAN","COUNT","DURATION"))
        val dao = tracker()
        val label = group.trim().ifBlank { "Daily" }
        val id = dao.findGroup(label)?.id ?: dao.addGroup(HabitGroup(name = label,color = 0xff00795d.toInt(),
            icon = "Today",sortOrder = 0,rule = "ALL"))
        dao.addHabit(Habit(groupId = id,name = name.trim(),type = type,targetValue = target.toDouble(),
            unit = if (type == "DURATION") "min" else "times",scheduleJson = """{"type":"DAILY"}""",
            sourceConfigJson = "{}",createdAt = System.currentTimeMillis()))
    }

// Manual check-ins never overwrite a sensor measurement or an open mode session.
suspend fun TrackerDatabase.log(id: Long,amount: Double? = null,increment: Boolean = false) = withTransaction {
    val dao = tracker()
    val habit = dao.observeHabit().first().find { it.id == id && it.manual && !it.archived } ?: return@withTransaction
    val day = today()
    val old = dao.progress(id,day)
    val target = old?.targetSnapshot ?: habit.targetValue
    val value = when {
        amount == null -> if (old?.completed == true) 0.0 else target
        increment -> (old?.value ?: 0.0)+amount
        else -> amount
    }
    if (!value.isFinite() || value < 0 || value > 1e12) return@withTransaction
    dao.save(DayProgress(id,day,value,target,RatioCalculator.ratio(value,target,habit.type),
        value >= target,true,System.currentTimeMillis()))
}

package com.example.habit.ui.health

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.records.ExerciseSessionRecord as E
import com.example.habit.core.health.Measure
import com.example.habit.data.db.TrackerDao
import com.example.habit.ui.common.HeatmapView
import java.time.*
import java.time.format.DateTimeFormatter

@Composable
internal fun Highlights(dao: TrackerDao, date: LocalDate, select: (LocalDate) -> Unit) {
    val steps by remember { dao.bestDaily("STEPS") }.collectAsState(null)
    val sleep by remember { dao.bestDaily("SLEEP_MIN") }.collectAsState(null)
    val run by remember { dao.longestRun(listOf(E.EXERCISE_TYPE_RUNNING,
        E.EXERCISE_TYPE_RUNNING_TREADMILL)) }.collectAsState(null)
    val end = date.toEpochDay()
    val groups by remember(end) { dao.healthGroups(end-364,end) }.collectAsState(emptyList())
    Column(Modifier.fillMaxWidth().background(paper,tileShape).padding(20.dp)) {
        Text("Personal bests", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("All recorded days", color = muted)
        Record("Most steps",Measure.STEPS,steps?.value,steps?.epochDay,select)
        Record("Longest run",Measure.DISTANCE_M,run?.distanceM,run?.epochDay,select)
        Record("Most sleep",Measure.SLEEP_MIN,sleep?.value,sleep?.epochDay,select)
    }
    val maps = remember(groups) {
        groups.groupBy { it.id }.values.map { rows ->
            rows.first().name to rows.filter { it.epochDay != null }.associate {
                LocalDate.ofEpochDay(it.epochDay!!) to it.ratio!!
            }
        }
    }
    maps.forEach { (name,values) ->
        Column(Modifier.fillMaxWidth().background(paper,tileShape).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(name,style = MaterialTheme.typography.titleLarge,fontWeight = FontWeight.Bold)
            Text(values[date]?.let { "${(100*it).toInt()}% average progress" } ?: "No data",color = accent)
            HeatmapView(values,accent,date,firstDay = DayOfWeek.SUNDAY,onCellClick = select)
            Text("Average of health habits with readings. Tap a day to view progress.",
                style = MaterialTheme.typography.bodySmall,color = muted)
        }
    }
}

@Composable
private fun Record(title: String, metric: Measure, value: Double?, day: Long?, select: (LocalDate) -> Unit) {
    val date = day?.let(LocalDate::ofEpochDay)
    Row(Modifier.fillMaxWidth().clickable(enabled = date != null) { date?.let(select) }.padding(top = 16.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title)
            if (date != null) Text(date.format(DateTimeFormatter.ofPattern("MMM d, yyyy")),
                style = MaterialTheme.typography.bodySmall,color = muted)
        }
        Text(metric.format(value),color = metric.ink,fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun DaySheet(dao: TrackerDao, metric: Measure, date: LocalDate, value: Double?,
    back: () -> Unit, open: () -> Unit) {
    val day = date.toEpochDay()
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = back) { Text("‹  ${metric.title} trends") }
        Text(date.format(DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy")),color = muted)
        Text(metric.format(value),style = MaterialTheme.typography.headlineLarge,color = metric.ink)
        if (metric == Measure.WORKOUT) {
            val workouts by remember(day) { dao.workoutsOn(day) }.collectAsState(emptyList())
            if (workouts.isNotEmpty()) WorkoutCard(workouts,open)
        }
        if (metric == Measure.SLEEP_MIN) {
            val nights by remember(day) { dao.sleepOn(day) }.collectAsState(emptyList())
            if (nights.isNotEmpty()) SleepCard(nights)
        }
        Button(onClick = open) { Text("View full day") }
    }
}

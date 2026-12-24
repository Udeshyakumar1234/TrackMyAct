package com.example.habit.ui.health

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.health.connect.client.records.ExerciseSessionRecord
import com.example.habit.core.apps.duration
import com.example.habit.core.health.*
import com.example.habit.data.db.*
import com.example.habit.ui.common.Mark
import com.example.habit.ui.common.Symbol
import java.text.NumberFormat
import java.time.*
import java.time.format.DateTimeFormatter

internal val movement = activityMetrics
internal val Measure.hue: Color get() = when (this) {
    Measure.STEPS -> Color(0xFFAAEA57)
    Measure.ACTIVE_KCAL -> Color(0xFFC18AFF)
    Measure.DISTANCE_M -> Color(0xFF45CFFF)
    Measure.SLEEP_MIN -> Color(0xFFA594FF)
    Measure.AVG_HR -> Color(0xFFFF8593)
    Measure.WORKOUT -> Color(0xFF7EE6D1)
}

internal val Measure.ink: Color @Composable get() = if (darkHealth) hue else when (this) {
    Measure.SLEEP_MIN -> Color(0xFF6750C7)
    Measure.AVG_HR -> Color(0xFFC33251)
    Measure.DISTANCE_M -> Color(0xFF2069B4)
    Measure.ACTIVE_KCAL -> Color(0xFF8642BA)
    else -> Color(0xFF00795D)
}

internal fun Measure.format(value: Double?): String {
    if (value == null) return "No data"
    return when (this) {
        Measure.STEPS -> NumberFormat.getIntegerInstance().format(value)
        Measure.DISTANCE_M -> "%.2f km".format(value / 1000)
        Measure.SLEEP_MIN, Measure.WORKOUT -> duration(value)
        else -> "%.0f $unit".format(value)
    }
}

@Composable
internal fun DailyCards(
    date: LocalDate, history: History, goals: Map<Measure,Int>,
    sleeps: List<SleepSessionEntity>, workouts: List<ExerciseSessionEntity>,
    edit: () -> Unit, detail: (Measure) -> Unit
) {
    val large = LocalDensity.current.fontScale > 1.25f
    val rings = movement.map { progress(history.getValue(it)[date], goals.getValue(it)) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF193F42), Color(0xFF112532), Color(0xFF12202F))))
        .padding(horizontal = 18.dp).padding(top = 8.dp, bottom = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Daily activity", Modifier.weight(1f), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White)
            TextButton(onClick = edit) {
                Mark(Symbol.Target, Color.White, 16.dp)
                Spacer(Modifier.width(5.dp))
                Text("Goals", color = Color.White)
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val narrow = maxWidth < 260.dp || large
            val numbers: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    movement.forEach { metric ->
                        val value = history.getValue(metric)[date]
                        val goal = metric.format(goals.getValue(metric).toDouble())
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .clickable { detail(metric) }.heightIn(min = 48.dp).padding(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(7.dp).background(metric.hue, CircleShape))
                                Spacer(Modifier.width(6.dp))
                                Text(metric.title, color = Color(0xFFD2DEE5), fontSize = 12.sp,
                                    lineHeight = 16.sp, fontWeight = FontWeight.Medium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(metric.format(value), Modifier.weight(1f), color = metric.hue, fontWeight = FontWeight.Bold,
                                    fontSize = if (value == null) 16.sp else 21.sp, lineHeight = 26.sp
                                )
                                Mark(Symbol.Right, Color.White.copy(.55f), 16.dp)
                            }
                            Text("Goal $goal", color = Color(0xFFB5C7D1), fontSize = 11.sp, lineHeight = 14.sp)
                        }
                    }
                }
            }
            if (narrow) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ActivityRings(rings, Modifier.size(160.dp), edit)
                    numbers()
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ActivityRings(rings, Modifier.width((this@BoxWithConstraints.maxWidth * .49f).coerceAtMost(222.dp)).aspectRatio(1f), edit)
                    Spacer(Modifier.width(16.dp))
                    Box(Modifier.weight(1f)) { numbers() }
                }
            }
        }
    }
    if (large) {
        for (metric in listOf(Measure.SLEEP_MIN, Measure.AVG_HR)) {
            VitalCard(metric, date, history.getValue(metric), Modifier.fillMaxWidth(), detail)
        }
    } else Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
        for (metric in listOf(Measure.SLEEP_MIN, Measure.AVG_HR)) {
            VitalCard(metric, date, history.getValue(metric), Modifier.weight(1f).fillMaxHeight(), detail)
        }
    }
    WorkoutCard(workouts) { detail(Measure.WORKOUT) }
    if (sleeps.isNotEmpty()) SleepCard(sleeps)
}

@Composable
private fun ActivityRings(ratios: List<Float?>, modifier: Modifier, edit: () -> Unit) {
    Box(modifier.clip(CircleShape).clickable(onClickLabel = "Edit activity goals", onClick = edit),
        contentAlignment = Alignment.Center) {
        ActivityCircles(ratios,Modifier.fillMaxSize())
    }
}

@Composable
private fun VitalCard(metric: Measure, date: LocalDate, series: Readings, modifier: Modifier, detail: (Measure) -> Unit) {
    val sleep = metric == Measure.SLEEP_MIN
    val color = metric.ink
    val week = series.window(date,7)
    Column(modifier.clip(tileShape).background(paper).clickable { detail(metric) }.padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Mark(if (sleep) Symbol.Moon else Symbol.Health, color, 18.dp)
            Spacer(Modifier.width(6.dp))
            Text(metric.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
        Text(metric.format(series[date]), fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-.6).sp)
        TrendPlot(week, color, Modifier.fillMaxWidth().height(42.dp), line = !sleep)
        Text(if (sleep) "Last 7 days" else "7-day trend", fontSize = 11.sp, lineHeight = 15.sp, color = muted)
    }
}

private fun clock(ts: Long, zone: String) = Instant.ofEpochMilli(ts).atZone(ZoneId.of(zone))
    .format(DateTimeFormatter.ofPattern("HH:mm"))

@Composable
internal fun WorkoutCard(workouts: List<ExerciseSessionEntity>, open: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(tileShape).background(paper).clickable(onClick = open)
        .padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Mark(Symbol.Workout, accent)
            Spacer(Modifier.width(9.dp))
            Text("Workouts", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Mark(Symbol.Right, muted, 18.dp)
        }
        if (workouts.isEmpty()) Text("No workouts recorded", color = muted, fontSize = 14.sp)
        for (w in workouts) {
            HorizontalDivider(color = muted.copy(alpha = .14f))
            val elapsed = w.endTs - w.startTs
            val title = workoutName(w.type)
            Row {
                Text(title, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Text(duration(elapsed / 60000.0), fontWeight = FontWeight.SemiBold)
            }
            val facts = listOfNotNull("${clock(w.startTs,w.zoneId)} – ${clock(w.endTs,w.zoneId)}",
                w.distanceM?.let { Measure.DISTANCE_M.format(it) }, w.distanceM?.let { pace(elapsed,it) },
                w.activeKcal?.let { Measure.ACTIVE_KCAL.format(it) }, w.avgHr?.let { Measure.AVG_HR.format(it) })
            Text(facts.joinToString("  ·  "), style = MaterialTheme.typography.bodySmall, color = muted)
        }
    }
}

@Composable
internal fun SleepCard(records: List<SleepSessionEntity>) {
    val shades = listOf(Color(0xFF8473EE), Color(0xFFBA8CF9), Color(0xFF55AFDB), Color(0xFFFFAC74))
    Column(Modifier.fillMaxWidth().clip(tileShape).background(paper).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Sleep stages", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        records.forEach { s ->
            Row {
                Text("${clock(s.startTs,s.zoneId)} – ${clock(s.endTs,s.zoneId)}", Modifier.weight(1f))
                Text(duration(s.totalMin.toDouble()), fontWeight = FontWeight.Bold)
            }
            val values = listOf(s.deepMin, s.remMin, s.lightMin, s.awakeMin)
            if (values.sum() == 0) Text("No stage breakdown", color = muted) else {
                Row(Modifier.fillMaxWidth().height(13.dp).clip(CircleShape), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    values.forEachIndexed { index, value ->
                        if (value > 0) Box(Modifier.weight(value.toFloat()).fillMaxHeight().background(shades[index]))
                    }
                }
                listOf("Deep", "REM", "Light", "Awake").chunked(2).forEachIndexed { group, names ->
                    Row {
                        names.forEachIndexed { i, name ->
                            val index = group * 2 + i
                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(8.dp).background(shades[index], CircleShape))
                                Spacer(Modifier.width(6.dp))
                                Text("$name  ${duration(values[index].toDouble())}", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

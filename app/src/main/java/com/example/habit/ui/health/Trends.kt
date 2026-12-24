package com.example.habit.ui.health

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import com.example.habit.core.health.*
import com.example.habit.ui.common.HeatmapView
import com.example.habit.ui.common.Mark
import com.example.habit.ui.common.Symbol
import java.time.*
import java.time.format.DateTimeFormatter

@Composable
internal fun TrendPlot(values: List<Double?>, color: Color, modifier: Modifier, line: Boolean,
    selected: Int? = null, select: ((Int) -> Unit)? = null) {
    val max = values.filterNotNull().maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
    val labels = values.joinToString { it?.toInt()?.toString() ?: "missing" }
    val gesture = if (select == null) Modifier else Modifier.pointerInput(values.size) {
        detectTapGestures { select((it.x / size.width * values.size).toInt().coerceIn(values.indices)) }
    }
    Canvas(modifier.then(gesture).semantics { contentDescription = "Daily readings, oldest first. $labels" }) {
        val pitch = size.width / values.size
        val baseline = size.height - 4.dp.toPx()
        val plotHeight = size.height - 8.dp.toPx()
        val radius = minOf(3.dp.toPx(), pitch * .25f)
        fun x(index: Int) = pitch * (index + .5f)
        fun y(value: Double) = baseline - plotHeight * (value / max).toFloat()
        if (select != null) {
            for (i in 0..3) {
                val h = baseline - plotHeight * i / 3
                drawLine(color.copy(.12f), Offset(0f,h), Offset(size.width,h), 1.dp.toPx())
            }
        }
        if (selected != null) drawLine(color.copy(.2f), Offset(x(selected),0f),
            Offset(x(selected), size.height), minOf(pitch * .9f, 22.dp.toPx()))
        var previous: Offset? = null
        values.forEachIndexed { index, value ->
            val center = x(index)
            if (value == null) {
                drawCircle(color.copy(.42f), radius, Offset(center, baseline),
                    style = Stroke(minOf(1.dp.toPx(),radius)))
                previous = null
            } else if (line) {
                val point = Offset(center, y(value))
                previous?.let { drawLine(color, it, point, 2.dp.toPx(), StrokeCap.Round) }
                drawCircle(color, if (selected == index) 5.dp.toPx() else radius, point)
                previous = point
            } else {
                val width = minOf(pitch * .58f, 20.dp.toPx())
                val top = minOf(baseline - 3.dp.toPx(), y(value))
                drawRoundRect(color.copy(if (index == (selected ?: values.lastIndex)) 1f else .58f),
                    Offset(center-width/2, top), Size(width, baseline-top), CornerRadius(width/2))
            }
        }
    }
}

@Composable
internal fun MetricDetails(
    metric: Measure, series: Readings, date: LocalDate, goal: Int,
    edit: () -> Unit, selectDay: (LocalDate) -> Unit
) {
    var count by rememberSaveable { mutableIntStateOf(7) }
    var index by rememberSaveable(count) { mutableIntStateOf(count - 1) }
    val window = series.window(date, count)
    val label = DateTimeFormatter.ofPattern("MMM d")
    val first = date.minusDays(count - 1L)
    val focus = first.plusDays(index.toLong())
    val color = metric.ink
    val avg = window.measuredAverage()
    val goalBased = metric.defaultGoal != null
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(metric.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(date.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")), color = muted)
            }
            if (goalBased) TextButton(onClick = edit) {
                Mark(Symbol.Target, color, 16.dp)
                Spacer(Modifier.width(5.dp))
                Text("Goals", color = color)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (goalBased) {
                val ratio = progress(series[date], goal)
                Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(progress = { ratio ?: 0f }, modifier = Modifier.fillMaxSize(),
                        color = color, trackColor = color.copy(.12f), strokeWidth = 7.dp)
                    Text(ratio?.let { "${(it*100).toInt()}%" } ?: "—", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                Spacer(Modifier.width(15.dp))
            }
            Column {
                Text(metric.format(series[date]), fontWeight = FontWeight.Bold, fontSize = 28.sp)
                if (goalBased) Text("Goal  ${metric.format(goal.toDouble())}", color = muted)
                else Text("Daily average", color = muted)
                Text("7-day average  ${metric.format(series.window(date,7).measuredAverage())}", color = muted)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(7,30,90).forEach { n ->
                FilterChip(selected = count == n, onClick = { count = n },
                    label = { Text("$n days") })
            }
        }
        if (count != 7) Text("$count-day average  ${metric.format(avg)}", fontWeight = FontWeight.SemiBold)
        TrendPlot(window, color, Modifier.fillMaxWidth().height(128.dp), metric == Measure.AVG_HR, index) { index = it }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(first.format(label), color = muted)
            Text(date.format(label), color = muted)
        }
        Row(Modifier.fillMaxWidth().background(color.copy(.09f), RoundedCornerShape(18.dp))
            .clickable { selectDay(focus) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(focus.format(label), Modifier.weight(1f))
            Text(metric.format(series[focus]), fontWeight = FontWeight.Bold)
            Mark(Symbol.Right, color, 17.dp)
        }
        Text("Hollow dots indicate missing days. Averages use recorded days only.",
            color = muted, style = MaterialTheme.typography.bodySmall)
        if (goalBased) {
            HorizontalDivider()
            Text("Year at a glance", style = MaterialTheme.typography.titleMedium)
            Surface(color = MaterialTheme.colorScheme.surface) {
                HeatmapView(series.mapValues { progress(it.value, goal)!! }, color, date,
                    firstDay = DayOfWeek.SUNDAY, onCellClick = selectDay)
            }
            Text("Shading compares each day with your current goal. Tap a day to open it.",
                color = muted, style = MaterialTheme.typography.bodySmall)
            val top = series.filterKeys { it > date.minusDays(365) && it <= date }.maxByOrNull { it.value }
            if (top != null) {
                Text("Highest in 365 days  ·  ${metric.format(top.value)}  ·  ${top.key.format(label)}",
                    style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
internal fun GoalEditor(goals: Map<Measure, Int>, dismiss: () -> Unit, save: (Map<Measure,Int>) -> Unit) {
    val metrics = Measure.entries.filter { it.defaultGoal != null }
    val fields = remember { metrics.associateWith { mutableStateOf(goals.getValue(it).toString()) } }
    val valid = fields.values.all { (it.value.toIntOrNull() ?: 0) > 0 }
    AlertDialog(onDismissRequest = dismiss, title = { Text("Daily goals") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("These goals set the rings and history shading. Your recorded values stay unchanged.")
            for (metric in metrics) {
                val field = fields.getValue(metric)
                OutlinedTextField(field.value, { if (it.length <= 6 && it.all(Char::isDigit)) field.value = it },
                    label = { Text(metric.title) }, suffix = { Text(metric.unit) },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = (field.value.toIntOrNull() ?: 0) <= 0)
            }
        }
    }, confirmButton = {
        TextButton(enabled = valid, onClick = { save(goals + fields.mapValues { it.value.value.toInt() }) }) { Text("Save goals") }
    }, dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } })
}

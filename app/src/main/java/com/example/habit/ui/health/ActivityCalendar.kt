package com.example.habit.ui.health

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.ui.geometry.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.example.habit.core.health.*
import com.example.habit.data.db.TrackerDao
import com.example.habit.ui.common.*
import java.time.*
import java.time.format.DateTimeFormatter

@Composable
internal fun ActivityCircles(ratios: List<Float?>,modifier: Modifier) {
    val description = activityMetrics.mapIndexed { i,m ->
        m.title+" "+(ratios[i]?.let { "${(it*100).toInt()}%" } ?: "no data")
    }.joinToString()
    val animated = com.example.habit.extras.LocalStyle.current.motion
    val reveal = remember(ratios,animated) { Animatable(if (animated) 0f else 1f) }
    LaunchedEffect(reveal) { if (animated) reveal.animateTo(1f,tween(920,easing = FastOutSlowInEasing)) }
    val complete = ratios.all { it == 1f }
    val check = accent
    Canvas(modifier.semantics { contentDescription = description }) {
        val side = size.minDimension
        val width = side*.078f
        val stroke = Stroke(width,cap = StrokeCap.Round)
        val t = reveal.value
        ratios.forEachIndexed { i,ratio ->
            val r = side*(.442f-i*.105f)
            val color = activityMetrics[i].hue
            val sweep = (ratio ?: 0f)*360f*t
            drawCircle(color.copy(alpha = if (ratio == null) .12f else .24f),r,style = stroke)
            if (sweep > 0f) {
                if (ratio == 1f) drawCircle(color.copy(alpha = .18f*t),r,style = Stroke(width*1.38f))
                drawArc(Brush.sweepGradient(listOf(color,lerp(color,Color.White,.4f),color),center),
                    -90f,sweep,false,center-Offset(r,r),Size(2*r,2*r),style = stroke)
                if (ratio == 1f) {
                    val angle = Math.toRadians((sweep-90).toDouble())
                    drawCircle(Color.White,width*.29f,center+Offset(kotlin.math.cos(angle).toFloat()*r,kotlin.math.sin(angle).toFloat()*r))
                }
            }
        }
        if (complete && t > .8f) {
            val r = side*.153f*((t-.8f)*5f)
            drawCircle(check,r)
            val joint = center+Offset(-r*.13f,r*.37f)
            for (point in listOf(Offset(-.5f,-.02f),Offset(.53f,-.36f)))
                drawLine(Color.White,joint,center+point*r,r*.22f,StrokeCap.Round)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActivityCalendar(dao: TrackerDao,date: LocalDate,today: LocalDate,goals: Map<Measure,Int>,
    compact: Boolean,close: () -> Unit,open: (LocalDate) -> Unit) {
    var selected by rememberSaveable { mutableLongStateOf(date.toEpochDay()) }
    val day = LocalDate.ofEpochDay(selected)
    val month = YearMonth.from(day)
    val grid = remember(month) { monthGrid(month) }
    val rows by key(month) {
        remember { dao.healthOverview(grid.first().toEpochDay(),grid.last().toEpochDay()) }.collectAsState(null)
    }
    val history = remember(rows) {
        rows.orEmpty().groupBy { it.metric }.let { grouped ->
            activityMetrics.associateWith { metric -> grouped[metric.name].orEmpty().associate {
                LocalDate.ofEpochDay(it.epochDay) to it.value
            } }
        }
    }
    val stats = remember(history,month,goals,today) { activityMonth(month,today,history,goals) }
    fun ratios(d: LocalDate) = activityMetrics.map { progress(history.getValue(it)[d],goals.getValue(it)) }
    val calendar: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().background(paper,tileShape).padding(horizontal = 10.dp,vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton({ selected = day.minusMonths(1).toEpochDay() }) { Mark(Symbol.Left,label = "Previous month") }
                Box(Modifier.weight(1f),contentAlignment = Alignment.Center) {
                    Text(day.format(DateTimeFormatter.ofPattern("MMMM yyyy")),style = MaterialTheme.typography.titleLarge)
                }
                IconButton({ selected = minOf(day.plusMonths(1),today).toEpochDay() },enabled = month < YearMonth.from(today)) {
                    Mark(Symbol.Right,label = "Next month")
                }
            }
            if (!compact) {
                Text("Target achieved  ${stats.achieved.size}/${stats.elapsed} days",Modifier.padding(10.dp),
                    fontWeight = FontWeight.Bold,style = MaterialTheme.typography.titleMedium)
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                    activityMetrics.forEach { m ->
                        Column(Modifier.weight(1f)) {
                            Text(m.title,color = muted,style = MaterialTheme.typography.labelSmall)
                            Text(m.format(stats.totals[m]),color = m.ink,fontWeight = FontWeight.Bold,style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            Row(Modifier.padding(vertical = 12.dp)) {
                listOf("SUN","MON","TUE","WED","THU","FRI","SAT").forEachIndexed { i,label ->
                    Box(Modifier.weight(1f),contentAlignment = Alignment.Center) {
                        Text(label,fontSize = 11.sp,color = if (i == 0) MaterialTheme.colorScheme.error else muted)
                    }
                }
            }
            HorizontalDivider()
            grid.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth().padding(top = 5.dp)) {
                    week.forEach { d ->
                        val future = d > today
                        val chosen = d == day
                        val complete = d in stats.achieved
                        val ink = when {
                            future -> muted.copy(alpha = .35f)
                            chosen -> MaterialTheme.colorScheme.onPrimary
                            YearMonth.from(d) != month -> muted.copy(alpha = .55f)
                            complete && compact -> accent
                            d.dayOfWeek == DayOfWeek.SUNDAY -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        val bg = when {
                            chosen && compact -> accent
                            chosen || (compact && complete) -> accent.copy(.17f)
                            else -> Color.Transparent
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 1.dp).clip(CircleShape).background(bg)
                            .then(if (chosen && !compact) Modifier.border(1.dp,accent,CircleShape) else Modifier)
                            .clickable(enabled = !future) { if (compact) open(d) else selected = d.toEpochDay() }
                            .semantics(mergeDescendants = true) {
                                this.selected = chosen
                                contentDescription = d.toString()+if (complete) ", all goals met" else ""
                            }.heightIn(min = 40.dp).padding(vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,verticalArrangement = Arrangement.Center) {
                            if (!compact) {
                                if (future) Spacer(Modifier.size(30.dp)) else ActivityCircles(ratios(d),Modifier.size(30.dp))
                            }
                            Text(d.dayOfMonth.toString(),color = if (chosen && !compact) accent else ink,
                                fontSize = if (compact) 16.sp else 13.sp,fontWeight = if (chosen || complete) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }
            if (compact) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Highlighted days met all three goals.",Modifier.weight(1f).padding(8.dp),color = muted,style = MaterialTheme.typography.bodySmall)
                    TextButton({ open(today) }) { Text("Today") }
                }
            } else {
                HorizontalDivider(Modifier.padding(top = 14.dp))
                Column(Modifier.fillMaxWidth().clickable { open(day) }.padding(10.dp)) {
                    Text(day.format(DateTimeFormatter.ofPattern("EEE, d MMM"))+"  ›",style = MaterialTheme.typography.titleLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ActivityCircles(ratios(day),Modifier.size(92.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            activityMetrics.forEach { m ->
                                Text(m.title,color = m.ink,style = MaterialTheme.typography.labelMedium)
                                Text("${m.format(history.getValue(m)[day])} / ${m.format(goals.getValue(m).toDouble())}",
                                    style = MaterialTheme.typography.bodyMedium,fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
    if (compact) ModalBottomSheet(onDismissRequest = close,containerColor = paper,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 8.dp)) { calendar() }
    } else {
        BackHandler { close() }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(close) { Mark(Symbol.Left,label = "Back to Health") }
                Text("Daily activity",Modifier.weight(1f),style = MaterialTheme.typography.titleLarge,fontWeight = FontWeight.Bold)
                TextButton({ selected = today.toEpochDay() }) { Text("Today") }
            }
            calendar()
        }
    }
}

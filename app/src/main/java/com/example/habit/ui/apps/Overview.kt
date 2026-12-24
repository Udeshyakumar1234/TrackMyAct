package com.example.habit.ui.apps

import android.widget.ImageView
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import com.example.habit.Tab
import com.example.habit.core.apps.*
import com.example.habit.core.health.*
import com.example.habit.data.db.*
import com.example.habit.ui.common.*
import com.example.habit.ui.health.*
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*

internal val dashboardBackground: Color @Composable get() = when {
    MaterialTheme.colorScheme.background == Color.Black -> Color.Black
    darkHealth -> Color(0xFF0E161B)
    else -> Color(0xFFF0F4F6)
}

@Composable
internal fun PageTitle(title: String,date: LocalDate,action: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title,fontWeight = FontWeight.Bold,fontSize = 32.sp,letterSpacing = (-1).sp)
            Text(date.format(DateTimeFormatter.ofPattern("EEEE, MMMM d")),color = muted,
                style = MaterialTheme.typography.bodyMedium)
        }
        action()
    }
}

@Composable
internal fun Hero(title: String,value: String,caption: String,fraction: Float?,content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xff174747),
        Color(0xff112835),Color(0xff182438))),RoundedCornerShape(30.dp)).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title,color = Color(0xffa7edd7),fontWeight = FontWeight.SemiBold)
                Text(value,color = Color.White,fontSize = 30.sp,lineHeight = 36.sp,fontWeight = FontWeight.Bold)
                Text(caption,color = Color(0xffc1d2da),style = MaterialTheme.typography.bodySmall)
            }
            Box(Modifier.size(88.dp),contentAlignment = Alignment.Center) {
                CircularProgressIndicator({ fraction ?: 0f },Modifier.fillMaxSize(),color = Color(0xff8bf0c5),
                    trackColor = Color.White.copy(.12f),strokeWidth = 9.dp,strokeCap = StrokeCap.Round)
                Text(fraction?.let { "${(it*100).toInt()}%" } ?: "—",color = Color.White,fontWeight = FontWeight.Bold)
            }
        }
        content()
    }
}

@Composable
internal fun HomeOverview(dao: TrackerDao,date: LocalDate,habits: List<Habit>,apps: AppDay?,go: (Tab) -> Unit) {
    val day = date.toEpochDay()
    val rows by remember(day) { dao.manualDay(day) }.collectAsState(emptyList())
    val health by remember(day) { dao.healthOn(day) }.collectAsState(emptyList())
    val active = habits.filterNot { it.archived }.map { it.id }.toSet()
    val done = rows.count { it.habitId in active && it.completed }
    val focus = habits.filter { it.id in active && it.type == "MODE_TIME" }.map { it.id }.toSet()
    val minutes = rows.filter { it.habitId in focus }.sumOf { it.value }/60000
    val values = health.associate { it.metric to it.value }
    val prefs = LocalContext.current.getSharedPreferences("display-goals",0)
    val rings = activityMetrics.map { progress(values[it.name],prefs.getInt(it.name,it.defaultGoal!!)) }
    Hero("Daily goals",if (active.isEmpty()) "Start today" else "$done of ${active.size}",
        if (active.isEmpty()) "Add a habit below" else "Goals completed",
        if (active.isEmpty()) null else done.toFloat()/active.size) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White.copy(.07f))
            .clickable { go(Tab.Health) }.padding(12.dp),verticalAlignment = Alignment.CenterVertically) {
            ActivityCircles(rings,Modifier.size(70.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Daily activity",color = Color.White,fontWeight = FontWeight.Bold)
                val steps = values["STEPS"]
                Text(if (steps == null) "Steps unavailable" else Measure.STEPS.format(steps)+" steps",color = Measure.STEPS.hue)
                Text(listOf(Measure.DISTANCE_M,Measure.ACTIVE_KCAL).mapNotNull { m ->
                    values[m.name]?.let { m.format(it) }
                }.joinToString(" · ").ifEmpty { "Open Health" },color = Color.White,style = MaterialTheme.typography.bodySmall)
            }
            Mark(Symbol.Right,Color.White,18.dp)
        }
    }
    Spacer(Modifier.height(12.dp))
    Row(Modifier.height(IntrinsicSize.Min),horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        for (tab in listOf(Tab.Apps,Tab.Modes)) {
            val isApp = tab == Tab.Apps
            val color = if (isApp) Measure.DISTANCE_M.ink else Measure.SLEEP_MIN.ink
            Column(Modifier.weight(1f).fillMaxHeight().background(paper,tileShape).clip(tileShape)
                .clickable { go(tab) }.padding(16.dp),verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Mark(if (isApp) Symbol.Apps else Symbol.Modes,color,20.dp)
                    Spacer(Modifier.weight(1f))
                    Mark(Symbol.Right,muted,16.dp)
                }
                Text(if (isApp) "Productive apps" else "Focus modes",color = muted,style = MaterialTheme.typography.labelLarge)
                Text(if (isApp) apps?.let { duration(it.minutes) } ?: "Set up" else if (focus.isEmpty()) "Set up" else duration(minutes),
                    style = MaterialTheme.typography.titleLarge,fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun ProductiveOverview(history: Map<LocalDate,AppDay>,date: LocalDate,count: Int,completed: Int,open: () -> Unit) {
    val today = history[date]
    val week = (6L downTo 0L).map { date.minusDays(it) }
    val max = week.maxOf { history[it]?.minutes ?: 0.0 }.coerceAtLeast(1.0)
    Box(Modifier.clip(RoundedCornerShape(30.dp)).clickable(onClick = open)) {
        Hero("Productive time  ›",today?.let { trackedDuration(it.minutes) } ?: "No data",
            today?.let { "${duration(it.target)} goal · $completed/$count done" } ?: "Waiting for sync",today?.ratio) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                week.forEach { d ->
                    val value = history[d]?.minutes
                    val color = if (date == d) Color(0xff92f4c8) else Color(0xff76bfd1)
                    Column(Modifier.weight(1f),horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(value?.let { minuteLabel(it) } ?: "–",color = Color.White,fontSize = 11.sp)
                        Box(Modifier.width(16.dp).height(60.dp).clip(CircleShape).background(Color.White.copy(.07f)),
                            contentAlignment = Alignment.BottomCenter) {
                            if (value != null && value > 0) Box(Modifier.fillMaxWidth()
                                .fillMaxHeight((value/max).toFloat().coerceAtLeast(.06f)).background(color,CircleShape))
                        }
                        Text(d.format(DateTimeFormatter.ofPattern("EEE")),color = color,fontSize = 11.sp)
                    }
                }
            }
            Text("Minutes per day · Last 7 days",color = Color(0xffc1d2da),style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
internal fun AppGoal(app: ProductiveApp,point: AppDay?,open: () -> Unit) {
    val context = LocalContext.current
    val icon by produceState<android.graphics.drawable.Drawable?>(null,app.packageName) {
        value = withContext(Dispatchers.IO) { runCatching { context.packageManager.getApplicationIcon(app.packageName) }.getOrNull() }
    }
    val ratio = point?.ratio ?: 0f
    Row(Modifier.fillMaxWidth().clip(tileShape).background(paper).clickable(onClick = open).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (icon == null) Mark(Symbol.Apps,muted,38.dp)
        else AndroidView(factory = { ImageView(it) },modifier = Modifier.size(38.dp),update = { it.setImageDrawable(icon) })
        Column(Modifier.weight(1f),verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(app.label,Modifier.weight(1f),fontWeight = FontWeight.SemiBold)
                Text(when { point == null -> "—"; ratio >= 1 -> "✓ Done"; else -> "${(ratio*100).toInt()}%" },
                    color = accent,style = MaterialTheme.typography.labelLarge)
            }
            Text(point?.let { "${trackedDuration(it.minutes)} / ${duration(it.target)}" } ?: "No data · ${app.dailyTargetMin} min goal",
                color = muted,style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator({ ratio },Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                color = accent,trackColor = accent.copy(.12f))
        }
    }
}

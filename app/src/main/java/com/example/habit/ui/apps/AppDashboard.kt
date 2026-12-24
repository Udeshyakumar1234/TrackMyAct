package com.example.habit.ui.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import com.example.habit.ui.health.*
import com.example.habit.ui.common.Mark
import com.example.habit.ui.common.Symbol
import com.example.habit.core.apps.*
import com.example.habit.ui.common.HeatmapView
import java.time.*
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppDashboard(title: String, days: Map<LocalDate, AppDay>, today: LocalDate, back: () -> Unit) {
    var selected by remember { mutableStateOf<LocalDate?>(null) }
    val month = days.filterKeys { YearMonth.from(it) == YearMonth.from(today) && it <= today }
    val week = (6L downTo 0L).map { today.minusDays(it) }
    val peak = week.maxOf { days[it]?.minutes ?: 0.0 }.coerceAtLeast(1.0)
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(dashboardBackground).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Mark(Symbol.Left,label = "Back to overview") }
            Text(title,style = MaterialTheme.typography.headlineMedium,fontWeight = FontWeight.Bold)
        }
        val completed = month.count { it.value.ratio >= 1f }
        Hero(today.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
            if (month.isEmpty()) "No data" else duration(month.values.sumOf { it.minutes }),
            "Tracked this month",if (month.isEmpty()) null else completed.toFloat()/today.dayOfMonth) {
            Text("Goal reached on $completed of ${today.dayOfMonth} days",color = Color.White)
        }
        Column(Modifier.fillMaxWidth().background(paper,tileShape).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Last 7 days", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            for (date in week) {
                val day = days[date]
                Column(Modifier.weight(1f).clickable { selected = date }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(day?.let { minuteLabel(it.minutes) } ?: "–", style = MaterialTheme.typography.labelSmall)
                    Box(Modifier.padding(vertical = 6.dp).width(18.dp).height(96.dp)
                        .background(accent.copy(.1f), CircleShape), contentAlignment = Alignment.BottomCenter) {
                        if (day != null) Box(Modifier.fillMaxWidth().fillMaxHeight((day.minutes / peak).toFloat())
                            .background(if (date == today) accent else accent.copy(.62f), CircleShape))
                    }
                    Text(date.format(DateTimeFormatter.ofPattern("EEE")), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Text("Minutes per day  ·  – means no data", style = MaterialTheme.typography.bodySmall)
        }
        Column(Modifier.fillMaxWidth().background(paper,tileShape).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Daily goals", style = MaterialTheme.typography.titleMedium)
        HeatmapView(days.mapValues { it.value.ratio }, colors.primary, today, firstDay = DayOfWeek.SUNDAY) {
            selected = it
        }
        Text("Outlined days have no data. Tap a day for details.", style = MaterialTheme.typography.bodySmall)
    }
    }
    selected?.let { date ->
        ModalBottomSheet(onDismissRequest = { selected = null }) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(date.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")), style = MaterialTheme.typography.titleLarge)
                val point = days[date]
                if (point == null) Text("No data") else {
                    Text("${trackedDuration(point.minutes)} tracked")
                    Text("${duration(point.target)} goal")
                    Text("${(point.ratio * 100).toInt()}% complete")
                }
            }
        }
    }
}

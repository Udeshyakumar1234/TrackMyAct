package com.example.habit.ui.health

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.example.habit.core.health.*
import com.example.habit.data.db.*
import com.example.habit.data.health.*
import com.example.habit.ui.common.Mark
import com.example.habit.ui.common.Symbol
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

internal val darkHealth: Boolean @Composable get() = MaterialTheme.colorScheme.surface.luminance() < .45f
internal val paper: Color @Composable get() = if (darkHealth) Color(0xFF1A242B) else Color.White
internal val accent: Color @Composable get() = MaterialTheme.colorScheme.primary
internal val muted: Color @Composable get() = if (darkHealth) Color(0xFFB6C3CA) else Color(0xFF596675)
internal val tileShape = RoundedCornerShape(26.dp)
internal typealias History = Map<Measure, Readings>

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthScreen(
    access: HealthAccess?, requested: Boolean, dao: TrackerDao, auto: AutoRepository, status: ImportStatus, pending: Boolean,
    open: (SetupAction) -> Unit, request: (Set<String>) -> Unit,
    refresh: () -> Unit, start: () -> Unit, cancel: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("display-goals", Context.MODE_PRIVATE) }
    var goals by remember {
        mutableStateOf(Measure.entries.associateWith { prefs.getInt(it.name, it.defaultGoal ?: 1) })
    }
    val today by produceState(LocalDate.now()) {
        while (true) {
            value = LocalDate.now()
            delay(30000)
        }
    }
    var chosen by rememberSaveable { mutableStateOf<Long?>(null) }
    val date = chosen?.let(LocalDate::ofEpochDay)?.coerceAtMost(today) ?: today
    val end = date.toEpochDay()
    val rows by key(end) { remember { dao.healthOverview(end - 370, minOf(today.toEpochDay(),end + 6)) }.collectAsState(initial = null) }
    val history = remember(rows) {
        val byMetric = rows.orEmpty().groupBy { it.metric }
        Measure.entries.associateWith { metric ->
            byMetric[metric.name].orEmpty().associate { LocalDate.ofEpochDay(it.epochDay) to it.value }
        }
    }
    var settings by rememberSaveable { mutableStateOf(false) }
    var edit by rememberSaveable { mutableStateOf(false) }
    var detail by rememberSaveable { mutableStateOf<Measure?>(null) }
    val connected = access?.connected == true
    val active = pending || status.importing
    val running = status.syncing || active
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    fun select(day: LocalDate) {
        scope.launch { scroll.scrollTo(0) }
        chosen = if (day >= today) null else day.toEpochDay()
        detail = null
    }
    var picker by rememberSaveable { mutableStateOf(false) }
    var monthly by rememberSaveable { mutableStateOf(false) }
    if (picker || monthly) {
        fun dismiss() { picker = false; monthly = false }
        ActivityCalendar(dao,date,today,goals,picker,::dismiss) { dismiss(); select(it) }
        if (monthly) return
    }
    val background = if (MaterialTheme.colorScheme.background == Color.Black) Color.Black else if (darkHealth) Color(0xFF0E161B) else Color(0xFFF0F4F6)
    Column(Modifier.fillMaxSize().background(background).verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Health", fontWeight = FontWeight.Bold, fontSize = 32.sp, letterSpacing = (-1).sp)
                val syncTime = Instant.ofEpochMilli(status.lastSync).atZone(ZoneId.systemDefault())
                val pattern = if (syncTime.toLocalDate() == today) "HH:mm" else "MMM d, HH:mm"
                Text(when {
                    access == null -> "Checking access…"
                    !connected -> "Health Connect"
                    active -> "Importing history…"
                    status.syncing -> "Syncing…"
                    status.lastSync == 0L -> "Connected"
                    else -> "Synced " + syncTime.format(DateTimeFormatter.ofPattern(pattern))
                }, color = muted, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = { monthly = true }) { Mark(Symbol.Calendar,label = "Monthly activity") }
            if (connected) IconButton(onClick = refresh, enabled = !running) {
                if (running) CircularProgressIndicator(Modifier.size(20.dp), color = accent, strokeWidth = 2.dp)
                else Mark(Symbol.Sync, label = "Sync now")
            }
            FilledIconButton(onClick = { settings = true }, colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = paper, contentColor = MaterialTheme.colorScheme.onSurface)) {
                Mark(Symbol.Settings, label = "Health Connect and import settings")
            }
        }
        if (access != null && !connected) {
            AccessCard(access, requested, open, request)
        } else if (connected && (status.plan != null || active || status.notice != null)) {
            Row(Modifier.fillMaxWidth().clip(tileShape).background(paper).clickable { settings = true }
                .padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val plan = status.plan
                    Text(status.notice ?: if (active) "Importing history" else "Import paused",
                        style = MaterialTheme.typography.titleSmall)
                    if (plan != null) {
                        Text("${plan.done} of ${plan.total} days", color = muted)
                        LinearProgressIndicator({ plan.done.toFloat() / plan.total }, Modifier.fillMaxWidth(), color = accent)
                    }
                }
                TextButton(onClick = { if (active) cancel() else settings = true }) {
                    Text(if (active) "Cancel" else "Manage")
                }
            }
        }
        if (rows == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = accent)
        } else {
            WeekStrip(date, today, history, goals, { picker = true }, ::select)
            key(date) {
                val day = date.toEpochDay()
                val sleeps by remember { dao.sleepOn(day) }.collectAsState(initial = emptyList())
                val workouts by remember { dao.workoutsOn(day) }.collectAsState(initial = emptyList())
                if (connected && history.values.none { date in it } && !running) {
                    EmptyReading(date == today, { settings = true })
                }
                DailyCards(date, history, goals, sleeps, workouts, { edit = true }) { detail = it }
                AutoHabits(dao,auto,date)
                Highlights(dao,date,::select)
                detail?.let { metric ->
                    var focus by remember(metric) { mutableStateOf<LocalDate?>(null) }
                    ModalBottomSheet(onDismissRequest = { detail = null }, containerColor = paper,
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
                        val picked = focus
                        if (picked != null) DaySheet(dao,metric,picked,history.getValue(metric)[picked],
                            { focus = null }, { select(picked) })
                        else MetricDetails(metric, history.getValue(metric), date, goals.getValue(metric),
                            { edit = true }) { focus = it }
                    }
                }
            }
        }
        if (connected) TextButton(onClick = { settings = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Health Connect & history", color = accent)
        }
    }
    if (settings) ModalBottomSheet(onDismissRequest = { settings = false }, containerColor = paper,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Health Connect", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (access != null) AccessCard(access, requested, open, request)
            if (access?.connected == true) {
                ImportControls(access, status, active, refresh, { start(); settings = false }, cancel)
            }
        }
    }
    if (edit) GoalEditor(goals, { edit = false }) { new ->
        prefs.edit().apply { new.forEach { (metric, target) -> putInt(metric.name, target) } }.apply()
        goals = new
        edit = false
    }
}

@Composable
private fun WeekStrip(day: LocalDate, today: LocalDate, history: History, goals: Map<Measure,Int>, pick: () -> Unit, select: (LocalDate) -> Unit) {
    val week = calendarWeek(day)
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { select(day.minusWeeks(1)) }) { Mark(Symbol.Left, label = "Previous week") }
            Row(Modifier.weight(1f).clip(CircleShape).background(paper).clickable(onClick = pick).padding(vertical = 10.dp), horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically) {
                Text("▾",color = accent)
                Spacer(Modifier.width(7.dp))
                val label = day.format(DateTimeFormatter.ofPattern(if (day.year == today.year) "MMM d" else "MMM d, yyyy"))
                Text(if (day == today) "Today, $label" else label, fontWeight = FontWeight.SemiBold)
            }
            if (day != today) TextButton(onClick = { select(today) }) { Text("Today", color = accent) }
            IconButton(onClick = { select(minOf(today, day.plusWeeks(1))) }, enabled = week.last() < today) {
                Mark(Symbol.Right, label = "Next week")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            week.forEach { date ->
                val selected = day == date
                val ink = when {
                    selected -> accent
                    date > today -> muted.copy(alpha = .48f)
                    date == today -> accent
                    else -> MaterialTheme.colorScheme.onSurface
                }
                Column(Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                    .background(if (selected) accent.copy(.16f) else Color.Transparent)
                    .clickable(enabled = date <= today) { select(date) }
                    .semantics(mergeDescendants = true) { this.selected = selected; contentDescription = date.toString() }
                    .padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH), color = if (selected || date > today) ink else muted, fontSize = 12.sp)
                    if (date <= today) ActivityCircles(activityMetrics.map { progress(history.getValue(it)[date],goals.getValue(it)) },
                        Modifier.size(28.dp)) else Spacer(Modifier.size(28.dp))
                    Text(date.dayOfMonth.toString(), color = ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

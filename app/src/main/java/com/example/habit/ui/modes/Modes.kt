package com.example.habit.ui.modes

import android.Manifest
import com.example.habit.ui.apps.*
import com.example.habit.ui.common.Mark
import com.example.habit.ui.common.Symbol
import android.app.NotificationManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import com.example.habit.core.modes.*
import com.example.habit.data.db.*
import com.example.habit.data.modes.ModeRepository
import com.example.habit.ui.common.HeatmapView
import com.example.habit.ui.health.*
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

private fun span(ms: Long): String {
    val minutes = ms / 60000
    return when {
        minutes >= 60 -> "${minutes/60}h ${minutes%60}m"
        minutes > 0 -> "${minutes}m"
        else -> "${ms/1000}s"
    }
}

private fun ModeSession.local(timestamp: Long) = Instant.ofEpochMilli(timestamp).atZone(ZoneId.of(zoneId))
private fun ModeSession.day() = local(startTs).toLocalDate()
private fun ModeSession.elapsed(now: Long) = ((endTs ?: now)-startTs).coerceAtLeast(0)

@Composable
fun Modes(activity: ComponentActivity, dao: TrackerDao, repo: ModeRepository) {
    val modes by remember { dao.observeFocusMode() }.collectAsState(emptyList())
    val rows by remember { dao.observeModeSession() }.collectAsState(emptyList())
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var writing by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var stamp by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val scope = rememberCoroutineScope()
    val manager = activity.getSystemService(NotificationManager::class.java)
    var alerts by remember { mutableStateOf(manager.areNotificationsEnabled()) }
    fun refresh() {
        scope.launch {
            repo.reconcile()
            stamp = System.currentTimeMillis()
            alerts = manager.areNotificationsEnabled()
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }
    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refresh() }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }
    val now = remember(stamp,rows,selected) { System.currentTimeMillis() }
    val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
    val detail = modes.find { it.uuid == selected }
    val sessions = remember(rows) { rows.groupBy { it.modeId } }
    if (detail != null) {
        BackHandler { selected = null }
        Dashboard(detail,sessions[detail.id].orEmpty(),now,today,{ selected = null },::refresh)
        return
    }
    LazyColumn(Modifier.fillMaxSize().background(dashboardBackground),contentPadding = PaddingValues(16.dp),verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            PageTitle("Modes",today) {
                IconButton(onClick = ::refresh) { Mark(Symbol.Sync,label = "Refresh") }
                FilledTonalButton({ creating = true }) { Text("+ New") }
            }
        }
        if (modes.isNotEmpty()) item {
            val active = rows.lastOrNull { it.endTs == null }
            val current = modes.find { it.id == active?.modeId }
            val total = rows.filter { it.day() == today }.sumOf { it.elapsed(now) }
            val target = modes.sumOf { it.dailyTargetMin*60000L }
            Hero("Focus today",span(total),"Combined goal · ${span(target)}",(total.toFloat()/target).coerceIn(0f,1f)) {
                Text(current?.let { "●  ${it.name} in progress" } ?: "Choose a mode to start focusing",
                    color = androidx.compose.ui.graphics.Color.White)
            }
            Text("Starting a mode ends the current session.",Modifier.padding(top = 10.dp),color = muted,
                style = MaterialTheme.typography.bodySmall)
        }
        if (!alerts) item {
            TextButton(onClick = {
                if (Build.VERSION.SDK_INT >= 33 && !activity.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
                    && !activity.getPreferences(0).getBoolean("askedModes",false)) {
                    activity.getPreferences(0).edit().putBoolean("askedModes",true).apply()
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else activity.startActivity(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,activity.packageName))
            }) { Text("Enable session clock and check-ins") }
        }
        if (modes.isEmpty()) item {
            Column(Modifier.fillMaxWidth().background(paper,tileShape).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("What needs your focus?",style = MaterialTheme.typography.titleLarge)
                Text("Create a mode for studying, reading or deep work. Set a daily goal and start with a button or NFC tag.",color = muted)
                Button(onClick = { creating = true }) { Text("Create a mode") }
            }
        }
        items(modes,key = { it.id }) { mode ->
            val list = sessions[mode.id].orEmpty()
            val running = list.lastOrNull()?.endTs == null && list.isNotEmpty()
            val done = list.filter { it.day() == today }.sumOf { it.elapsed(now) }
            val target = mode.dailyTargetMin * 60000L
            val ratio = (done.toFloat()/target).coerceIn(0f,1f)
            Column(Modifier.fillMaxWidth().background(paper,tileShape).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.clickable { selected = mode.uuid },verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(76.dp),contentAlignment = Alignment.Center) {
                        CircularProgressIndicator({ ratio },Modifier.fillMaxSize(),color = accent,
                            trackColor = accent.copy(.12f),strokeWidth = 7.dp)
                        Text("${(ratio*100).toInt()}%",fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(mode.name,style = MaterialTheme.typography.titleLarge,fontWeight = FontWeight.Bold)
                        Text("${span(done)} done · ${span((target-done).coerceAtLeast(0))} left",color = muted)
                        Text(if (running) "In progress  •  View history ›" else "View history ›",color = accent)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (alerts) "Pickup · over 25s of motion" else "Enable notifications for pickup",Modifier.weight(1f))
                    Switch(mode.autoEndPolicy != "TAP",{ scope.launch { repo.policy(mode,it) } },enabled = alerts || mode.autoEndPolicy != "TAP")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
 
                    Button(onClick = { scope.launch { repo.manual(mode.uuid,running); stamp = System.currentTimeMillis() } },
                        modifier = Modifier.weight(1f)) { Text(if (running) "Stop" else "Start") }
                    OutlinedButton(onClick = { writing = mode.uuid }) { Text("Write NFC tag") }
                }
            }
        }
    }
    if (creating) NewMode({ creating = false }) { name,target,limit,pickup ->
        scope.launch { repo.create(name,target,limit,pickup); creating = false }
    }
    modes.find { it.uuid == writing }?.let { TagWriter(activity,activity.lifecycle,it) { writing = null } }
}

@Composable
private fun NewMode(close: () -> Unit, save: (String,Int,Int,Boolean) -> Unit) {
    var pickup by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var target by rememberSaveable { mutableStateOf("60") }
    var limit by rememberSaveable { mutableStateOf("120") }
    AlertDialog(onDismissRequest = close,title = { Text("New mode") },text = {
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(name,{ name = it.take(48) },singleLine = true,label = { Text("Mode name") })
            val keyboard = KeyboardOptions(keyboardType = KeyboardType.Number)
            OutlinedTextField(target,{ target = it.take(4) },singleLine = true,keyboardOptions = keyboard,
                label = { Text("Daily goal in minutes") })
            OutlinedTextField(limit,{ limit = it.take(4) },singleLine = true,keyboardOptions = keyboard,
                label = { Text("Check in after minutes") })
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(pickup,{pickup = it}); Text("End after sustained motion") }
            Text("Use 1–1,440 minutes. Check-ins leave the session running.",color = muted)
        }
    },confirmButton = {
        TextButton(enabled = name.isNotBlank() && target.toIntOrNull() in 1..1440 && limit.toIntOrNull() in 1..1440,
            onClick = { save(name,target.toInt(),limit.toInt(),pickup) }) { Text("Create") }
    },dismissButton = { TextButton(onClick = close) { Text("Cancel") } })
}

@Composable
private fun Dashboard(mode: FocusMode, rows: List<ModeSession>, now: Long, today: LocalDate,
    back: () -> Unit, refresh: () -> Unit) {
    val days = remember(rows,now) { rows.groupBy { it.day() }.mapValues { (_,list) -> list.sumOf { it.elapsed(now) } } }
    val bins = remember(rows,now) {
        LongArray(24).also { hours ->
            rows.forEach { addHours(hours,it.startTs,it.endTs ?: now,ZoneId.of(it.zoneId)) }
        }
    }
    val best = days.maxByOrNull { it.value }
    val count = rows.count { it.endReason != "MIDNIGHT_SPLIT" }
    var day by remember { mutableStateOf<LocalDate?>(null) }
    val week = (6L downTo 0L).map { days[today.minusDays(it)] ?: 0L }
    val clock = DateTimeFormatter.ofPattern("HH:mm")
    LazyColumn(Modifier.fillMaxSize().background(dashboardBackground),contentPadding = PaddingValues(16.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = back) { Text("‹ Modes") }
                TextButton(onClick = refresh) { Text("Refresh") }
            }
            Text(mode.name,style = MaterialTheme.typography.headlineLarge)
            Hero("Last 7 days",span(week.sum()),"Weekly progress",
                (week.sum()/(mode.dailyTargetMin*420000f)).coerceAtMost(1f)) {
                Text("Daily goal · ${mode.dailyTargetMin} min",color = androidx.compose.ui.graphics.Color.White)
            }
            Spacer(Modifier.height(14.dp))
            TrendPlot(week.map { it.toDouble() },accent,Modifier.fillMaxWidth().height(88.dp),false)
            Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceAround) {
                for (i in 6 downTo 0) Text(today.minusDays(i.toLong()).dayOfWeek.name.take(3))
            }
        }
        item {
            Column(Modifier.background(paper,tileShape).padding(16.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Daily goal  ·  ${mode.dailyTargetMin} min",style = MaterialTheme.typography.titleMedium)
                HeatmapView(days.mapValues { (it.value/(mode.dailyTargetMin*60000f)).coerceAtMost(1f) },
                    accent,today,firstDay = DayOfWeek.SUNDAY) { day = it }
                Text(best?.let { "Best day  ·  ${it.key}  ·  ${span(it.value)}" } ?: "No data")
                if (count > 0) Text("Average session  ·  ${span(days.values.sum()/count)}")
            }
        }
        item {
            Text("Focus time by hour",style = MaterialTheme.typography.titleMedium)
            TrendPlot(bins.map { it.toDouble() },accent,Modifier.fillMaxWidth().height(92.dp),false)
            Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("00","06","12","18","24").forEach { Text(it,color = muted) }
            }
        }
        item {
            Text("Sessions",style = MaterialTheme.typography.titleLarge)
            day?.let { date ->
                Text("$date  ·  ${days[date]?.let(::span) ?: "No data"}")
                TextButton(onClick = { day = null }) { Text("Show all days") }
            }
        }
        items(rows.asReversed().filter { day == null || it.day() == day },key = { it.id }) { row ->
            val end = row.endTs?.let { row.local(it).format(clock) } ?: "Running"
            Text("${row.day()}    ${row.local(row.startTs).format(clock)} – $end    ${span(row.elapsed(now))}")
            HorizontalDivider()
        }
    }
}

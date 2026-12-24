package com.example.habit.extras

import android.content.SharedPreferences
import com.example.habit.ui.health.*
import com.example.habit.ui.common.*
import com.example.habit.ui.apps.dashboardBackground
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.habit.core.progress.*
import com.example.habit.data.db.*
import java.time.*
import kotlinx.coroutines.launch

@Composable
fun pick(label: String,items: List<String>,choose: (Int)->Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({ expanded = true },enabled = items.isNotEmpty()) { Text("$label  ▾") }
        DropdownMenu(expanded,{ expanded = false }) {
            items.forEachIndexed { i,text ->
                DropdownMenuItem(text = { Text(text) },onClick = { expanded = false; choose(i) })
            }
        }
    }
}

@Composable
fun ExtraSettings() {
    val context = LocalContext.current
    val dao = context.database().tracker()
    val prefs = context.options()
    var page by rememberSaveable { mutableStateOf("") }
    val pages = listOf("Insights & streaks","Reviews","Rest & vacation","Group goals",
        "Widgets & quick actions","Automation","Backup & restore","Appearance","Share & import","Help & Q&A")
    if (page == pages.last()) { HelpCenter { page = "" }; return }
    val scroll = key(page) { rememberScrollState() }
    Column(Modifier.fillMaxSize().background(dashboardBackground).verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (page.isEmpty()) {
            Text("Settings",style = MaterialTheme.typography.headlineLarge,fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            val headings = mapOf(0 to "Progress",4 to "Controls & automation",6 to "Data & appearance",9 to "Support")
            val icons = listOf(Symbol.Target,Symbol.Calendar,Symbol.Modes,Symbol.Apps,Symbol.Today,
                Symbol.Settings,Symbol.Sync,Symbol.Health,Symbol.Right,Symbol.Target)
            pages.forEachIndexed { i,title ->
                headings[i]?.let { Text(it,color = muted,style = MaterialTheme.typography.titleSmall) }
                if (i == 4) Box(Modifier.fillMaxWidth().background(paper,tileShape)) {
                    com.example.habit.ui.apps.NudgeSettings()
                }
                Row(Modifier.fillMaxWidth().background(paper,tileShape).clickable { page = title }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(38.dp).background(accent.copy(.12f),androidx.compose.foundation.shape.CircleShape),
                        contentAlignment = Alignment.Center) { Mark(icons[i],accent,20.dp) }
                    Text(title,Modifier.weight(1f).padding(horizontal = 12.dp),style = MaterialTheme.typography.titleMedium)
                    Mark(Symbol.Right,muted,18.dp)
                }
            }
            Text("TrackMyAct · 1.1.0",color = muted,style = MaterialTheme.typography.bodySmall)
            return@Column
        }
        BackHandler { page = "" }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ page = "" }) { Mark(Symbol.Left,label = "Back to settings") }
            Text(page,style = MaterialTheme.typography.headlineSmall)
        }
        Column(Modifier.fillMaxWidth().background(paper,tileShape).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val all by remember { dao.observeHabit() }.collectAsState(emptyList())
        val active = all.filterNot { it.archived }
        val groups by remember { dao.observeHabitGroup() }.collectAsState(emptyList())
        val progress by remember { dao.observeDayProgress() }.collectAsState(emptyList())
        val data = remember(progress) { progress.groupBy { it.habitId }.mapValues { (_,rows) -> rows.associate { it.epochDay to it.ratio } } }
        val day = today()
        when (page) {
            pages[0] -> Insights(active,data,day,prefs)
            pages[1] -> Reviews(all,data,day)
            pages[2] -> Protection(prefs)
            pages[3] -> GroupGoals(dao,groups,active,data,prefs,day)
            pages[4] -> QuickSettings(active,groups)
            pages[5] -> Automation(active)
            pages[6] -> BackupSettings()
            pages[7] -> Appearance()
            pages[8] -> ShareSettings(active)
        }
        }
    }
}

@Composable
fun ManualToday(dao: TrackerDao) {
    val db = LocalContext.current.database()
    val all by remember { dao.observeHabit() }.collectAsState(emptyList())
    val day = today()
    val rows by remember(day) { dao.manualDay(day) }.collectAsState(emptyList())
    var adding by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Card(Modifier.fillMaxWidth(),shape = com.example.habit.ui.health.tileShape,
        colors = CardDefaults.cardColors(containerColor = com.example.habit.ui.health.paper)) {
        Column(Modifier.padding(horizontal = 16.dp,vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Daily habits",Modifier.weight(1f),style = MaterialTheme.typography.titleMedium)
                TextButton({ adding = true }) { Text("+ Add") }
            }
            if (all.none { !it.archived && it.manual }) Text("Add a daily check-in or count.",
                Modifier.padding(bottom = 10.dp),style = MaterialTheme.typography.bodyMedium,color = com.example.habit.ui.health.muted)
            all.filter { !it.archived && it.manual }.forEach { h ->
                val progress = rows.find { it.habitId == h.id }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(progress?.completed == true,{ scope.launch { db.log(h.id) } })
                    Text("${h.name}  ${(progress?.value ?: 0.0).toInt()}/${h.targetValue.toInt()}",Modifier.weight(1f))
                    if (h.targetValue > 1) TextButton({ scope.launch { db.log(h.id,1.0,true) } }) { Text("+1") }
                }
            }
        }
    }
    if (adding) {
        var name by remember { mutableStateOf("") }
        var group by remember { mutableStateOf("Daily") }
        var count by remember { mutableStateOf("1") }
        AlertDialog(onDismissRequest = { adding = false },title = { Text("Daily habit") },text = {
            Column {
                OutlinedTextField(name,{ name = it.take(80) },label = { Text("Name") })
                OutlinedTextField(count,{ count = it },label = { Text("Daily count") })
                OutlinedTextField(group,{ group = it.take(64) },label = { Text("Group") })
            }
        },confirmButton = { TextButton(enabled = name.isNotBlank() && count.toIntOrNull() in 1..1000000,
            onClick = { scope.launch { db.addManual(name,count.toInt(),group); adding = false } }) { Text("Create") } },
            dismissButton = { TextButton({ adding = false }) { Text("Cancel") } })
    }
}

@Composable
private fun Insights(habits: List<Habit>,data: Map<Long,Map<Long,Float>>,day: Long,prefs: SharedPreferences) {
    if (habits.isEmpty()) { Text("Add a habit on Today to see insights."); return }
    var first by remember { mutableIntStateOf(0) }
    var second by remember { mutableIntStateOf(1) }
    val habit = habits.getOrNull(first) ?: habits.first()
    val days = data[habit.id].orEmpty()
    val score = prefs.grade(days,habit.firstDay(),day)
    pick(habit.name,habits.map { it.name }) { first = it }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(92.dp),contentAlignment = Alignment.Center) {
            CircularProgressIndicator({ score.strength/100 },Modifier.fillMaxSize(),strokeWidth = 8.dp)
            Text("${score.strength.toInt()}/100")
        }
        Column(Modifier.padding(16.dp)) {
            Text("Strength · ${score.streak} day streak")
            Text("Best ${score.best} days · ${score.freezes}/3 freezes")
        }
    }
    Text("Weekday averages · recorded days",style = MaterialTheme.typography.titleMedium)
    DayOfWeek.entries.forEach { weekday ->
        val values = days.filterKeys { LocalDate.ofEpochDay(it).dayOfWeek == weekday }.values
        Text(weekday.name.take(3)+"   "+if (values.isEmpty()) "No data" else "${(values.average()*100).toInt()}%")
        LinearProgressIndicator({ if (values.isEmpty()) 0f else values.average().toFloat() },Modifier.fillMaxWidth())
    }
    Text("Compare over 90 days",style = MaterialTheme.typography.titleMedium)
    val other = habits.getOrNull(second)
    pick(other?.name ?: "Choose another habit",habits.map { it.name }) { second = it }
    val r = if (other != null && other != habit) correlation(days,data[other.id].orEmpty(),day) else null
    Text(if (r == null) "Needs two habits, 30 shared days and an absolute correlation above 0.4."
        else "Pearson r = %.2f · correlation, not causation".format(r))
}

@Composable
private fun Protection(prefs: SharedPreferences) {
    var rest by remember { mutableStateOf(prefs.getStringSet("rest",emptySet()).orEmpty()) }
    Text("Every seven consecutive completed due days earn one freeze, up to three. A missed day uses one automatically. Rest and vacation dates are skipped.")
    DayOfWeek.entries.forEach { day ->
        val id = day.value.toString()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(id in rest,{
                rest = if (it) rest+id else rest-id
                prefs.edit().putStringSet("rest",rest).apply()
            })
            Text(day.name.lowercase().replaceFirstChar { it.uppercase() })
        }
    }
    fun date(key: String) = if (prefs.contains(key)) LocalDate.ofEpochDay(prefs.getLong(key,0)).toString() else ""
    var from by remember { mutableStateOf(date("from")) }
    var until by remember { mutableStateOf(date("until")) }
    var saved by remember { mutableStateOf(false) }
    OutlinedTextField(from,{ from = it; saved = false },label = { Text("Vacation from YYYY-MM-DD") })
    OutlinedTextField(until,{ until = it; saved = false },label = { Text("Through YYYY-MM-DD") })
    val a = runCatching { LocalDate.parse(from).toEpochDay() }.getOrNull()
    val b = runCatching { LocalDate.parse(until).toEpochDay() }.getOrNull()
    Button(enabled = a != null && b != null && a <= b,onClick = {
        prefs.edit().putLong("from",a!!).putLong("until",b!!).apply(); saved = true
    }) { Text(if (saved) "Saved" else "Save vacation") }
    TextButton({ prefs.edit().remove("from").remove("until").apply(); from = ""; until = ""; saved = false }) { Text("Clear vacation") }
}

@Composable
private fun Reviews(habits: List<Habit>,data: Map<Long,Map<Long,Float>>,day: Long) {
    var period by remember { mutableIntStateOf(0) }
    var offset by remember { mutableIntStateOf(0) }
    val labels = listOf("Week","Month","Year")
    pick(labels[period],labels) { period = it; offset = 0 }
    val date = LocalDate.ofEpochDay(day)
    val start = when (period) {
        0 -> date.minusDays((date.dayOfWeek.value%7).toLong()).minusWeeks(offset.toLong())
        1 -> date.withDayOfMonth(1).minusMonths(offset.toLong())
        else -> date.withDayOfYear(1).minusYears(offset.toLong())
    }
    val end = minOf(date,when(period) { 0 -> start.plusDays(6); 1 -> start.plusMonths(1).minusDays(1); else -> start.plusYears(1).minusDays(1) })
    Row {
        TextButton({ offset++ }) { Text("‹ Previous") }
        TextButton({ offset-- },enabled = offset > 0) { Text("Next ›") }
    }
    Text("$start – $end")
    val stats = review(habits.associate { "${it.name} #${it.id}" to data[it.id].orEmpty() },start.toEpochDay()..end.toEpochDay())
    Text("${stats.total} goals met",style = MaterialTheme.typography.headlineMedium)
    Text("Best streak · ${stats.best} days")
    Text("Best day · ${stats.day?.let(LocalDate::ofEpochDay) ?: "No data"}")
    Text("Biggest improvement · ${stats.improved ?: "None"}")
    Text("Compared with the preceding ${end.toEpochDay()-start.toEpochDay()+1} days.")
}

@Composable
private fun GroupGoals(dao: TrackerDao,groups: List<HabitGroup>,habits: List<Habit>,
    data: Map<Long,Map<Long,Float>>,prefs: SharedPreferences,day: Long) {
    val scope = rememberCoroutineScope()
    if (groups.isEmpty()) Text("Create a daily habit with a group first.")
    groups.forEach { g -> key(g.id) {
        val members = habits.filter { it.groupId == g.id }
        var revision by remember { mutableIntStateOf(0) }
        val ratios = remember(g,members,data,revision,day) { prefs.groupDays(g,members,data,day) }
        val grade = prefs.grade(ratios,ratios.keys.minOrNull() ?: day,day)
        Text("${g.name} · ${((ratios[day] ?: 0f)*100).toInt()}% · ${grade.streak} days",style = MaterialTheme.typography.titleMedium)
        val rules = listOf("ALL","ANY_N","WEIGHTED")
        pick(g.rule,rules) { scope.launch { dao.save(g.copy(rule = rules[it])) } }
        @Composable fun adjust(label: String,key: String,max: Int) {
            val current = prefs.getInt(key,1).coerceAtMost(max)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$label · $current",Modifier.weight(1f))
                for (delta in listOf(-1,1)) TextButton({
                    prefs.edit().putInt(key,current+delta).apply(); revision++
                },enabled = current+delta in 1..max) { Text(if (delta < 0) "−" else "+") }
            }
        }
        if (g.rule == "ANY_N") adjust("Required habits","need${g.id}",members.size.coerceAtLeast(1))
        if (g.rule == "WEIGHTED") members.forEach { adjust(it.name,"weight${it.id}",100) }
        HorizontalDivider()
    } }
}

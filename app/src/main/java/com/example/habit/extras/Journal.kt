package com.example.habit.extras

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.example.habit.core.health.monthGrid
import com.example.habit.core.progress.JournalIndex
import com.example.habit.core.progress.moodLabels as labels
import com.example.habit.data.db.*
import com.example.habit.ui.apps.dashboardBackground
import com.example.habit.ui.common.*
import com.example.habit.ui.health.*
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

private val faces = listOf("😞","🙁","😐","🙂","😄")
private fun face(level: Int?) = faces.getOrNull((level ?: 0)-1) ?: "○"

@Composable
internal fun JournalCard(dao: TrackerDao,date: LocalDate,open: () -> Unit) {
    val notes by remember(date) { dao.notesOn(date.toEpochDay()) }.collectAsState(emptyList())
    Card(onClick = open,shape = tileShape,colors = CardDefaults.cardColors(containerColor = paper)) {
        Row(Modifier.fillMaxWidth().padding(18.dp),verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).background(accent.copy(.12f),CircleShape),contentAlignment = Alignment.Center) {
                if (notes.isEmpty()) Mark(Symbol.Calendar,accent) else Text(face(notes.last().mood),fontSize = 26.sp)
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text("Journal",fontWeight = FontWeight.Bold,style = MaterialTheme.typography.titleMedium)
                Text(if (notes.isEmpty()) "How are you feeling today?" else "Check-ins today · ${notes.size}",color = muted)
            }
            Mark(Symbol.Right,accent)
        }
    }
}

@Composable
internal fun Journal(dao: TrackerDao,habits: List<Habit>,today: LocalDate,back: () -> Unit) {
    val prefs = LocalContext.current.options()
    var stars by remember { mutableStateOf(prefs.getStringSet("favorites",emptySet()).orEmpty().toSet()) }
    fun toggle(day: LocalDate) {
        val key = day.toString()
        stars = if (key in stars) stars-key else stars+key
        prefs.edit().putStringSet("favorites",stars).apply()
    }
    val notes by remember { dao.observeCheckInNote() }.collectAsState(emptyList())
    val byDay = remember(notes) { notes.groupBy { LocalDate.ofEpochDay(it.epochDay) } }
    val names = remember(habits) { habits.associate { it.id to it.name } }
    val choices = habits.filterNot { it.archived }
    var selected by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    val day = LocalDate.ofEpochDay(selected)
    val month = YearMonth.from(day)
    var mood by rememberSaveable { mutableIntStateOf(3) }
    var habit by rememberSaveable { mutableLongStateOf(0) }
    var draft by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var favorites by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var oneDay by rememberSaveable { mutableStateOf(false) }
    var writing by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val index = remember(notes,names) {
        notes.sortedWith(compareByDescending<CheckInNote> { it.epochDay }.thenByDescending { it.id }).map { n ->
            n to JournalIndex(LocalDate.ofEpochDay(n.epochDay),names[n.habitId] ?: "Personal",n.note,n.mood)
        }
    }
    val results = remember(index,query,filter,favorites,stars,day,oneDay) {
        index.mapNotNull { (entry,fields) ->
            entry.takeIf { fields.matches(query,filter,if (oneDay) day else null,favorites,stars) }
        }
    }
    LazyColumn(Modifier.fillMaxSize().background(dashboardBackground),contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(back) { Mark(Symbol.Left,label = "Back to Today") }
                Text("Journal",Modifier.weight(1f),style = MaterialTheme.typography.headlineMedium,fontWeight = FontWeight.Bold)
                FilledTonalButton({ writing = true }) { Text("+ Entry") }
            }
        }
        item {
            OutlinedTextField(query,{ query = it; oneDay = false },Modifier.fillMaxWidth(),singleLine = true,
                shape = tileShape,placeholder = { Text("Search notes, habits, dates or moods") },
                trailingIcon = { if (query.isNotEmpty()) TextButton({query = ""}) { Text("Clear") } })
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                FilterChip(favorites,{ favorites = !favorites; oneDay = false },{ Text("★ Favorites") })
                val options = listOf("All moods")+labels.mapIndexed { i,label -> "${faces[i]} $label" }
                pick(options[filter],options) { filter = it; oneDay = false }
                FilterChip(oneDay,{ oneDay = !oneDay },{ Text("Selected day") })
            }
        }
        if (query.isBlank() && filter == 0 && !favorites) item {
            Column(Modifier.fillMaxWidth().background(paper,tileShape).padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ selected = day.minusMonths(1).toEpochDay() }) { Mark(Symbol.Left,label = "Previous month") }
                    Box(Modifier.weight(1f),contentAlignment = Alignment.Center) {
                        Text(day.format(DateTimeFormatter.ofPattern("MMMM yyyy")),fontWeight = FontWeight.Bold)
                    }
                    IconButton({ selected = minOf(today,day.plusMonths(1)).toEpochDay() },enabled = month < YearMonth.from(today)) {
                        Mark(Symbol.Right,label = "Next month")
                    }
                }
                Row { "SMTWTFS".forEach { Box(Modifier.weight(1f),contentAlignment = Alignment.Center) { Text(it.toString(),color = muted) } } }
                monthGrid(month).chunked(7).forEach { week ->
                    Row { week.forEach { d ->
                        val entries = byDay[d]
                        Column(Modifier.weight(1f).background(if (d == day) accent.copy(.16f) else androidx.compose.ui.graphics.Color.Transparent,CircleShape)
                            .clickable(enabled = d <= today) { selected = d.toEpochDay(); oneDay = true }
                            .padding(vertical = 4.dp),horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (entries == null) " " else face(entries.last().mood),fontSize = 18.sp)
                            Text(d.dayOfMonth.toString()+if ("$d" in stars) "★" else "",fontSize = 12.sp,
                                color = if (d > today || YearMonth.from(d) != month) muted.copy(.45f) else accent)
                        }
                    } }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton({selected = today.toEpochDay(); oneDay = true}) { Text("Today") }
                    Spacer(Modifier.weight(1f))
                    TextButton({ toggle(day) }) { Text(if ("$day" in stars) "★ Saved · $day" else "☆ Save $day") }
                }
            }
        }
        if (favorites && stars.isNotEmpty()) item {
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                stars.sortedDescending().forEach { date ->
                    AssistChip({ selected = LocalDate.parse(date).toEpochDay(); oneDay = true; favorites = false; query = ""; filter = 0 },
                        { Text("★ $date") })
                }
            }
        }
        item { Text(if (results.isEmpty()) "No entries found" else "Entries · ${results.size}",style = MaterialTheme.typography.titleMedium) }
        items(results,key = { it.id }) { n ->
            val date = LocalDate.ofEpochDay(n.epochDay)
            Column(Modifier.fillMaxWidth().background(paper,tileShape).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(face(n.mood),fontSize = 27.sp)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(names[n.habitId] ?: "Personal",fontWeight = FontWeight.Bold)
                        Text("$date",color = muted)
                    }
                    TextButton({toggle(date)}) { Text(if ("$date" in stars) "★" else "☆",fontSize = 24.sp) }
                }
                if (!n.note.isNullOrBlank()) Text(n.note,Modifier.padding(top = 8.dp))
            }
        }
    }
    if (writing) AlertDialog(onDismissRequest = { writing = false },title = { Text("Check-in · $day") },text = {
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(12.dp)) {
            pick(names[habit] ?: "Personal",listOf("Personal")+choices.map { it.name }) { habit = choices.getOrNull(it-1)?.id ?: 0L }
            Row { faces.forEachIndexed { i,icon ->
                Box(Modifier.weight(1f).height(46.dp).background(if (mood == i+1) accent.copy(.2f) else androidx.compose.ui.graphics.Color.Transparent,CircleShape)
                    .clickable { mood = i+1 },contentAlignment = Alignment.Center) { Text(icon,fontSize = 24.sp) }
            } }
            Text("${labels[mood-1]} · $mood/5",color = accent)
            OutlinedTextField(draft,{ draft = it.take(4096) },label = { Text("What happened?") },minLines = 3)
        }
    },confirmButton = {
        Button(enabled = !busy,onClick = {
            busy = true
            val entry = CheckInNote(habitId = habit,epochDay = selected,note = draft,mood = mood)
            scope.launch {
                dao.save(entry)
                draft = ""; writing = false; busy = false; query = ""; filter = 0; favorites = false; oneDay = true
            }
        }) { Text("Save") }
    },dismissButton = { TextButton({ writing = false }) { Text("Close") } })
}

package com.example.habit.ui.health

import android.app.TimePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.records.ExerciseSessionRecord as E
import com.example.habit.core.health.*
import com.example.habit.data.db.*
import com.example.habit.data.health.*
import kotlinx.coroutines.launch
import java.time.*
import java.time.format.DateTimeFormatter

private val workoutKinds = linkedMapOf<Int?,String>(
    null to "Any workout", E.EXERCISE_TYPE_RUNNING to "Run", E.EXERCISE_TYPE_WALKING to "Walk",
    E.EXERCISE_TYPE_BIKING to "Cycling", E.EXERCISE_TYPE_HIKING to "Hike",
    E.EXERCISE_TYPE_STRENGTH_TRAINING to "Strength training", E.EXERCISE_TYPE_YOGA to "Yoga",
    E.EXERCISE_TYPE_SWIMMING_POOL to "Pool swim", E.EXERCISE_TYPE_SWIMMING_OPEN_WATER to "Open water swim",
    E.EXERCISE_TYPE_RUNNING_TREADMILL to "Treadmill", E.EXERCISE_TYPE_BIKING_STATIONARY to "Stationary bike",
    E.EXERCISE_TYPE_BADMINTON to "Badminton", E.EXERCISE_TYPE_FOOTBALL_AMERICAN to "American football",
    E.EXERCISE_TYPE_SOCCER to "Football", E.EXERCISE_TYPE_OTHER_WORKOUT to "Other workout"
)

internal fun workoutName(type: Int): String = workoutKinds[type] ?: "Workout $type"

private fun Source.show(n: Double): String = if (isTime) LocalTime.ofSecondOfDay(n.toLong()*60).toString()
    else "${if (n % 1.0 == 0.0) n.toLong().toString() else "%.1f".format(n)} $unit"

@Composable
internal fun AutoHabits(dao: TrackerDao, repo: AutoRepository, date: LocalDate) {
    val day = date.toEpochDay()
    val all by remember { dao.observeHabit() }.collectAsState(emptyList())
    val groups by remember { dao.observeHabitGroup() }.collectAsState(emptyList())
    val habits = all.filter { it.type == "HEALTH_METRIC" && !it.archived }
    val rows by key(day) { remember { dao.autoProgress(day,day) }.collectAsState(emptyList()) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable(day) { mutableStateOf<Long?>(null) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().clip(tileShape).background(paper).padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Health habits", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            TextButton(onClick = { creating = true }) { Text("+ Add", color = accent) }
        }
        if (habits.isEmpty()) Text("Track steps, sleep or workouts automatically from Health Connect.",
            Modifier.padding(bottom = 9.dp), style = MaterialTheme.typography.bodyMedium, color = muted)
        for (habit in habits) {
            val row = rows.find { it.habitId == habit.id }
            val goal = remember(habit) { habit.rule() }
            val target = row?.targetSnapshot ?: goal.target(day)
            Column(Modifier.fillMaxWidth().clickable { selected = habit.id }.padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(habit.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text(if (row?.manualOverride == true) "Manual" else "Auto",
                        Modifier.background(accent.copy(.1f),tileShape).padding(horizontal = 9.dp, vertical = 3.dp),
                        color = accent, style = MaterialTheme.typography.labelSmall)
                }
                val amount = row?.let { goal.source.show(it.value) } ?: "No data"
                val separator = if (goal.source.isTime) " · before " else " / "
                Text(amount + separator + goal.source.show(target) + if (row?.completed == true) "  ✓" else "",
                    color = muted, style = MaterialTheme.typography.bodySmall)
                if (row != null) LinearProgressIndicator({ row.ratio }, Modifier.fillMaxWidth(), color = accent,
                    trackColor = accent.copy(.12f))
            }
        }
    }
    if (creating) CreateAuto(groups.map { it.name }, { creating = false }) { name, group, source, target, type, min ->
        scope.launch {
            repo.create(name,group,source,target,type,min)
            creating = false
        }
    }
    habits.find { it.id == selected }?.let { habit ->
        val group = groups.find { it.id == habit.groupId }?.name.orEmpty()
        ManageAuto(habit, group, date, rows.find { it.habitId == selected }, { selected = null },
            { value -> scope.launch { repo.setOverride(habit.id,day,value); selected = null } },
            { target -> scope.launch { repo.changeTarget(habit.id,target); selected = null } },
            { scope.launch { repo.archive(habit.id); selected = null } })
    }
}

@Composable
private fun Choice(label: String, options: List<String>, onPick: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text("$label  ▾") }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 290.dp)) {
            options.forEachIndexed { index, text ->
                DropdownMenuItem(text = { Text(text) }, onClick = { expanded = false; onPick(index) })
            }
        }
    }
}

@Composable
private fun ValueField(source: Source, value: String, change: (String) -> Unit, label: String) {
    val context = LocalContext.current
    if (source.isTime) {
        val minute = value.toIntOrNull() ?: source.initial
        OutlinedButton(onClick = {
            TimePickerDialog(context, { _,h,m -> change((h*60+m).toString()) }, minute/60, minute%60,true).show()
        }) { Text("$label  ·  ${source.show(minute.toDouble())}") }
    } else OutlinedTextField(value, { if (it.length <= 7 && it.all(Char::isDigit)) change(it) },
        label = { Text(label) }, suffix = { Text(source.unit) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
}

@Composable
private fun CreateAuto(groups: List<String>, dismiss: () -> Unit,
    save: (String,String,Source,Int,Int?,Int) -> Unit) {
    var source by rememberSaveable { mutableStateOf(Source.STEPS) }
    var name by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf("Health") }
    var type by rememberSaveable { mutableIntStateOf(0) }
    var minimum by rememberSaveable { mutableStateOf("10") }
    var target by rememberSaveable { mutableStateOf(source.initial.toString()) }
    val workout = source == Source.SESSIONS
    val workoutType = workoutKinds.keys.elementAt(type)
    val fallback = if (workout) workoutKinds.getValue(workoutType) else source.title
    AlertDialog(onDismissRequest = dismiss, title = { Text("New health habit") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Choice(source.title, Source.entries.map { it.title }) {
                source = Source.entries[it]
                target = source.initial.toString()
            }
            if (workout) {
                Choice(fallback, workoutKinds.values.toList()) { type = it }
                OutlinedTextField(minimum, { if (it.length <= 4 && it.all(Char::isDigit)) minimum = it },
                    label = { Text("Minimum minutes") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
            if (source.isTime) Text("Uses the longest sleep ending that day.", style = MaterialTheme.typography.bodySmall)
            ValueField(source,target,{ target = it },"Daily target")
            OutlinedTextField(name,{ name = it },label = { Text("Name") }, placeholder = { Text(fallback) }, singleLine = true)
            OutlinedTextField(group,{ group = it },label = { Text("Group") }, singleLine = true)
            if (groups.isNotEmpty()) Choice("Use existing group", groups) { group = groups[it] }
        }
    }, confirmButton = {
        TextButton(enabled = (target.toIntOrNull() ?: -1) >= (if (source.isTime) 0 else 1) &&
            (!workout || minimum.toIntOrNull() in 0..1440), onClick = {
            save(name.ifBlank { fallback },group,source,target.toInt(),if (workout) workoutType else null,
                if (workout) minimum.toInt() else 0)
        }) { Text("Create") }
    }, dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } })
}

@Composable
private fun ManageAuto(habit: Habit, group: String, date: LocalDate, row: DayProgress?, dismiss: () -> Unit,
    manualSave: (Double?) -> Unit, change: (Int) -> Unit, archive: () -> Unit) {
    val goal = habit.rule()
    val source = goal.source
    var mode by rememberSaveable { mutableStateOf("") }
    var input by rememberSaveable { mutableStateOf("") }
    AlertDialog(onDismissRequest = dismiss, title = { Text(habit.name) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("$group  ·  ${source.title}")
            if (source == Source.SESSIONS) Text("${workoutKinds[goal.exerciseType]} · ${goal.minMinutes} min minimum")
            Text(date.format(DateTimeFormatter.ofPattern("MMM d, yyyy")))
            when (mode) {
                "archive" -> Text("Stop tracking this habit and hide it from the dashboard? Saved history is kept.")
                "target" -> ValueField(source,input,{ input = it },"Starting tomorrow")
                "manual" -> ValueField(source,input,{ input = it },"Value for this day")
                else -> {
                    Text("Next target  ·  ${source.show(habit.targetValue)}")
                    TextButton(onClick = { mode = "manual"; input = row?.value?.toInt()?.toString().orEmpty() 
                        .ifEmpty { if (source.isTime) source.initial.toString() else "" } }) { Text("Override this day") }
                    if (row?.manualOverride == true) TextButton(onClick = { manualSave(null) }) { Text("Restore automatic value") }
                    TextButton(onClick = { mode = "target"; input = habit.targetValue.toInt().toString() }) { Text("Edit future target") }
                    TextButton(onClick = { mode = "archive" }) { Text("Archive habit") }
                }
            }
        }
    }, confirmButton = {
        when (mode) {
            "manual" -> TextButton(enabled = input.toIntOrNull() != null, onClick = { manualSave(input.toDouble()) }) { Text("Save override") }
            "target" -> TextButton(enabled = source.isTime || (input.toIntOrNull() ?: 0) > 0,
                onClick = { change(input.toInt()) }) { Text("Save target") }
            "archive" -> TextButton(onClick = archive) { Text("Archive") }
        }
    }, dismissButton = { TextButton(onClick = dismiss) { Text("Close") } })
}

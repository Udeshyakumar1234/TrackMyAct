package com.example.habit.ui.apps

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import com.example.habit.Tab
import com.example.habit.ui.common.*
import com.example.habit.ui.health.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.habit.core.apps.*
import com.example.habit.data.db.*
import com.example.habit.data.usage.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun AppsScreen(
    todayTab: Boolean, dao: TrackerDao, repository: UsageRepository, auto: com.example.habit.data.health.AutoRepository,
    allowed: Boolean, syncStatus: String, requestAccess: () -> Unit, refresh: () -> Unit, navigate: (Tab) -> Unit
) {
    val today by produceState(LocalDate.now()) {
        while (true) {
            value = LocalDate.now()
            delay(30000)
        }
    }
    val saved by remember(dao) { dao.observeProductiveApp() }.collectAsState(initial = null)
    val habits by remember(dao) { dao.observeHabit() }.collectAsState(initial = emptyList())
    val rows by remember(dao, today) { dao.appProgress(today.toEpochDay() - 371) }
        .collectAsState(initial = emptyList())
    val byApp = remember(rows, habits) {
        val names = habits.associate { it.id to it.appPackage() }
        rows.groupBy { names[it.habitId] }.mapValues { (_, records) ->
            records.associate {
                LocalDate.ofEpochDay(it.epochDay) to AppDay(it.value / 60000, it.targetSnapshot / 60000, it.ratio)
            }
        }
    }
    var picker by rememberSaveable { mutableStateOf(false) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var journal by rememberSaveable { mutableStateOf(false) }
    if (todayTab && journal) {
        BackHandler { journal = false }
        com.example.habit.extras.Journal(dao,habits,today) { journal = false }
        return
    }
    val apps = saved ?: return
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    apps.find { !it.enabled && it.packageName == deleting }?.let { app ->
        AlertDialog(onDismissRequest = { deleting = null },
            title = { Text("Delete tracking for ${app.label}?") },
            text = { Text("This permanently removes the goal and all tracked time for ${app.label} from TrackMyAct. Journal entries become personal notes. The installed app and Android usage records stay on your phone.") },
            confirmButton = { TextButton(onClick = {
                deleting = null
                scope.launch { repository.removePaused(app.packageName) }
            }) { Text("Delete history",color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ deleting = null }) { Text("Cancel") } })
    }
    val enabled = apps.filter { it.enabled }.sortedBy { it.label.lowercase() }
    if (picker) {
        AppPicker(apps, { picker = false }) { selection ->
            scope.launch {
                repository.updateApps(selection)
                refresh()
                picker = false
            }
        }
        return
    }
    val history = remember(byApp,enabled) {
            val sources = enabled.mapNotNull { byApp[it.packageName] }
            sources.flatMap { it.keys }.toSet().mapNotNull { date ->
                productive(sources.mapNotNull { it[date] })?.let { date to it }
            }.toMap()
        }
    if (detail == "@productive") {
        BackHandler { detail = null }
        AppDashboard("Productive",history,today) { detail = null }
        return
    }
    val selected = apps.find { it.packageName == detail }
    if (selected != null) {
        BackHandler { detail = null }
        AppDashboard(selected.label, byApp[selected.packageName].orEmpty(), today) { detail = null }
        return
    }
    LazyColumn(Modifier.fillMaxSize().background(dashboardBackground),contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            PageTitle(if (todayTab) "Today" else "Apps",today) {
                if (todayTab) {
                    FilledTonalIconButton({ navigate(Tab.Settings) }) { Mark(Symbol.Settings,label = "Open settings") }
                } else {
                    if (allowed && enabled.isNotEmpty()) IconButton(refresh) { Mark(Symbol.Sync,label = "Refresh usage") }
                    FilledTonalButton({ picker = true }) { Text(if (apps.isEmpty()) "+ Add" else "Manage") }
                }
            }
        }
        if (todayTab) {
            item { HomeOverview(dao,today,habits,history[today],navigate) }
            item { com.example.habit.extras.JournalCard(dao,today) { journal = true } }
            item { com.example.habit.extras.ManualToday(dao) }
            item { AutoHabits(dao,auto,today) }
        }
        if (!allowed) item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Usage access is off", style = MaterialTheme.typography.titleMedium)
                    Text("Allow TrackMyAct in Usage access to measure foreground time. Saved history stays on this phone.")
                    TextButton(onClick = requestAccess) { Text("Open usage access") }
                }
            }
        }
        if (enabled.isEmpty() && !todayTab) item {
            Column(Modifier.fillMaxWidth().background(paper,tileShape).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Mark(Symbol.Apps,accent,32.dp)
                Text("Set your first app goal",style = MaterialTheme.typography.titleLarge)
                Text("Choose an app and set the number of minutes you want to spend in it each day.",color = muted)
                Button({ picker = true }) { Text("Choose apps") }
            }
        }
        if (enabled.isNotEmpty()) {
            if (!todayTab) item {
                ProductiveOverview(history,today,enabled.size,enabled.count { byApp[it.packageName]?.get(today)?.ratio == 1f }) {
                    detail = "@productive"
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (todayTab) "App goals" else "Daily targets",Modifier.weight(1f),style = MaterialTheme.typography.titleLarge)
                    if (todayTab) TextButton({ navigate(Tab.Apps) }) { Text("All apps ›") }
                }
                if (!todayTab && allowed && syncStatus.isNotBlank()) Text(syncStatus,color = muted,style = MaterialTheme.typography.bodySmall)
            }
            items(enabled,key = { it.packageName }) { app ->
                AppGoal(app,byApp[app.packageName]?.get(today)) { detail = app.packageName }
            }
        }
        if (!todayTab) {
            val paused = apps.filterNot { it.enabled }
            if (paused.isNotEmpty()) item { Text("Paused", style = MaterialTheme.typography.titleLarge) }
            items(paused,key = { it.packageName }) { app ->
                Column(Modifier.fillMaxWidth().background(paper,tileShape).padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(app.label,style = MaterialTheme.typography.titleMedium)
                            Text("${app.dailyTargetMin} min daily goal",color = muted)
                        }
                        TextButton({ detail = app.packageName }) { Text("History ›") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FilledTonalButton({
                            scope.launch {
                                repository.updateApps(listOf(app.copy(enabled = true)))
                                if (allowed) refresh() else requestAccess()
                            }
                        }) { Text("Resume") }
                        TextButton({ deleting = app.packageName }) { Text("Delete",color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
}

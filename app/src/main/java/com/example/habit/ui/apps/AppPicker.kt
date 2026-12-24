package com.example.habit.ui.apps

import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.habit.ui.health.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.habit.data.db.ProductiveApp
import com.example.habit.data.usage.launcherApps

@Composable
internal fun AppPicker(saved: List<ProductiveApp>, cancel: () -> Unit, save: (List<ProductiveApp>) -> Unit) {
    val context = LocalContext.current
    val installed by produceState<List<com.example.habit.data.usage.LauncherApp>?>(null) {
        value = launcherApps(context.applicationContext)
    }
    var search by rememberSaveable { mutableStateOf("") }
    var targets by rememberSaveable {
        mutableStateOf(HashMap(saved.filter { it.enabled }.associate { it.packageName to it.dailyTargetMin.toString() }))
    }
    val original = remember(saved) { saved.associateBy { it.packageName } }
    val icons = remember(installed) { installed.orEmpty().associateBy { it.pkg } }
    val labels = remember(icons, original) {
        original.mapValues { it.value.label } + icons.mapValues { it.value.label }
    }
    val shown = remember(labels, search) {
        labels.keys.filter { labels.getValue(it).contains(search, true) || it.contains(search, true) }
            .sortedWith(compareByDescending<String> { original[it]?.enabled == true }.thenBy { labels[it]?.lowercase() })
    }
    val valid = targets.values.all { it.toIntOrNull() in 1..1440 }
    BackHandler(onBack = cancel)
    Column(Modifier.fillMaxSize().background(dashboardBackground).imePadding().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = cancel) { Text("Cancel") }
            Spacer(Modifier.weight(1f))
            Button(enabled = valid && installed != null, onClick = {
                val selection = (original.keys + targets.keys).map { pkg ->
                    ProductiveApp(pkg, labels.getValue(pkg),
                        targets[pkg]?.toInt() ?: original.getValue(pkg).dailyTargetMin, pkg in targets)
                }
                save(selection)
            }) { Text("Save (${targets.size})") }
        }
        Text("Choose apps", style = MaterialTheme.typography.headlineMedium)
        Text("Set 1–1,440 minutes per day. Edits start tomorrow. Uncheck to pause.",color = muted,style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth().padding(vertical = 12.dp),shape = RoundedCornerShape(22.dp),
            label = { Text("Search apps") }, singleLine = true)
        if (installed == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        else if (shown.isEmpty()) Text("No matching apps", Modifier.padding(vertical = 16.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shown, key = { it }) { pkg ->
                val minutes = targets[pkg]
                fun change(value: String?) {
                    targets = HashMap(targets).apply { if (value == null) remove(pkg) else put(pkg, value) }
                }
                Row(Modifier.fillMaxWidth().background(paper,RoundedCornerShape(20.dp)).padding(vertical = 8.dp,horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).clickable {
                        change(if (minutes != null) null else (original[pkg]?.dailyTargetMin ?: 30).toString())
                    }.heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(minutes != null, null)
                        AndroidView(factory = { ImageView(it) }, modifier = Modifier.padding(horizontal = 8.dp).size(32.dp),
                            update = { it.setImageDrawable(icons[pkg]?.icon) })
                        Text(labels.getValue(pkg))
                    }
                    if (minutes != null) {
                        OutlinedTextField(minutes, { if (it.length <= 4 && it.all(Char::isDigit)) change(it) },
                            Modifier.width(90.dp), singleLine = true, label = { Text("Min") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = minutes.toIntOrNull() !in 1..1440)
                    }
                }
            }
        }
    }
}

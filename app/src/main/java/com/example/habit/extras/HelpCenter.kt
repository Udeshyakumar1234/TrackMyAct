package com.example.habit.extras

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.habit.ui.apps.dashboardBackground
import com.example.habit.ui.common.*
import com.example.habit.ui.health.*

private data class Guide(val topic: String,val title: String,val body: List<String>)

@Composable
internal fun HelpCenter(close: () -> Unit) {
    val context = LocalContext.current
    val guides = remember {
        context.assets.open("help.md").bufferedReader().use { reader -> reader.readText() }
            .split(Regex("(?m)^## ")).drop(1).flatMap { section ->
                val topic = section.substringBefore('\n').trim()
                section.split("### ").drop(1).map { answer ->
                    Guide(topic,answer.substringBefore('\n').trim(),answer.substringAfter('\n').lines().filter { line -> line.isNotBlank() })
                }
            }

    }
    var topic by rememberSaveable { mutableStateOf("All") }
    var query by rememberSaveable { mutableStateOf("") }
    var opened by rememberSaveable { mutableStateOf("") }
    val matches = remember(topic,query) {
        val words = query.trim().split(Regex("\\s+"))
        guides.filter { g -> (topic == "All" || topic == g.topic) && words.all { word -> g.title.contains(word,true) || g.topic.contains(word,true) || g.body.any { it.contains(word,true) } } }
    }
    BackHandler { if (opened.isEmpty()) close() else opened = "" }
    Column(Modifier.fillMaxSize().background(dashboardBackground).padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(close) { Mark(Symbol.Left,label = "Back to Settings") }
            Text("Help & Q&A",style = MaterialTheme.typography.headlineMedium,fontWeight = FontWeight.Bold)
        }
        OutlinedTextField(query,{ query = it; opened = "" },Modifier.fillMaxWidth(),shape = tileShape,
            singleLine = true,placeholder = { Text("Search NFC, sleep, watch…") },
            trailingIcon = { if (query.isNotEmpty()) TextButton({query = ""}) { Text("Clear") } })
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (listOf("All")+guides.map { it.topic }.distinct()).forEach { name ->
                FilterChip(name == topic,{ topic = name; opened = "" },{ Text(name) })
            }
        }
        key(topic,query) {
            LazyColumn(Modifier.weight(1f),contentPadding = PaddingValues(vertical = 8.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text(if (matches.isEmpty()) "No matches. Try All or a shorter phrase." else "${matches.size} guides · Available offline",color = muted) }
                items(matches,key = { it.title }) { guide ->
                    val expanded = opened == guide.title
                    Column(Modifier.fillMaxWidth().background(paper,tileShape).padding(16.dp)) {
                        Row(Modifier.fillMaxWidth().clickable { opened = if (expanded) "" else guide.title },
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(guide.topic,color = accent,style = MaterialTheme.typography.labelMedium)
                                Text(guide.title,style = MaterialTheme.typography.titleMedium,fontWeight = FontWeight.Bold)
                            }
                            Text(if (expanded) "−" else "+",color = accent,style = MaterialTheme.typography.headlineSmall)
                        }
                        if (expanded) guide.body.forEach { line ->
                            Spacer(Modifier.height(10.dp))
                            if (line.startsWith("> ")) Text(line.drop(2),Modifier.fillMaxWidth().background(accent.copy(.1f),MaterialTheme.shapes.medium).padding(12.dp),
                                color = accent,style = MaterialTheme.typography.bodyMedium)
                            else Text(line,style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

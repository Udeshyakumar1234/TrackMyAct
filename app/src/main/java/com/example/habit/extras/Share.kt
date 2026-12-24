package com.example.habit.extras

import android.content.*
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.*
import androidx.compose.ui.unit.dp
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.example.habit.core.health.Source
import com.example.habit.data.db.*
import com.example.habit.data.health.*
import com.example.habit.data.modes.createMode
import com.example.habit.data.usage.*
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.*
import java.util.zip.*

private const val prefix = "trackmyact://setup/"
private const val flags = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING

internal suspend fun TrackerDatabase.definition(h: Habit): String {
    val json = JSONObject().put("version",1).put("name",h.name).put("type",h.type).put("target",h.targetValue)
    when (h.type) {
        "HEALTH_METRIC" -> {
            val goal = h.rule()
            json.put("metric",goal.source.name).put("exercise",goal.exerciseType).put("minimum",goal.minMinutes)
        }
        "APP_USAGE" -> json.put("package",h.appPackage())
        "MODE_TIME" -> {
            val mode = requireNotNull(tracker().modeById(JSONObject(h.sourceConfigJson).getLong("modeId")))
            json.put("limit",mode.maxSessionMin)
        }
        else -> require(h.manual)
    }
    val out = ByteArrayOutputStream()
    GZIPOutputStream(out).use { it.write(json.toString().toByteArray()) }
    return prefix+Base64.encodeToString(out.toByteArray(),flags)
}

class SetupActivity : androidx.activity.ComponentActivity() {
    override fun onCreate(state: android.os.Bundle?) {
        super.onCreate(state)
        val link = intent.dataString.orEmpty()
        if (runCatching { parseDefinition(link) }.isFailure) {
            android.widget.Toast.makeText(this,"Invalid habit setup",android.widget.Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        setContent {
            com.example.habit.ui.common.TrackerTheme {
                Surface {
                    androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier
                        .fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp)) {
                        Text("Review setup",style = MaterialTheme.typography.headlineSmall)
                        ShareSettings(emptyList(),link)
                        TextButton({ finish() }) { Text("Close") }
                    }
                }
            }
        }
    }
}

internal fun parseDefinition(input: String): JSONObject {
    require(input.startsWith(prefix) && input.length < 6000)
    val bytes = Base64.decode(input.removePrefix(prefix),flags)
    val decoded = GZIPInputStream(ByteArrayInputStream(bytes)).use { stream ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(1024)
        while (true) {
            val size = stream.read(buffer)
            if (size < 0) break
            require(output.size()+size <= 4096)
            output.write(buffer,0,size)
        }
        output.toString("UTF-8")
    }
    return JSONObject(decoded).also {
        require(it.getInt("version") == 1 && it.getString("name").length in 1..80 && it.getString("name").isNotBlank())
        require(it.getDouble("target") in 0.0..86400000.0)
        require(it.getString("type") in listOf("BOOLEAN","COUNT","DURATION","APP_USAGE","MODE_TIME","HEALTH_METRIC"))
    }
}

private suspend fun Context.importDefinition(data: JSONObject) {
    val db = database()
    val name = data.getString("name")
    val value = data.getInt("target")
    when (val type = data.getString("type")) {
        "HEALTH_METRIC" -> {
            val metric = Source.valueOf(data.getString("metric"))
            val min = data.optInt("minimum",0)
            require(min in 0..1440)
            AutoRepository(db).create(name,"Health",metric,value,
                if (data.has("exercise")) data.getInt("exercise") else null,min)
        }
        "MODE_TIME" -> db.createMode(name,value/60000,data.getInt("limit"))
        "APP_USAGE" -> {
            val pkg = data.getString("package")
            require(pkg.matches(Regex("[a-zA-Z0-9_.]{1,255}")))
            require(db.tracker().enabledApps().none { it.packageName == pkg })
            require(packageManager.getLaunchIntentForPackage(pkg) != null)
            EntryPointAccessors.fromApplication(applicationContext,UsageDependencies::class.java)
                .repository().updateApps(listOf(ProductiveApp(pkg,name,value/60000,true)))
        }
        else -> db.addManual(name,value,"Daily",type)
    }
}

@Composable
fun ShareSettings(habits: List<Habit>,initial: String = "") {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableIntStateOf(0) }
    val habit = habits.getOrNull(selected)
    var input by remember { mutableStateOf(initial) }
    var status by remember { mutableStateOf("") }
    val scanner = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        it.data?.getStringExtra("SCAN_RESULT")?.let { link -> input = link.take(6000) }
    }
    if (initial.isEmpty()) {
    Text("Share a compressed setup link. It includes the habit name, type, goal and source settings. No history, notes or tokens are included.")
    pick(habit?.name ?: "Choose a habit",habits.map { it.name }) { selected = it }
    Button(enabled = habit != null,onClick = {
        scope.launch {
            val link = context.database().definition(habit!!)
            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT,link),"Share setup"))
        }
    }) { Text("Share setup link") }
    HorizontalDivider()
    }
    OutlinedTextField(input,{ input = it.take(6000) },label = { Text("Paste setup link") })
    TextButton({
        try {
            scanner.launch(Intent("com.google.zxing.client.android.SCAN").putExtra("SCAN_MODE","QR_CODE_MODE"))
        } catch (_: ActivityNotFoundException) {
            status = "No compatible QR scanner. Scan with your camera and paste the setup link here."
        }
    }) { Text("Scan a setup QR") }
    val data = remember(input) { runCatching { parseDefinition(input.trim()) }.getOrNull() }
    if (data != null) {
        Text("${data.getString("name")} · ${data.getString("type")} · ${data.getInt("target")}")
        if (data.has("package")) Text(data.getString("package"))
        Button({
            scope.launch {
                status = try {
                    context.importDefinition(data)
                    input = ""
                    "Setup imported"
                } catch (_: Exception) { "Cannot import. Check the definition and installed apps. Existing enabled apps are kept." }
            }
        }) { Text("Import habit") }
    } else if (input.isNotBlank()) Text("Invalid setup link")
    Text(status)
}

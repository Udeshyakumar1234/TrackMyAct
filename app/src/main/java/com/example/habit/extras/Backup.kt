package com.example.habit.extras

import android.content.*
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.room.withTransaction
import androidx.work.*
import com.example.habit.data.db.*
import com.example.habit.data.health.rule
import com.example.habit.data.modes.ModeRepository
import com.example.habit.data.usage.UsageDependencies
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.*
import java.time.*
import java.util.concurrent.TimeUnit

private val tables = listOf("HabitGroup","Habit","DayProgress","HealthDaily","ExerciseSessionEntity",
    "SleepSessionEntity","ProductiveApp","AppUsageDaily","FocusMode","ModeSession","CheckInNote")

internal suspend fun TrackerDatabase.snapshot(): JSONObject = withTransaction {
    val result = JSONObject().put("trackMyAct",1)
    for (table in tables) {
        val array = JSONArray()
        openHelper.readableDatabase.query("SELECT * FROM $table").use { cursor ->
            val names = cursor.columnNames
            while (cursor.moveToNext()) {
                val row = JSONObject()
                names.forEachIndexed { i,name ->
                    row.put(name,when (cursor.getType(i)) {
                        Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                        Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(i)
                        Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(i)
                        else -> cursor.getString(i)
                    })
                }
                array.put(row)
            }
        }
        result.put(table,array)
    }
    result
}

internal suspend fun TrackerDatabase.restore(data: JSONObject) = withTransaction {
    require(data.getInt("trackMyAct") == 1)
    val sql = openHelper.writableDatabase
    for (table in tables) {
        val rows = data.getJSONArray(table)
        val columns = sql.query("SELECT * FROM $table LIMIT 0").use { it.columnNames }
        sql.execSQL("DELETE FROM $table")
        val insert = "INSERT INTO $table (${columns.joinToString()}) VALUES (${columns.joinToString { "?" }})"
        sql.compileStatement(insert).use { stmt ->
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                for ((index,key) in columns.withIndex()) {
                    val n = index+1
                    when (val v = row.get(key)) {
                        JSONObject.NULL -> stmt.bindNull(n)
                        is String -> stmt.bindString(n,v)
                        is Double -> stmt.bindDouble(n,v)
                        is Number -> stmt.bindLong(n,v.toLong())
                        else -> error("Invalid field")
                    }
                }
                stmt.executeInsert()
            }
        }
    }
    val dao = tracker()
    val modes = dao.observeFocusMode().first()
    val sessions = dao.observeModeSession().first()
    val habits = dao.observeHabit().first()
    val ids = habits.map { it.id }.toSet()
    require(sessions.count { it.endTs == null } <= 1)
    val now = System.currentTimeMillis()
    for (s in sessions) {
        ZoneId.of(s.zoneId)
        require(s.startTs in 0..now+86400000L && (s.endTs ?: now+86400000L) >= s.startTs && modes.any { it.id == s.modeId })
    }
    for (h in habits) {
        require(h.createdAt in 0..now+86400000L && h.targetValue.isFinite())
        JSONObject(h.sourceConfigJson)
        if (h.type == "HEALTH_METRIC") h.rule()
    }
    modes.forEach { m ->
        require(m.dailyTargetMin in 1..1440 && m.maxSessionMin in 1..1440)
        require(habits.any { it.type == "MODE_TIME" && JSONObject(it.sourceConfigJson).optLong("modeId") == m.id })
    }
    require(dao.observeDayProgress().first().all { it.habitId in ids && it.ratio in 0f..1f && it.epochDay in -100000..100000L })
}

private fun setting(key: String) = key in listOf("rest","favorites","from","until","palette","amoled","displayMode","cells","textScale","roundCells","motion") ||
    key.matches(Regex("(need|weight)[0-9]+"))

private suspend fun Context.export(uri: Uri,csv: Boolean = false) = withContext(Dispatchers.IO) {
    val db = database()
    val output = if (csv) {
        val names = db.tracker().observeHabit().first().associate { it.id to it.name }
        buildString {
            appendLine("date,habitId,habit,value,target,ratio,completed,manual")
            db.tracker().observeDayProgress().first().forEach { p ->
                var name = names[p.habitId].orEmpty().replace("\"","\"\"")
                if (name.trimStart().firstOrNull() in listOf('=','+','-','@')) name = "'$name"
                appendLine("${LocalDate.ofEpochDay(p.epochDay)},${p.habitId},\"$name\",${p.value},${p.targetSnapshot},${p.ratio},${p.completed},${p.manualOverride}")
            }
        }
    } else {
        val config = JSONObject()
        options().all.filterKeys(::setting).forEach { (key,v) -> config.put(key,if (v is Set<*>) JSONArray(v) else v) }
        db.snapshot().put("preferences",config).toString()
    }
    requireNotNull(contentResolver.openOutputStream(uri,"wt")).bufferedWriter().use { it.write(output) }
}

private suspend fun Context.importFile(uri: Uri) = withContext(Dispatchers.IO) {
    val data = JSONObject(requireNotNull(contentResolver.openInputStream(uri)).bufferedReader().use { it.readText() })
    val settings = data.optJSONObject("preferences") ?: JSONObject()
    val editor = options().edit()
    options().all.keys.filter(::setting).forEach { editor.remove(it) }
    settings.keys().forEach { key ->
        if (setting(key)) when (key) {
            "rest","favorites" -> settings.getJSONArray(key).let { a -> editor.putStringSet(key,(0 until a.length()).map { a.getString(it) }.toSet()) }
            "from","until" -> editor.putLong(key,settings.getLong(key))
            "amoled","roundCells","motion" -> editor.putBoolean(key,settings.getBoolean(key))
            else -> editor.putInt(key,settings.getInt(key))
        }
    }
    database().restore(data)
    editor.remove("token").remove("quick").remove("quickName").apply()
    EntryPointAccessors.fromApplication(this@importFile,UsageDependencies::class.java).modes().reconcile()
    HabitWidget.refresh(this@importFile)
}

class BackupWorker(context: Context,params: WorkerParameters): CoroutineWorker(context,params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val prefs = context.options()
        val folder = prefs.getString("folder",null) ?: return Result.success()
        return try {
            val root = Uri.parse(folder)
            val dir = DocumentsContract.buildDocumentUriUsingTree(root,DocumentsContract.getTreeDocumentId(root))
            val uri = DocumentsContract.createDocument(context.contentResolver,dir,"application/json",
                "TrackMyAct-${LocalDate.now()}.json")
            context.export(requireNotNull(uri))
            prefs.edit().putString("lastBackup","Saved ${LocalDate.now()}").apply()
            Result.success()
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) {
            prefs.edit().putString("lastBackup","Backup failed. Check folder access.").apply()
            Result.retry()
        }
    }
}

@Composable
fun BackupSettings() {
    val context = LocalContext.current
    val prefs = context.options()
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(prefs.getString("lastBackup","").orEmpty()) }
    var restore by remember { mutableStateOf<Uri?>(null) }
    var scheduled by remember { mutableStateOf(prefs.contains("folder")) }
    fun run(task: suspend () -> Unit) {
        scope.launch {
            status = "Working…"
            status = try { task(); "Done" } catch (e: CancellationException) { throw e }
            catch (_: Exception) { "Could not complete. Check the file and folder permissions." }
        }
    }
    val json = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri -> if (uri != null) run { context.export(uri) } }
    val csv = rememberLauncherForActivityResult(CreateDocument("text/csv")) { uri -> if (uri != null) run { context.export(uri,true) } }
    val open = rememberLauncherForActivityResult(OpenDocument()) { restore = it }
    val folder = rememberLauncherForActivityResult(OpenDocumentTree()) { uri ->
        if (uri != null) run {
            context.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            prefs.edit().putString("folder",uri.toString()).apply()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("daily-backup",ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<BackupWorker>(1,TimeUnit.DAYS).build())
            scheduled = true
        }
    }
    Text("JSON includes private health, usage and journal history. Choose a trusted folder. Files are unencrypted.")
    Button({ json.launch("TrackMyAct-${LocalDate.now()}.json") }) { Text("Export JSON") }
    OutlinedButton({ csv.launch("Progress-${LocalDate.now()}.csv") }) { Text("Export daily progress CSV") }
    OutlinedButton({ folder.launch(null) }) { Text(if (scheduled) "Change daily backup folder" else "Choose daily backup folder") }
    if (scheduled) TextButton({
        prefs.edit().remove("folder").apply()
        WorkManager.getInstance(context).cancelUniqueWork("daily-backup")
        scheduled = false
    }) { Text("Stop daily backups") }
    OutlinedButton({ open.launch(arrayOf("*/*")) }) { Text("Restore JSON") }
    Text(status)
    restore?.let { uri ->
        AlertDialog(onDismissRequest = { restore = null },title = { Text("Replace all local records?") },
            text = { Text("This replaces current habits, sessions, health records and journal entries. Export a copy first. Automation will be disabled.") },
            confirmButton = { TextButton({ restore = null; run { context.importFile(uri) } }) { Text("Replace and restore") } },
            dismissButton = { TextButton({ restore = null }) { Text("Cancel") } })
    }
}

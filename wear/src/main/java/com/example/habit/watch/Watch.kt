package com.example.habit.watch

import android.content.*
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.wear.compose.material.*
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.google.android.gms.wearable.*
import org.json.*
import java.time.*

internal fun Context.cache() = getSharedPreferences("today",Context.MODE_PRIVATE)
internal fun today() = LocalDate.now().toEpochDay()
internal data class Goal(val id: Long,val created: Long,val name: String,val manual: Boolean,
    val target: Double,val value: Double,val ratio: Float,val pending: Boolean)

internal fun Context.goals(): List<Goal> {
    val prefs = cache()
    val state = JSONObject(prefs.getString("state","{}")!!)
    val day = today()
    val rows = state.optJSONArray("rows") ?: return emptyList()
    return List(rows.length()) { i ->
        val row = rows.getJSONObject(i)
        val id = row.getLong("id")
        val created = row.getLong("created")
        val same = state.getLong("day") == day
        val local = prefs.getString("pending$id",null)?.let { JSONObject(it) }
        val queued = local != null && local.getLong("day") == day && local.getLong("created") == created &&
            (!same || local.getLong("ts") > row.getLong("ts"))
        val target = row.optDouble("target",1.0)
        val value = if (queued) local!!.getDouble("value") else if (same) row.optDouble("value",0.0) else 0.0
        val ratio = if (queued) (value/target).coerceIn(0.0,1.0) else if (same) row.getDouble("ratio") else 0.0
        Goal(id,created,row.getString("name"),row.getBoolean("manual"),target,value,ratio.toFloat(),queued)
    }
}

private fun Context.notifySurfaces() {
    TileService.getUpdater(this).requestUpdate(ProgressTile::class.java)
    ComplicationDataSourceUpdateRequester.create(this,ComponentName(this,ProgressRing::class.java)).requestUpdateAll()
}

private fun Context.accept(item: DataItem) {
    if (item.uri.path != "/tma/state") return
    val json = DataMapItem.fromDataItem(item).dataMap.getString("payload") ?: return
    cache().edit().putString("state",json).apply()
    notifySurfaces()
}

class WatchSync : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        for (event in events) if (event.type == DataEvent.TYPE_CHANGED) accept(event.dataItem)
    }
}

class WatchActivity : ComponentActivity() {
    private var revision by mutableIntStateOf(0)
    private var status by mutableStateOf("Checking connection…")
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _,_ -> revision++ }
    private fun send(event: JSONObject) {
        val path = "/tma/log/${event.getLong("id")}/${event.getLong("ts")}"
        val bytes = event.toString().toByteArray()
        // Keep a separate retry record until Play services takes ownership,
        // including when a day rolls over before connectivity returns.
        val retry = "retry$path"
        cache().edit().putString(retry,event.toString()).apply()
        Wearable.getDataClient(this).putDataItem(PutDataRequest.create(path).setData(bytes).setUrgent())
            .addOnSuccessListener { cache().edit().remove(retry).apply() }
            .addOnFailureListener { status = "Saved locally · tap Sync to retry" }
        Wearable.getNodeClient(this).connectedNodes.addOnSuccessListener { nodes ->
            nodes.forEach { Wearable.getMessageClient(this).sendMessage(it.id,path,bytes) }
        }
    }
    private fun change(goal: Goal,value: Double) {
        val key = "pending${goal.id}"
        val last = cache().getString(key,null)?.let { JSONObject(it).getLong("ts") } ?: 0
        val event = JSONObject().put("ts",maxOf(System.currentTimeMillis(),last+1)).put("id",goal.id)
            .put("created",goal.created).put("day",today()).put("zone",ZoneId.systemDefault().id).put("value",value)
        cache().edit().putString(key,event.toString()).apply()
        send(event)
        notifySurfaces()
    }
    private fun refresh() {
        revision++
        Wearable.getDataClient(this).dataItems.addOnSuccessListener { buffer ->
            try { buffer.forEach { accept(it) } } finally { buffer.release() }
        }
        Wearable.getNodeClient(this).connectedNodes.addOnSuccessListener { nodes ->
            status = if (nodes.isEmpty()) "Offline · changes queue" else "Connected"
            nodes.forEach { Wearable.getMessageClient(this).sendMessage(it.id,"/tma/refresh",byteArrayOf()) }
        }.addOnFailureListener { status = "Check Google Play services" }
        cache().all.filterKeys { it.startsWith("retry/") }.values.forEach { send(JSONObject(it.toString())) }
        val pendingIds = goals().filter { it.pending }.map { it.id }.toSet()
        cache().all.filterKeys { it.startsWith("pending") }.values.forEach { raw ->
            val event = JSONObject(raw.toString())
            if (event.getLong("id") in pendingIds) send(event)
        }
    }
    override fun onResume() {
        super.onResume()
        cache().registerOnSharedPreferenceChangeListener(listener)
        refresh()
    }
    override fun onPause() {
        cache().unregisterOnSharedPreferenceChangeListener(listener)
        super.onPause()
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val list = remember(revision) { goals() }
                val loading = !cache().contains("state")
                val stale = JSONObject(cache().getString("state","{}")!!).optLong("day") != today()
                val mint = Color(0xff82edc1)
                LazyColumn(Modifier.fillMaxSize().background(Color.Black),contentPadding = PaddingValues(horizontal = 18.dp,vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Text("Today",color = mint,fontSize = 19.sp)
                        Text("${list.count { it.ratio >= 1 }} of ${list.size} complete")
                        Text(status,fontSize = 11.sp,color = Color.LightGray)
                    }
                    if (!loading && stale) item { Text("Waiting for today's data",fontSize = 12.sp) }
                    if (list.isEmpty()) item { Text("Open TrackMyAct on your phone and add a habit.",textAlign = TextAlign.Center) }
                    items(list,key = { it.id }) { goal ->
                        Column(Modifier.fillMaxWidth().background(Color(0xff16282b),MaterialTheme.shapes.medium).padding(7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(goal.name,textAlign = TextAlign.Center)
                            Text(if (goal.manual) "${goal.value.toInt()} / ${goal.target.toInt()}" else "${(goal.ratio*100).toInt()}% · Auto",color = mint)
                            if (goal.manual) Row(verticalAlignment = Alignment.CenterVertically) {
                                if (goal.target > 1) CompactButton({ change(goal,(goal.value-1).coerceAtLeast(0.0)) }) { Text("−") }
                                CompactButton({ change(goal,if (goal.ratio >= 1) 0.0 else goal.target) }) {
                                    Text(if (goal.ratio >= 1) "✓" else "○")
                                }
                                if (goal.target > 1) CompactButton({ change(goal,goal.value+1) }) { Text("+") }
                            }
                            if (goal.pending) Text("Pending",fontSize = 11.sp)
                        }
                    }
                    item { CompactChip(onClick = ::refresh,label = { Text("Sync") }) }
                }
            }
        }
    }
}

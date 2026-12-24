package com.example.habit

import android.content.Context
import androidx.room.withTransaction
import com.example.habit.core.progress.*
import com.example.habit.data.db.*
import com.example.habit.extras.*
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.*
import org.json.*
import java.time.*
import java.util.concurrent.TimeUnit

object WatchState {
    private val lock = Mutex()
    suspend fun push(context: Context) = withContext(Dispatchers.IO) {
        lock.withLock {
            val db = context.database()
            val day = today()
            val rows = db.withTransaction {
                val dao = db.tracker()
                val progress = dao.manualDay(day).first().associateBy { it.habitId }
                JSONArray().apply {
                    dao.observeHabit().first().filterNot { it.archived }.forEach { h ->
                        val p = progress[h.id]
                        put(JSONObject().put("id",h.id).put("name",h.name.take(80)).put("manual",h.manual)
                            .put("created",h.createdAt).put("ratio",p?.ratio?.toDouble() ?: 0.0)
                            .put("ts",p?.updatedAt ?: 0L).apply {
                                if (h.manual) put("target",p?.targetSnapshot ?: h.targetValue).put("value",p?.value ?: 0.0)
                            })
                    }
                }
            }
            val payload = JSONObject().put("day",day).put("rows",rows).toString()
            if (payload.toByteArray().size > 80000) return@withLock
            val request = PutDataMapRequest.create("/tma/state")
            request.dataMap.putString("payload",payload)
            Tasks.await(Wearable.getDataClient(context).putDataItem(request.asPutDataRequest().setUrgent()),8,TimeUnit.SECONDS)
        }
    }
}

class WatchBridge : WearableListenerService() {
    override fun onMessageReceived(event: MessageEvent) {
        if (event.path == "/tma/refresh") runBlocking { runCatching { WatchState.push(applicationContext) } }
        else if (event.path.startsWith("/tma/log/")) applyEvent(event.data)
    }

    override fun onDataChanged(events: DataEventBuffer) {
        for (event in events) {
            val item = event.dataItem
            if (event.type != DataEvent.TYPE_CHANGED || item.uri.path?.startsWith("/tma/log/") != true) continue
            if (applyEvent(item.data ?: continue)) Wearable.getDataClient(this).deleteDataItems(item.uri)
        }
    }

    private fun applyEvent(bytes: ByteArray): Boolean = runBlocking {
        runCatching {
            val json = JSONObject(String(bytes,Charsets.UTF_8))
            val id = json.getLong("id")
            val ts = json.getLong("ts")
            val day = Instant.ofEpochMilli(ts).atZone(ZoneId.of(json.getString("zone"))).toLocalDate().toEpochDay()
            val value = json.getDouble("value")
            val db = applicationContext.database()
            db.withTransaction {
                val dao = db.tracker()
                val h = dao.observeHabit().first().find { it.id == id && it.manual && !it.archived &&
                    it.createdAt == json.getLong("created") } ?: return@withTransaction
                val old = dao.progress(id,day)
                if (ts < h.createdAt || !watchWrite(old?.updatedAt ?: 0,ts,System.currentTimeMillis(),value)) return@withTransaction
                val goal = old?.targetSnapshot ?: h.targetValue
                dao.save(DayProgress(id,day,value,goal,RatioCalculator.ratio(value,goal,h.type),value >= goal,true,ts))
            }
            WatchState.push(applicationContext)
        }.isSuccess
    }
}

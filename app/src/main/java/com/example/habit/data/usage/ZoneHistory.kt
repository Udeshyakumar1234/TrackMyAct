package com.example.habit.data.usage

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.ZoneId

// Keep only zone transitions needed to reconstruct the two mutable local days.
object ZoneHistory {
    @Synchronized
    fun record(context: Context): Map<Long, ZoneId> {
        val prefs = context.getSharedPreferences("usage-zones", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val changes = prefs.all.entries.associate { it.key.toLong() to ZoneId.of(it.value as String) }
            .toSortedMap()
        if (changes.isEmpty()) changes[0L] = zone
        if (changes[changes.lastKey()] != zone) changes[now] = zone
        val baseline = changes.keys.lastOrNull { it < now - 4 * 86400000L }
        if (baseline != null && baseline > 0) {
            val previous = changes.getValue(baseline)
            changes.keys.removeAll { it <= baseline }
            changes[0L] = previous
        }
        val edit = prefs.edit().clear()
        changes.forEach { (time, value) -> edit.putString(time.toString(), value.id) }
        edit.apply()
        return changes
    }
}

class ZoneChangedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_TIMEZONE_CHANGED) {
            ZoneHistory.record(context)
            UsageSyncWorker.schedule(context)
        }
    }
}

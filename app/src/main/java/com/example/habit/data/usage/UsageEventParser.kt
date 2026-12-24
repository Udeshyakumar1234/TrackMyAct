package com.example.habit.data.usage

import com.example.habit.core.time.SessionSplitter
import java.time.ZoneId

enum class EventKind { RESUME, PAUSE, STOP, SCREEN_OFF, SCREEN_ON, SHUTDOWN }
data class UsageEvent(val time: Long, val pkg: String, val kind: EventKind, val activity: String? = null)
data class EpochDayAndPackage(val epochDay: Long, val packageName: String)

object UsageEventParser {
    fun parseZones(
        events: List<UsageEvent>, packages: Set<String>, start: Long, end: Long,
        zones: Map<Long, ZoneId>
    ): Map<EpochDayAndPackage, Long> {
        val totals = mutableMapOf<EpochDayAndPackage, Long>()
        val changes = zones.toSortedMap().entries.toList()
        for ((i, entry) in changes.withIndex()) {
            val from = maxOf(start, entry.key)
            val until = minOf(end, changes.getOrNull(i + 1)?.key ?: end)
            if (until <= from) continue
            for ((key, ms) in parse(events, packages, from, until, entry.value)) {
                totals[key] = totals.getOrDefault(key, 0L) + ms
            }
        }
        return totals
    }

    // Count the union of resumed activities in each package. A delayed STOP for
    // the previous screen must not close the current screen's session.
    private class Session(val start: Long) {
        val active = mutableSetOf<String?>()
    }

    // Events before the window may establish an already-running session.
    fun parse(
        events: Iterable<UsageEvent>, trackedPackages: Set<String>,
        windowStart: Long, windowEnd: Long, zoneId: ZoneId
    ): Map<EpochDayAndPackage, Long> {
        val open = mutableMapOf<String, Session>()
        val totals = mutableMapOf<EpochDayAndPackage, Long>()
        fun close(pkg: String, end: Long) {
            val start = open.remove(pkg)?.start ?: return
            for (slice in SessionSplitter.splitByLocalDay(maxOf(start, windowStart), end, zoneId)) {
                val key = EpochDayAndPackage(slice.epochDay, pkg)
                totals[key] = totals.getOrDefault(key, 0L) + slice.durationMs
            }
        }
        fun closeAll(time: Long) = open.keys.toList().forEach { close(it, time) }
        var interactive = true
        for (event in events.sortedBy { it.time }) {
            if (event.time >= windowEnd) break
            when (event.kind) {
                EventKind.SCREEN_ON -> interactive = true
                EventKind.SCREEN_OFF, EventKind.SHUTDOWN -> {
                    closeAll(event.time)
                    interactive = event.kind == EventKind.SHUTDOWN
                }
                EventKind.RESUME -> if (interactive && event.pkg in trackedPackages) {
                    open.getOrPut(event.pkg) { Session(event.time) }.active.add(event.activity)
                }
                EventKind.PAUSE, EventKind.STOP -> {
                    val session = open[event.pkg] ?: continue
                    // Some devices report only package names. Fall back to package
                    // boundaries when matching an anonymous lifecycle event.
                    if (event.activity == null || (session.active.size == 1 && null in session.active)) {
                        close(event.pkg, event.time)
                    } else {
                        session.active.remove(event.activity)
                        if (session.active.isEmpty()) close(event.pkg, event.time)
                    }
                }
            }
        }
        closeAll(windowEnd)
        return totals
    }
}

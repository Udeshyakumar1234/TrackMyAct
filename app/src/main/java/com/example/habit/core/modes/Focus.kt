package com.example.habit.core.modes

import com.example.habit.core.time.*
import java.time.*

fun nextMode(current: Long?, requested: Long): Long? = requested.takeUnless { it == current }

// Include an open zero-length slice when the clock is exactly at midnight.
fun splitFocus(start: Long, now: Long, zone: ZoneId): List<DaySlice> {
    val end = maxOf(start,now)
    val slices = SessionSplitter.splitByLocalDay(start,end,zone)
    val day = Instant.ofEpochMilli(end).atZone(zone).toLocalDate().toEpochDay()
    return if (slices.lastOrNull()?.epochDay == day) slices else slices + DaySlice(day,end,end)
}

fun addHours(bins: LongArray, start: Long, end: Long, zone: ZoneId) {
    var cursor = start
    while (cursor < end) {
        val time = Instant.ofEpochMilli(cursor).atZone(zone)
        val stop = minOf(end,time.withMinute(0).withSecond(0).withNano(0).plusHours(1).toInstant().toEpochMilli())
        bins[time.hour] += stop - cursor
        cursor = stop
    }
}

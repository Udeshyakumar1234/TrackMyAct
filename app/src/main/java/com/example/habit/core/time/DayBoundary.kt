package com.example.habit.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object DayBoundary {
    fun rangeFor(epochDay: Long, zoneId: ZoneId): LongRange {
        val day = LocalDate.ofEpochDay(epochDay)
        return day.atStartOfDay(zoneId).toInstant().toEpochMilli() until
            day.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
    }
}

data class DaySlice(val epochDay: Long, val startTs: Long, val endTs: Long) {
    val durationMs: Long get() = endTs - startTs
}

object SessionSplitter {
    fun splitByLocalDay(startTs: Long, endTs: Long, zoneId: ZoneId): List<DaySlice> = buildList {
        var cursor = startTs
        while (cursor < endTs) {
            val day = Instant.ofEpochMilli(cursor).atZone(zoneId).toLocalDate().toEpochDay()
            val stop = minOf(endTs, DayBoundary.rangeFor(day, zoneId).last + 1)
            add(DaySlice(day, cursor, stop))
            cursor = stop
        }
    }
}

package com.example.habit

import com.example.habit.core.progress.*
import com.example.habit.core.time.*
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class DomainTest {
    private val zone = ZoneId.of("America/New_York")
    private fun ts(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()

    @Test fun daylightSaving() {
        for ((date, hours) in listOf("2025-03-09" to 23L, "2025-11-02" to 25L)) {
            val range = DayBoundary.rangeFor(LocalDate.parse(date).toEpochDay(), zone)
            assertEquals(hours * 3600000, range.last - range.first + 1)
            val slices = SessionSplitter.splitByLocalDay(range.first - 1, range.last + 2, zone)
            assertEquals(listOf(1L, hours * 3600000, 1L), slices.map { it.durationMs })
        }
    }

    @Test fun midnight() {
        val slices = SessionSplitter.splitByLocalDay(ts("2025-01-01T23:30"), ts("2025-01-02T01:15"), zone)
        assertEquals(listOf(30L, 75L), slices.map { it.durationMs / 60000 })
        assertEquals(slices.first().endTs, slices.last().startTs)
        assertTrue(SessionSplitter.splitByLocalDay(1, 1, zone).isEmpty())
    }

    @Test fun ratios() {
        assertEquals(0f, RatioCalculator.ratio(1.0, 0.0, "COUNT"))
        assertEquals(1f, RatioCalculator.ratio(0.0, 0.0, "QUIT"))
        assertEquals(0f, RatioCalculator.ratio(1.0, 1.0, "QUIT"))
        assertEquals(1f, RatioCalculator.ratio(9.0, 2.0, "COUNT"))
        assertEquals(0.5f, RatioCalculator.ratio(1.0, 2.0, "COUNT"))
    }

    @Test fun year() {
        val days = 1L..365L
        assertEquals(StreakResult(365,365,0), StreakEngine.compute(days, days.associateWith { 1f }, 365, 0))
    }

    @Test fun freezeRestAndReset() {
        val done = mapOf(1L to 1f, 5L to 1f)
        val due = listOf(1L, 3L, 5L, 6L)
        assertEquals(StreakResult(2,2,1), StreakEngine.compute(due, done, 6, 1))
        assertEquals(StreakResult(0,2,1), StreakEngine.compute(due, done, 7, 1))
    }

    @Test fun strength() {
        assertEquals(8f, StrengthScore.update(0f, 1f))
        assertEquals(46f, StrengthScore.update(50f, 0f))
        assertEquals(100f, StrengthScore.update(100f, 2f))
    }
}

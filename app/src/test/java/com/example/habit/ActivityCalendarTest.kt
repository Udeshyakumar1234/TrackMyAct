package com.example.habit

import com.example.habit.core.health.*
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class ActivityCalendarTest {
    @Test fun sixWeeksAndLeapDays() {
        val grid = monthGrid(YearMonth.of(2026,8))
        assertEquals(42,grid.size)
        assertEquals(DayOfWeek.SUNDAY,grid.first().dayOfWeek)
        assertEquals(DayOfWeek.SATURDAY,grid.last().dayOfWeek)
        assertTrue(LocalDate.of(2024,2,29) in monthGrid(YearMonth.of(2024,2)))
    }
    @Test fun totalsAndCompleteDaysExcludeSpilloverAndFuture() {
        val day = LocalDate.of(2026,12,2)
        val values = activityMetrics.associateWith {
            mapOf(day.minusDays(2) to 20.0, day.minusDays(1) to 10.0, day to 9.0, day.plusDays(1) to 40.0)
        }
        val stats = activityMonth(YearMonth.from(day),day,values,activityMetrics.associateWith { 10 })
        assertEquals(2,stats.elapsed)
        assertEquals(setOf(day.minusDays(1)),stats.achieved)
        assertEquals(19.0,stats.totals[Measure.STEPS])
        val missing = activityMonth(YearMonth.from(day),day,values-Measure.DISTANCE_M,activityMetrics.associateWith { 10 })
        assertTrue(missing.achieved.isEmpty())
        assertNull(missing.totals[Measure.DISTANCE_M])
    }
}

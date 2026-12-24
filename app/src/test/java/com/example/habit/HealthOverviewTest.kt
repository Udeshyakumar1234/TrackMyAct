package com.example.habit

import com.example.habit.core.health.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class HealthOverviewTest {
    private val date = LocalDate.of(2026, 1, 1)

    @Test fun calendarCrossesYearBoundary() {
        val week = calendarWeek(date)
        assertEquals(LocalDate.of(2025,12,28), week.first())
        assertEquals(date, week[4])
        assertEquals(week, calendarWeek(week.last()))
    }

    @Test fun averagesIgnoreGapsAndIncludeZero() {
        val data = mapOf(date to 100.0, date.minusDays(2) to 0.0, date.plusDays(1) to 500.0)
        assertEquals(listOf(0.0, null, 100.0), data.window(date, 3))
        assertEquals(50.0, data.window(date, 7).measuredAverage())
        assertNull(data.window(date.minusDays(3), 90).measuredAverage())
    }

    @Test fun missingAndExceededGoals() {
        assertNull(progress(null, 100))
        assertEquals(0f, progress(0.0, 100))
        assertEquals(.5f, progress(50.0, 100))
        assertEquals(1f, progress(140.0, 100))
    }

    @Test fun paceRespectsUnits() {
        assertEquals("5:30 /km", pace(1650000, 5000.0))
        assertNull(pace(1, 0.0))
    }
}

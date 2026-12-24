package com.example.habit

import com.example.habit.core.health.*
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class AutoGoalTest {
    @Test fun retroactiveImportKeepsOldGoal() {
        val goal = AutoGoal(Source.STEPS, mapOf(0L to 4000.0, 5L to 8000.0))
        assertEquals(4000.0, goal.target(4), 0.0)
        assertEquals(8000.0, goal.target(5), 0.0)
        assertEquals(.5f, goal.ratio(4000.0, goal.target(5)))
        assertNull(goal.value(HealthInput()))
        assertEquals(0.0, goal.value(HealthInput(mapOf("STEPS" to 0.0))))
    }
    @Test fun minimumDurationAndTypeAreBothRequired() {
        val goal = AutoGoal(Source.SESSIONS, mapOf(0L to 1.0), 4, 20)
        val input = HealthInput(sessions = listOf(Exercise(4,1200000),Exercise(4,1199999),Exercise(2,1300000)))
        assertEquals(1.0, goal.value(input))
        assertEquals(0.0, goal.value(HealthInput(sessions = emptyList())))
        assertNull(goal.value(HealthInput()))
    }
    @Test fun mainSleepUsesLocalClockAndIgnoresNap() {
        val start = Instant.parse("2026-01-01T17:20:00Z").toEpochMilli()
        val zone = ZoneOffset.ofHoursMinutes(5,30)
        val input = HealthInput(sleep = listOf(Night(start,start+28800000,zone,480),
            Night(start+54000000,start+54900000,zone,15)))
        val goal = AutoGoal(Source.BEDTIME, mapOf(0L to 1380.0))
        assertEquals(1370.0, goal.value(input))
        assertEquals(410.0, goal.copy(source = Source.WAKE).value(input))
        assertEquals(1f, goal.ratio(1370.0, 1380.0))
        assertEquals(0f, goal.ratio(1380.0, 1380.0))
        assertEquals(0f, goal.ratio(30.0, 1380.0))
        assertEquals(1f, goal.ratio(1370.0, 30.0))
    }
}

package com.example.habit

import com.example.habit.core.apps.*
import org.junit.Assert.*
import org.junit.Test

class AppSummaryTest {
    @Test fun nudgesNeedMeasuredProgressBelowHalf() {
        assertTrue(shouldNudge(0f))
        assertFalse(shouldNudge(.5f))
        assertFalse(shouldNudge(null))
    }
    @Test fun extraTimeDoesNotCompleteAnotherApp() {
        val result = productive(listOf(AppDay(200.0,30.0,1f),AppDay(0.0,90.0,0f)))
        assertEquals(AppDay(200.0,120.0,.25f), result)
        assertNull(productive(emptyList()))
    }

    @Test fun shortSessionsDisplaySecondsWithoutRoundingUpToGoal() {
        assertEquals("5m", trackedDuration(5.0))
        assertEquals("1m 59s", trackedDuration(119999.0 / 60000))
        assertEquals("24s", trackedDuration(0.4))
        assertEquals("<1s", trackedDuration(0.001))
        assertEquals("0m", trackedDuration(0.0))
    }

    @Test fun format() {
        assertEquals("<1", minuteLabel(0.4))
        assertEquals("0", minuteLabel(0.0))
        assertEquals("<1m", duration(0.2))
        assertEquals("1h 15m", duration(75.0))
    }
}

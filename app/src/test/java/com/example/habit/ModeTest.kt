package com.example.habit

import com.example.habit.core.modes.*
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class ModeTest {
    @Test fun toggleOrSwitch() {
        assertEquals(1L,nextMode(null,1))
        assertNull(nextMode(1,1))
        assertEquals(2L,nextMode(1,2))
    }
    @Test fun midnightAndHistogram() {
        val hour = 3600000L
        val slices = splitFocus(23*hour,25*hour,ZoneOffset.UTC)
        assertEquals(listOf(hour,hour),slices.map { it.durationMs })
        assertEquals(2,splitFocus(23*hour,24*hour,ZoneOffset.UTC).size)
        val bins = LongArray(24)
        addHours(bins,23*hour,25*hour,ZoneOffset.UTC)
        assertEquals(hour,bins[23])
        assertEquals(hour,bins[0])
        assertEquals(2*hour,bins.sum())
    }
}

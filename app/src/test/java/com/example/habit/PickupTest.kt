package com.example.habit
import com.example.habit.core.modes.Motion
import org.junit.Assert.*
import org.junit.Test
class PickupTest {
    @Test fun stationaryAndInterrupted() {
        val detector = Motion()
        for (i in 0..36000) assertNull(detector.sample(i*100L,9.8))
        for (i in 1..200) assertNull(detector.sample(3600000+i*100L,9.0+i%2*2))
        assertNull(detector.sample(3630000,10.0))
    }
    @Test fun sustainedReturnsOriginalStart() {
        val detector = Motion()
        val hit = (0..280).firstNotNullOf { detector.sample(1000+it*100L,9.0+it%2*2) }
        assertEquals(1000L,hit)
    }
}

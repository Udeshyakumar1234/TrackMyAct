package com.example.habit
import com.example.habit.core.progress.watchWrite
import org.junit.Assert.*
import org.junit.Test

class WatchTest {
    @Test fun offlineOrdering() {
        assertTrue(watchWrite(12,13,15,3.0))
        assertFalse(watchWrite(12,12,15,3.0))
        assertFalse(watchWrite(12,11,15,2.0))
        assertFalse(watchWrite(12,13,15,-1.0))
        assertFalse(watchWrite(12,13,15,Double.NaN))
        assertFalse(watchWrite(12,9999999,15,2.0))
    }
}

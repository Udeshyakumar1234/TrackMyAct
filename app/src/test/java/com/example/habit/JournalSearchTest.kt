package com.example.habit

import com.example.habit.core.progress.JournalIndex
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class JournalSearchTest {
    private val day = LocalDate.of(2026,12,21)
    private val index = JournalIndex(day,"Reading","Loved the ending",5)
    @Test fun multipleFields() {
        assertTrue(index.matches("READ ending 2026-12 great",0,null,false,emptySet()))
        assertFalse(index.matches("ending missing",0,null,false,emptySet()))
    }
    @Test fun combinedFilters() {
        val favorites = setOf(day.toString())
        assertTrue(index.matches("",5,day,true,favorites))
        assertFalse(index.matches("",4,day,true,favorites))
        assertFalse(index.matches("",5,day.plusDays(1),true,favorites))
        assertFalse(index.matches("",5,day,true,emptySet()))
    }
}

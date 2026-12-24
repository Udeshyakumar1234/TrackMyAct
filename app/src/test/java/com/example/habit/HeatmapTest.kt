package com.example.habit

import com.example.habit.core.heatmap.HeatmapGrid
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class HeatmapTest {
    @Test fun spacingAndPinnedAxis() {
        val end = LocalDate.of(2026,1,7)
        val grid = HeatmapGrid(end,53,DayOfWeek.SUNDAY)
        for ((step,gap) in listOf(21f to 4f,28f to 6f,36f to 8f)) {
            val x = 52*step
            assertEquals(end,grid.hit(x+1,3*step+1,step,gap,x-2))
            assertNull(grid.hit(x+step-gap+1,3*step,step,gap,0f))
            assertNull(grid.hit(x,3*step,step,gap,x+1))
            assertNull(grid.hit(x,4*step,step,gap,0f))
        }
    }
    @Test fun allYearStartsAndWeekOrigins() {
        val starts = (2000..2027).map { LocalDate.of(it, 1, 1) }
        assertEquals(7, starts.map { it.dayOfWeek }.toSet().size)
        for (jan in starts) for (first in DayOfWeek.values()) {
            val end = jan.plusYears(1).minusDays(1)
            val grid = HeatmapGrid(end, 53, first)
            assertEquals(first, grid.start.dayOfWeek)
            assertEquals(end, grid.date(52, (end.dayOfWeek.value - first.value + 7) % 7))
            assertNull(grid.date(53, 0))
        }
    }

    @Test fun emptyZeroPartialAndFull() {
        val grid = HeatmapGrid(LocalDate.of(2026,1,4), 1, DayOfWeek.SUNDAY)
        assertNull(grid.date(0,1))
        assertNull(grid.level(null,true))
        assertEquals(0f, grid.level(0f,true))
        assertEquals(.5f, grid.level(.6f,true))
        assertEquals(.6f, grid.level(.6f,false))
        assertEquals(1f, grid.level(1f,true))
    }
}

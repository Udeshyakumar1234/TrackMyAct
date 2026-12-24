package com.example.habit
import com.example.habit.core.progress.*
import org.junit.Assert.*
import org.junit.Test

class ExtrasTest {
    @Test fun protection() {
        val days = (1L..28L).associateWith { 1f }
        assertEquals(3,score(days,1,28).freezes)
        assertEquals(28,score(days,1,32).streak)
        assertEquals(0,score(days,1,33).streak)
        assertEquals(3,score(days,1,34,breaks = 29L..34L).freezes)
        assertEquals(1,score(mapOf(1L to 1f),1,3,setOf(6)).streak)
        assertEquals(8f,score(mapOf(1L to 1f),1,1).strength)
    }
    @Test fun evidence() {
        val a = (1L..30L).associateWith { it/30f }
        assertNull(correlation(a,a,29))
        assertEquals(-1.0,correlation(a,a.mapValues { 1-it.value },30)!!,.0001)
        assertNull(correlation(a,a,120))
        assertNull(correlation(a,a.mapValues { 1f },30))
    }
    @Test fun goalsAndReview() {
        val points = listOf(1f,0f)
        assertEquals(0f,groupRatio(points,"ALL"))
        assertEquals(1f,groupRatio(points,"ANY_N",1))
        assertEquals(.75f,groupRatio(points,"WEIGHTED",weights = listOf(3,1)))
        val r = review(mapOf("A" to mapOf(2L to 1f,3L to 1f,4L to .5f)),1L..4L)
        assertEquals(2,r.best)
        assertEquals(2,r.total)
        assertEquals("A",r.improved)
    }
}

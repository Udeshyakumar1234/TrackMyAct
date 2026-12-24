package com.example.habit.data.health

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class HealthRulesTest {
    @Test fun wakeDayUsesRecordOffsetAndIncludesNapsOnce() {
        val zone = ZoneOffset.ofHoursMinutes(5,30)
        val night = Interval(Instant.parse("2026-12-16T17:30:00Z"), Instant.parse("2026-12-17T01:30:00Z"))
        val nap = Interval(Instant.parse("2026-12-17T08:00:00Z"), Instant.parse("2026-12-17T08:25:00Z"))
        assertNotEquals(night.start.dayAt(zone), night.end.dayAt(zone))
        assertEquals(night.end.dayAt(zone), nap.end.dayAt(zone))
        assertEquals(listOf(night, nap), sleepWindows(listOf(nap, night, night)))
        assertEquals(Instant.EPOCH.dayAt(ZoneOffset.UTC) + 1,
            Instant.parse("1970-01-01T19:00:00Z").dayAt(zone))
    }

    @Test fun stageFractionsAccumulateBeforeRounding() {
        assertEquals(mapOf(Phase.DEEP to 1, Phase.AWAKE to 2), stageMinutes(listOf(
            Phase.DEEP to 33000L, Phase.AWAKE to 120000L, Phase.DEEP to 30000L)))
    }

    @Test fun recentAlwaysRefreshesTwoDaysAndOnlyAccessibleChanges() {
        assertEquals(listOf(100L,99L,71L), recentDays(100,30,setOf(71,70,101,99)))
        assertEquals(listOf(100L,99L), recentDays(100,365,emptySet()))
    }

    @Test fun backfillResumesFromLastCommittedDay() {
        var plan = ImportPlan(1000,365)
        repeat(17) { plan = plan.advance() }
        assertEquals(983L, plan.chunk().first())
        assertEquals(30, plan.chunk().size)
        assertEquals(5, plan.copy(done = 360).chunk().size)
        assertTrue(plan.copy(done = 365).chunk().isEmpty())
        assertEquals(30, ImportPlan(1000,30).chunk().size)
    }
}

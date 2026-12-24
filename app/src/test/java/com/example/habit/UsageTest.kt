package com.example.habit

import com.example.habit.data.usage.*
import com.example.habit.data.usage.EventKind.*
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageTest {
    @Test fun lockedResumesAreIgnoredUntilInteractiveOrReboot() {
        for (wake in listOf(SCREEN_ON, SHUTDOWN)) {
            val totals = parse(UsageEvent(1,"",SCREEN_OFF), UsageEvent(2,"a",RESUME),
                UsageEvent(7,"",wake), UsageEvent(8,"a",RESUME), UsageEvent(10,"a",STOP))
            assertEquals(mapOf(EpochDayAndPackage(0,"a") to 2L), totals)
        }
    }
    private val midnight = 86400000L
    private fun parse(vararg events: UsageEvent) =
        UsageEventParser.parse(events.toList(), setOf("a","b"), 0, midnight + 50, ZoneOffset.UTC)

    @Test fun overlapAndDuplicate() {
        val totals = parse(UsageEvent(1,"a",RESUME), UsageEvent(2,"a",RESUME),
            UsageEvent(3,"b",RESUME), UsageEvent(5,"a",PAUSE), UsageEvent(8,"b",STOP),
            UsageEvent(8,"other",RESUME))
        assertEquals(mapOf(EpochDayAndPackage(0,"a") to 4L, EpochDayAndPackage(0,"b") to 5L), totals)
    }

    @Test fun midnightAndStillOpen() {
        val totals = parse(UsageEvent(midnight - 10,"a",RESUME))
        assertEquals(mapOf(EpochDayAndPackage(0,"a") to 10L, EpochDayAndPackage(1,"a") to 50L), totals)
    }

    @Test fun screenOffAndShutdown() {
        for (end in listOf(SCREEN_OFF, SHUTDOWN)) {
            val totals = parse(UsageEvent(-5,"a",RESUME), UsageEvent(1,"b",RESUME),
                UsageEvent(6,"",end), UsageEvent(100,"a",STOP))
            assertEquals(mapOf(EpochDayAndPackage(0,"a") to 6L, EpochDayAndPackage(0,"b") to 5L), totals)
        }
    }

    @Test fun travelDoesNotMoveEarlierMinutes() {
        val totals = UsageEventParser.parseZones(listOf(UsageEvent(midnight - 200,"a", RESUME)),
            setOf("a"), 0, midnight, mapOf(0L to ZoneOffset.UTC, midnight - 100 to ZoneOffset.ofHours(2)))
        assertEquals(mapOf(EpochDayAndPackage(0,"a") to 100L, EpochDayAndPackage(1,"a") to 100L), totals)
    }

    @Test fun lateListStopDoesNotEndFiveMinuteEditorSession() {
        val result = parse(
            UsageEvent(0, "a", RESUME, "NotesList"),
            UsageEvent(1000, "a", PAUSE, "NotesList"),
            UsageEvent(1000, "a", RESUME, "Editor"),
            UsageEvent(1600, "a", STOP, "NotesList"),
            UsageEvent(300000, "a", PAUSE, "Editor")
        )
        val ms = result.getValue(EpochDayAndPackage(0, "a"))
        assertEquals(300000L, ms)
        assertEquals(1f, com.example.habit.core.progress.RatioCalculator.ratio(
            ms.toDouble(), 120000.0, "APP_USAGE"))
    }

    @Test fun overlappingScreensCountOnceAndLatePauseDoesNotCloseEditor() {
        val result = parse(UsageEvent(5,"a",RESUME,"List"), UsageEvent(10,"a",RESUME,"Editor"),
            UsageEvent(11,"a",PAUSE,"List"), UsageEvent(12,"a",STOP,"List"),
            UsageEvent(14,"a",RESUME,"Editor"), UsageEvent(20,"a",STOP,"Editor"))
        assertEquals(15L, result.getValue(EpochDayAndPackage(0,"a")))
    }

    @Test fun replayAfterClosingTrackerAndReopeningAcrossMidnight() {
        val events = listOf(UsageEvent(midnight-5,"a",RESUME,"List"),
            UsageEvent(midnight-2,"a",RESUME,"Editor"), UsageEvent(midnight,"a",STOP,"List"),
            UsageEvent(midnight+10,"",SCREEN_OFF), UsageEvent(midnight+20,"a",PAUSE,"Editor"))
        val expected = mapOf(EpochDayAndPackage(0,"a") to 5L, EpochDayAndPackage(1,"a") to 10L)
        repeat(2) { assertEquals(expected, parse(*events.toTypedArray())) }
    }
}

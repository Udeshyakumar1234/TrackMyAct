package com.example.habit.data.health

import java.time.Instant
import java.time.ZoneId

fun Instant.dayAt(zone: ZoneId): Long = atZone(zone).toLocalDate().toEpochDay()

data class Interval(val start: Instant, val end: Instant) {
    init { require(end > start) }
}

// Cover overlapping sleep records only once, even across multiple providers.
fun sleepWindows(sessions: List<Interval>): List<Interval> {
    val result = mutableListOf<Interval>()
    for (session in sessions.sortedBy { it.start }) {
        val last = result.lastOrNull()
        if (last == null || session.start >= last.end) result.add(session)
        else result[result.lastIndex] = Interval(last.start, maxOf(last.end, session.end))
    }
    return result
}

fun recentDays(today: Long, limit: Int, changed: Set<Long>): List<Long> =
    (setOf(today, today - 1) + changed).filter { it in today - limit + 1..today }.sortedDescending()

data class ImportPlan(val anchor: Long, val total: Int, val done: Int = 0) {
    init { require(total in 1..365 && done in 0..total) }
    fun chunk(): List<Long> = (done until minOf(done + 30, total)).map { anchor - it }
    fun advance() = copy(done = done + 1)
}

enum class Phase { DEEP, REM, LIGHT, AWAKE }
fun stageMinutes(stages: List<Pair<Phase, Long>>): Map<Phase, Int> =
    stages.groupBy { it.first }.mapValues { (_, entries) ->
        (entries.sumOf { it.second.coerceAtLeast(0L) } / 60000).toInt()
    }

package com.example.habit.core.health

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

enum class Measure(val title: String, val unit: String, val defaultGoal: Int?) {
    STEPS("Steps", "steps", 8000),
    ACTIVE_KCAL("Active calories", "kcal", 300),
    DISTANCE_M("Distance", "m", 5000),
    SLEEP_MIN("Sleep", "min", 480),
    AVG_HR("Heart rate", "bpm", null),
    WORKOUT("Workout time", "min", 30)
}

fun calendarWeek(date: LocalDate): List<LocalDate> {
    val first = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
    return (0L..6L).map(first::plusDays)
}

fun progress(value: Double?, goal: Int): Float? {
    require(goal > 0)
    return value?.let { (it / goal).coerceIn(0.0, 1.0).toFloat() }
}

typealias Readings = Map<LocalDate, Double>

fun Readings.window(end: LocalDate, count: Int): List<Double?> =
    List(count) { this[end.minusDays(count - it - 1L)] }

fun List<Double?>.measuredAverage(): Double? =
    filterNotNull().takeIf { it.isNotEmpty() }?.average()

fun pace(ms: Long, meters: Double): String? {
    if (ms <= 0 || meters <= 0) return null
    val seconds = Math.round(ms / meters)
    return "%d:%02d /km".format(seconds / 60, seconds % 60)
}

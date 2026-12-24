package com.example.habit.core.health

import java.time.LocalDate
import java.time.YearMonth

val activityMetrics = listOf(Measure.STEPS,Measure.DISTANCE_M,Measure.ACTIVE_KCAL)

fun monthGrid(month: YearMonth): List<LocalDate> {
    val first = calendarWeek(month.atDay(1)).first()
    val last = calendarWeek(month.atEndOfMonth()).last()
    return (first.toEpochDay()..last.toEpochDay()).map(LocalDate::ofEpochDay)
}

data class ActivityMonth(val elapsed: Int,val achieved: Set<LocalDate>,val totals: Map<Measure,Double?>)

fun activityMonth(month: YearMonth,today: LocalDate,history: Map<Measure,Readings>,goals: Map<Measure,Int>): ActivityMonth {
    val days = (1..month.lengthOfMonth()).map(month::atDay).filter { it <= today }
    val achieved = days.filter { day ->
        activityMetrics.all { (history[it]?.get(day) ?: -1.0) >= goals.getValue(it) }
    }
    return ActivityMonth(days.size,achieved.toSet(),activityMetrics.associateWith { metric ->
        days.mapNotNull { history[metric]?.get(it) }.takeIf { it.isNotEmpty() }?.sum()
    })
}

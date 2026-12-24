package com.example.habit.core.heatmap

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

class HeatmapGrid(val end: LocalDate, val weeks: Int, val first: DayOfWeek) {
    init { require(weeks > 0) }
    val start: LocalDate = end.with(TemporalAdjusters.previousOrSame(first)).minusWeeks(weeks - 1L)
    fun date(column: Int, row: Int): LocalDate? {
        if (column !in 0 until weeks || row !in 0..6) return null
        return start.plusDays(column * 7L + row).takeUnless { it > end }
    }

    fun hit(x: Float,y: Float,pitch: Float,gap: Float,scroll: Float): LocalDate? {
        if (x < scroll || y < 0 || x % pitch >= pitch-gap || y % pitch >= pitch-gap) return null
        return date((x/pitch).toInt(),(y/pitch).toInt())
    }

    fun level(value: Float?, quantise: Boolean): Float? {
        val ratio = value?.coerceIn(0f, 1f) ?: return null
        return if (quantise) (ratio * 4).roundToInt() / 4f else ratio
    }
}

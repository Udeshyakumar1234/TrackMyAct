package com.example.habit.core.progress

import java.time.LocalDate
import kotlin.math.*

data class Score(val streak: Int,val freezes: Int,val strength: Float,val best: Int)
fun score(days: Map<Long,Float>,first: Long,today: Long,rest: Set<Int> = emptySet(),
          breaks: LongRange = LongRange.EMPTY): Score {
    var bank = 0
    var streak = 0
    var earned = 0
    var strength = 0f
    var best = 0
    for (day in first..today) {
        if (day in breaks || LocalDate.ofEpochDay(day).dayOfWeek.value in rest) continue
        val value = days[day] ?: 0f
        if (day != today || day in days) strength = StrengthScore.update(strength,value)
        if (value >= 1f) {
            streak++
            best = max(best,streak)
            if (++earned == 7) {
                bank = min(3,bank+1)
                earned = 0
            }
        } else if (day < today) {
            earned = 0
            if (bank > 0) bank-- else streak = 0
        }
    }
    return Score(streak,bank,strength,best)
}

fun correlation(a: Map<Long,Float>,b: Map<Long,Float>,today: Long): Double? {
    val shared = a.keys.filter { it in today-89..today && it in b }
    if (shared.size < 30) return null
    fun centered(values: Map<Long,Float>): List<Double> {
        val data = shared.map { values.getValue(it) }
        val mean = data.average()
        return data.map { it-mean }
    }
    val x = centered(a)
    val y = centered(b)
    val denominator = sqrt(x.sumOf { it*it }*y.sumOf { it*it })
    if (denominator == 0.0) return null
    return (x.indices.sumOf { x[it]*y[it] }/denominator).takeIf { abs(it) > .4 }
}

fun groupRatio(values: List<Float>,rule: String,n: Int = 1,weights: List<Int> = emptyList()): Float {
    if (values.isEmpty()) return 0f
    return when (rule) {
        "ANY_N" -> values.sortedDescending().take(n.coerceIn(1,values.size)).average().toFloat()
        "WEIGHTED" -> {
            val w = values.indices.map { weights.getOrNull(it)?.coerceIn(1,100) ?: 1 }
            values.indices.sumOf { values[it].toDouble()*w[it] }.div(w.sum()).toFloat()
        }
        else -> values.min()
    }
}

data class Review(val total: Int,val best: Int,val day: Long?,val improved: String?)
fun review(data: Map<String,Map<Long,Float>>,range: LongRange): Review {
    val duration = range.last-range.first+1
    val totals = mutableMapOf<Long,Double>()
    var best = 0
    var total = 0
    var gain = 0.0
    var improved: String? = null
    for ((name,values) in data) {
        var streak = 0
        var difference = 0.0
        for (day in range) {
            val v = values[day] ?: 0f
            if (day in values) totals[day] = (totals[day] ?: 0.0)+v
            difference += v-(values[day-duration] ?: 0f)
            if (v >= 1) { total++; streak++; best = max(streak,best) } else streak = 0
        }
        if (difference > gain) { gain = difference; improved = name }
    }
    return Review(total,best,totals.maxByOrNull { it.value }?.key,improved)
}

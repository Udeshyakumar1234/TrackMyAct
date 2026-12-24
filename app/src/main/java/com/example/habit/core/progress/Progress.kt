package com.example.habit.core.progress

object RatioCalculator {
    fun ratio(value: Double, target: Double, type: String): Float = when {
        !value.isFinite() -> 0f
        type == "QUIT" -> if (value == 0.0) 1f else 0f
        !target.isFinite() || target <= 0 -> 0f
        else -> (value / target).coerceIn(0.0, 1.0).toFloat()
    }
}

data class StreakResult(val current: Int, val best: Int, val freezesUsed: Int)

object StreakEngine {
    // Schedule contains all due epoch days since creation, including missed dates.
    fun compute(
        schedule: Iterable<Long>, progressByDay: Map<Long, Float>,
        today: Long, freezesAvailable: Int
    ): StreakResult {
        var current = 0
        var best = 0
        var used = 0
        for (day in schedule.toSortedSet()) {
            if (day > today) break
            when {
                (progressByDay[day] ?: 0f) >= 1f -> current++
                day == today -> continue
                used < freezesAvailable -> used++
                else -> current = 0
            }
            best = maxOf(best, current)
        }
        return StreakResult(current, best, used)
    }
}

object StrengthScore {
    fun update(prev: Float, ratio: Float, alpha: Float = 0.08f): Float {
        require(prev.isFinite() && ratio.isFinite() && alpha in 0f..1f)
        val score = prev.coerceIn(0f, 100f)
        return score + alpha * (100f * ratio.coerceIn(0f, 1f) - score)
    }
}

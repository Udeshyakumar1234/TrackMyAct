package com.example.habit.core.health

import com.example.habit.core.progress.RatioCalculator
import java.time.Instant
import java.time.ZoneId

enum class Source(val title: String, val unit: String, val initial: Int) {
    STEPS("Steps", "steps", 8000),
    DISTANCE_M("Distance", "m", 5000),
    ACTIVE_KCAL("Active calories", "kcal", 300),
    SLEEP_MIN("Sleep duration", "min", 480),
    SESSIONS("Workout count", "sessions", 1),
    BEDTIME("Bed before", "time", 1380),
    WAKE("Wake before", "time", 420);

    val isTime get() = this == BEDTIME || this == WAKE
}

data class Exercise(val type: Int, val durationMs: Long)
data class Night(val start: Long, val end: Long, val zone: ZoneId, val minutes: Int)
data class HealthInput(
    val metrics: Map<String, Double> = emptyMap(),
    val sessions: List<Exercise>? = null,
    val sleep: List<Night> = emptyList()
)

data class AutoGoal(
    val source: Source, val targets: Map<Long, Double>,
    val exerciseType: Int? = null, val minMinutes: Int = 0
) {
    fun target(day: Long): Double = targets.filterKeys { it <= day }
        .maxByOrNull { it.key }?.value ?: targets.minBy { it.key }.value

    fun value(data: HealthInput): Double? = when (source) {
        Source.SESSIONS -> data.sessions?.count {
            (exerciseType == null || it.type == exerciseType) && it.durationMs >= minMinutes * 60000L
        }?.toDouble()
        Source.BEDTIME, Source.WAKE -> data.sleep.maxByOrNull { it.minutes }?.let {
            val ts = if (source == Source.BEDTIME) it.start else it.end
            (Instant.ofEpochMilli(ts).atZone(it.zone).toLocalTime().toSecondOfDay() / 60).toDouble()
        }
        else -> data.metrics[source.name]
    }

    fun ratio(value: Double, target: Double): Float {
        if (!source.isTime) return RatioCalculator.ratio(value, target, "HEALTH_METRIC")
        // A bedtime of 00:30 follows 23:00 on the same night.
        fun ordered(minute: Double) = if (source == Source.BEDTIME && minute < 720) minute + 1440 else minute
        return if (ordered(value) < ordered(target)) 1f else 0f
    }
}

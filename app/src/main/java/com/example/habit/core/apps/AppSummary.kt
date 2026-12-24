package com.example.habit.core.apps

data class AppDay(val minutes: Double, val target: Double, val ratio: Float)

fun productive(days: List<AppDay>): AppDay? {
    val target = days.sumOf { it.target }
    if (target <= 0) return null
    val weighted = days.sumOf { it.target * it.ratio.coerceIn(0f,1f) }
    return AppDay(days.sumOf { it.minutes }, target, (weighted / target).toFloat())
}

fun duration(minutes: Double): String {
    val whole = minutes.toInt()
    return when {
        whole >= 60 -> "${whole / 60}h ${whole % 60}m"
        minutes > 0 && whole == 0 -> "<1m"
        else -> "${whole}m"
    }
}

fun shouldNudge(ratio: Float?): Boolean = ratio != null && ratio in 0f..<0.5f

fun minuteLabel(minutes: Double): String = when {
    minutes > 0 && minutes < 1 -> "<1"
    else -> minutes.toInt().toString()
}

fun trackedDuration(minutes: Double): String {
    val seconds = Math.round(minutes * 60000) / 1000
    return when {
        minutes > 0 && seconds == 0L -> "<1s"
        seconds % 60 == 0L -> duration(minutes)
        seconds < 60 -> "${seconds}s"
        else -> "${duration(minutes)} ${seconds % 60}s"
    }
}

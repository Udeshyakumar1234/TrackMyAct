package com.example.habit.core.modes

// Sliding decisions use one-second windows of acceleration magnitude in m/s².
class Motion {
    private var start = -1L
    private var last = -1L
    private var moving = -1L
    private var count = 0
    private var sum = 0.0
    private var squares = 0.0
    fun sample(time: Long, magnitude: Double): Long? {
        if (last < 0 || time-last !in 0..500L) {
            start = time
            moving = -1
            count = 0
            sum = 0.0
            squares = 0.0
        }
        last = time
        count++
        sum += magnitude
        squares += magnitude*magnitude
        if (time-start < 1000) return null
        val mean = sum/count
        if (squares/count-mean*mean < .16) moving = -1
        else if (moving < 0) moving = start
        start = time
        count = 0
        sum = 0.0
        squares = 0.0
        return moving.takeIf { it >= 0 && time-it > 25000 }
    }
}

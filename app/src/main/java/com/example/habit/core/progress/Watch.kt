package com.example.habit.core.progress

// The live message and the persisted DataItem carry the same absolute update.
fun watchWrite(previous: Long,timestamp: Long,now: Long,amount: Double) =
    timestamp > previous && timestamp <= now+60000 && amount.isFinite() && amount in 0.0..1e12

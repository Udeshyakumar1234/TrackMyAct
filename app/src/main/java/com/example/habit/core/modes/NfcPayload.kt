package com.example.habit.core.modes

object NfcPayload {
    private val pattern = Regex("focus://mode/([A-Fa-f0-9]{8}(?:-[A-Fa-f0-9]{4}){3}-[A-Fa-f0-9]{12})")
    fun uri(uuid: String) = "focus://mode/$uuid"
    fun parse(uri: String?) = uri?.let { pattern.matchEntire(it)?.groupValues?.get(1)?.lowercase() }
}

class TapGate {
    private var last: String? = null
    private var time = 0L
    @Synchronized fun accept(id: String, now: Long): Boolean {
        if (id == last && now - time in 0L until 2000L) return false
        last = id
        time = now
        return true
    }
}

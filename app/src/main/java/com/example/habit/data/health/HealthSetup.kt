package com.example.habit.data.health

enum class Availability { Ready, NeedsInstallOrUpdate, Unavailable }
enum class SetupAction { Settings, Store }

val Availability.action: SetupAction?
    get() = when (this) {
        Availability.Ready -> SetupAction.Settings
        Availability.NeedsInstallOrUpdate -> SetupAction.Store
        Availability.Unavailable -> null
    }

enum class HealthType(val label: String) {
    STEPS("Steps"), DISTANCE("Distance"), ACTIVE_CALORIES_BURNED("Active calories"),
    SLEEP("Sleep"), EXERCISE("Workouts"), HEART_RATE("Heart rate");

    val permission: String get() = "android.permission.health.READ_$name"
}

const val HISTORY = "android.permission.health.READ_HEALTH_DATA_HISTORY"
const val BACKGROUND = "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND"

data class HealthAccess(
    val availability: Availability,
    val granted: Set<String> = emptySet(),
    val historySupported: Boolean = false,
    val backgroundSupported: Boolean = false,
    val failed: Boolean = false
) {
    val types = HealthType.entries.filterTo(mutableSetOf()) {
        availability == Availability.Ready && !failed && it.permission in granted
    }
    val connected = types.isNotEmpty()
    val days = if (connected && historySupported && HISTORY in granted) 365 else 30
    val background = connected && backgroundSupported && BACKGROUND in granted
}

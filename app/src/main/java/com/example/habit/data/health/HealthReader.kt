package com.example.habit.data.health

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.records.*
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.example.habit.data.db.*
import com.example.habit.data.health.HealthType.*
import java.time.*
import kotlin.reflect.KClass

internal val HealthType.recordClass: KClass<out Record>
    get() = when (this) {
        STEPS -> StepsRecord::class
        DISTANCE -> DistanceRecord::class
        ACTIVE_CALORIES_BURNED -> ActiveCaloriesBurnedRecord::class
        HEART_RATE -> HeartRateRecord::class
        SLEEP -> SleepSessionRecord::class
        EXERCISE -> ExerciseSessionRecord::class
    }

internal data class HealthDay(
    val totals: List<HealthDaily>,
    val workouts: List<ExerciseSessionEntity>,
    val sleep: List<SleepSessionEntity>,
    val checkedDay: Long? = null,
    val exerciseChecked: Boolean = false
)

internal class HealthReader(
    private val client: HealthConnectClient,
    private val types: Set<HealthType>,
    private val zone: ZoneId
) {
    private val workoutMetrics = buildSet<AggregateMetric<*>> {
        if (DISTANCE in types) add(DistanceRecord.DISTANCE_TOTAL)
        if (ACTIVE_CALORIES_BURNED in types) add(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
        if (HEART_RATE in types) add(HeartRateRecord.BPM_AVG)
    }
    private val dailyMetrics = buildSet {
        addAll(workoutMetrics)
        if (STEPS in types) add(StepsRecord.COUNT_TOTAL)
    }

    private suspend fun <T : Record> records(type: KClass<T>, range: TimeRangeFilter): List<T> {
        val result = mutableListOf<T>()
        var token: String? = null
        do {
            val page = client.readRecords(ReadRecordsRequest(type, range, pageToken = token))
            result.addAll(page.records)
            token = page.pageToken
        } while (token != null)
        return result.distinctBy { it.metadata.id }
    }

    suspend fun read(day: Long): HealthDay {
        val date = LocalDate.ofEpochDay(day)
        val start = date.atStartOfDay(zone).toInstant()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant()
        val totals = mutableListOf<HealthDaily>()
        if (dailyMetrics.isNotEmpty()) {
            val result = client.aggregate(AggregateRequest(dailyMetrics, TimeRangeFilter.between(start,end)))
            result[StepsRecord.COUNT_TOTAL]?.let { totals.add(HealthDaily(day,"STEPS", it.toDouble())) }
            result[DistanceRecord.DISTANCE_TOTAL]?.let { totals.add(HealthDaily(day,"DISTANCE_M", it.inMeters)) }
            result[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.let {
                totals.add(HealthDaily(day,"ACTIVE_KCAL", it.inKilocalories))
            }
            result[HeartRateRecord.BPM_AVG]?.let { totals.add(HealthDaily(day,"AVG_HR", it.toDouble())) }
        }
        // Widen the query for overnight sessions and recorded offsets different from today's zone.
        val lower = date.atStartOfDay().toInstant(ZoneOffset.MAX)
        val upper = date.plusDays(1).atStartOfDay().toInstant(ZoneOffset.MIN)
        val workouts = if (EXERCISE !in types) emptyList() else {
            records(ExerciseSessionRecord::class, TimeRangeFilter.between(lower, upper))
                .filter { it.startTime.dayAt(it.startZoneOffset ?: zone) == day }
                .map { workout(it, day) }
        }
        val sleep = if (SLEEP !in types) emptyList() else {
            val range = TimeRangeFilter.between(lower.minus(Duration.ofDays(1)), upper)
            val sessions = records(SleepSessionRecord::class, range)
                .filter { it.endTime.dayAt(it.endZoneOffset ?: zone) == day }
            val durations = mutableMapOf<Interval, Duration?>()
            suspend fun duration(window: Interval): Duration? {
                if (window !in durations) {
                    val metric = SleepSessionRecord.SLEEP_DURATION_TOTAL
                    durations[window] = client.aggregate(AggregateRequest(setOf(metric),
                        TimeRangeFilter.between(window.start, window.end)))[metric]
                }
                return durations[window]
            }
            val windows = sessions.map { Interval(it.startTime, it.endTime) }
            val amounts = sleepWindows(windows).map { duration(it) }
            if (amounts.isNotEmpty() && amounts.none { it == null }) {
                totals.add(HealthDaily(day, "SLEEP_MIN", amounts.filterNotNull().sumOf { it.toMillis() } / 60000.0))
            }
            sessions.mapIndexedNotNull { i, record ->
                duration(windows[i])?.let { sleepSession(record, day, it.toMinutes().toInt()) }
            }
        }
        return HealthDay(totals, workouts, sleep, day, EXERCISE in types)
    }

    private suspend fun workout(r: ExerciseSessionRecord, day: Long): ExerciseSessionEntity {
        val stats = if (workoutMetrics.isEmpty()) null else client.aggregate(
            AggregateRequest(workoutMetrics, TimeRangeFilter.between(r.startTime, r.endTime)))
        return ExerciseSessionEntity(r.metadata.id, day, r.exerciseType,
            r.startTime.toEpochMilli(), r.endTime.toEpochMilli(), (r.startZoneOffset ?: zone).id,
            stats?.get(DistanceRecord.DISTANCE_TOTAL)?.inMeters,
            stats?.get(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)?.inKilocalories,
            stats?.get(HeartRateRecord.BPM_AVG)?.toDouble())
    }

    private fun sleepSession(r: SleepSessionRecord, day: Long, minutes: Int): SleepSessionEntity {
        val stages = stageMinutes(r.stages.mapNotNull {
            val phase = when (it.stage) {
                SleepSessionRecord.STAGE_TYPE_DEEP -> Phase.DEEP
                SleepSessionRecord.STAGE_TYPE_REM -> Phase.REM
                SleepSessionRecord.STAGE_TYPE_LIGHT -> Phase.LIGHT
                SleepSessionRecord.STAGE_TYPE_AWAKE, SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED,
                SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> Phase.AWAKE
                else -> return@mapNotNull null
            }
            phase to Duration.between(it.startTime, it.endTime).toMillis()
        })
        return SleepSessionEntity(r.metadata.id, day, r.startTime.toEpochMilli(), r.endTime.toEpochMilli(),
            (r.endZoneOffset ?: zone).id, minutes, stages[Phase.DEEP] ?: 0, stages[Phase.REM] ?: 0,
            stages[Phase.LIGHT] ?: 0, stages[Phase.AWAKE] ?: 0)
    }
}

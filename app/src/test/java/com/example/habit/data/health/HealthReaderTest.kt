package com.example.habit.data.health

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregationResult
import androidx.health.connect.client.records.*
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.response.ReadRecordsResponse
import com.example.habit.data.db.HealthDaily
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.lang.reflect.Proxy
import java.time.*

class HealthReaderTest {
    private fun client(answer: (String, Any) -> Any): HealthConnectClient {
        val type = HealthConnectClient::class.java
        return Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, args ->
            answer(method.name, args[0])
        } as HealthConnectClient
    }

    @Test fun stepsOnlyReadsAggregatesAndPreservesMissingVersusZero() = runBlocking {
        var count: Long? = null
        val fake = client { method, _ ->
            assertEquals("aggregate", method)
            val values = count?.let { mapOf(StepsRecord.COUNT_TOTAL.metricKey to it) }.orEmpty()
            AggregationResult(values, emptyMap(), emptySet())
        }
        val reader = HealthReader(fake, setOf(HealthType.STEPS), ZoneOffset.UTC)
        assertTrue(reader.read(100).totals.isEmpty())
        count = 0
        assertEquals(listOf(HealthDaily(100, "STEPS", 0.0)), reader.read(100).totals)
        count = 4000
        assertEquals(listOf(HealthDaily(100, "STEPS", 4000.0)), reader.read(100).totals)
    }

    @Test fun pagedSleepUsesAggregatedMinutesAndWakeDate() = runBlocking {
        val zone = ZoneOffset.ofHours(5)
        val midnight = LocalDate.ofEpochDay(100).atStartOfDay().toInstant(zone)
        fun session(id: String, hour: Long, minutes: Long): SleepSessionRecord {
            val from = midnight.plusSeconds(hour * 3600)
            return SleepSessionRecord(from, zone, from.plusSeconds(minutes * 60), zone,
                Metadata.manualEntryWithId(id))
        }
        val totals = listOf(430L, 20L).iterator()
        val fake = client { method, input ->
            when (method) {
                "readRecords" -> if ((input as ReadRecordsRequest<*>).pageToken == null)
                    ReadRecordsResponse(listOf(session("night", -1, 480)), "second")
                    else ReadRecordsResponse(listOf(session("nap", 14, 25), session("other", 23, 420)), null)
                "aggregate" -> AggregationResult(mapOf(SleepSessionRecord.SLEEP_DURATION_TOTAL.metricKey
                    to totals.next() * 60000L), emptyMap(), emptySet())
                else -> error(method)
            }
        }
        val day = HealthReader(fake, setOf(HealthType.SLEEP), ZoneOffset.UTC).read(100)
        assertEquals(listOf(HealthDaily(100, "SLEEP_MIN", 450.0)), day.totals)
        assertEquals(listOf("night", "nap"), day.sleep.map { it.hcId })
        assertEquals(listOf(430, 20), day.sleep.map { it.totalMin })
    }

    @Test fun workoutsUseTheirOwnAggregatesAndRepeatWithoutDrift() = runBlocking {
        val from = LocalDate.ofEpochDay(100).atTime(10,0).toInstant(ZoneOffset.UTC)
        val walk = ExerciseSessionRecord(startTime = from, startZoneOffset = ZoneOffset.UTC,
            endTime = from.plusSeconds(1200), endZoneOffset = ZoneOffset.UTC,
            metadata = Metadata.manualEntryWithId("walk"),
            exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_WALKING)
        var index = 0
        val fake = client { method, _ ->
            when (method) {
                "readRecords" -> ReadRecordsResponse(listOf(walk), null)
                "aggregate" -> {
                    val daily = index++ % 2 == 0
                    AggregationResult(mapOf(HeartRateRecord.BPM_AVG.metricKey to if (daily) 80L else 110L),
                        mapOf(DistanceRecord.DISTANCE_TOTAL.metricKey to if (daily) 5000.0 else 1400.0,
                            ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL.metricKey to
                                if (daily) 456.0 else 93.0), emptySet())
                }
                else -> error(method)
            }
        }
        val reader = HealthReader(fake, setOf(HealthType.HEART_RATE, HealthType.DISTANCE,
            HealthType.EXERCISE, HealthType.ACTIVE_CALORIES_BURNED), ZoneOffset.UTC)
        val day = reader.read(100)
        assertEquals(day, reader.read(100))
        assertEquals(5000.0, day.totals.single { it.metric == "DISTANCE_M" }.value, 0.0)
        assertEquals(456.0, day.totals.single { it.metric == "ACTIVE_KCAL" }.value, 0.0)
        val workout = day.workouts.single()
        assertEquals(110.0, workout.avgHr)
        assertEquals(1400.0, workout.distanceM)
        assertEquals(93.0, workout.activeKcal)
    }
}

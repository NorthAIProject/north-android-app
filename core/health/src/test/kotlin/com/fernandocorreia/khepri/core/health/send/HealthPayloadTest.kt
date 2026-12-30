package com.fernandocorreia.khepri.core.health.send

import androidx.health.connect.client.records.ExerciseSessionRecord as Exercise
import com.fernandocorreia.khepri.core.api.model.HealthSyncRequestDto
import com.fernandocorreia.khepri.core.health.read.DailyMetric
import com.fernandocorreia.khepri.core.health.read.ExerciseRecord
import com.fernandocorreia.khepri.core.health.read.HealthSnapshot
import com.fernandocorreia.khepri.core.health.read.HealthTotal
import com.fernandocorreia.khepri.core.health.read.MeasuredExercise
import com.fernandocorreia.khepri.core.health.read.PressureReading
import com.fernandocorreia.khepri.core.health.read.SleepStage
import com.fernandocorreia.khepri.core.health.read.StageBlock
import com.fernandocorreia.khepri.core.model.DailyAmount
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** iOS `HealthPayloadTests` and `HealthActivityMappingTests`. */
class HealthPayloadTest {
    private val day = LocalDate.of(2026, 9, 20)

    private fun at(hour: Int, minute: Int = 0): Instant = day.atTime(hour, minute).toInstant(ZoneOffset.UTC)

    private fun requests(snapshot: HealthSnapshot) = HealthPayload.requests(snapshot, ZoneOffset.UTC)

    private fun run(vararg figures: Pair<HealthTotal, Double>, type: Int = Exercise.EXERCISE_TYPE_RUNNING) =
        MeasuredExercise(ExerciseRecord("abc", "watch", type, at(7), at(8)), mapOf(*figures))

    @Test
    fun `daily figures become day-long readings starting at midnight`() {
        val request = requests(HealthSnapshot(mapOf(DailyMetric.Steps to listOf(DailyAmount(day, 8421.0))))).single()
        assertEquals(HealthSyncRequestDto.Source.HEALTH_CONNECT, request.source)
        val steps = request.readings.orEmpty().single()
        assertEquals("steps" to "count", steps.metric to steps.unit)
        assertEquals(8421.0, steps.value)
        assertEquals(day.atStartOfDay().toInstant(ZoneOffset.UTC), steps.startedAt, "what the server replaces by")
        assertEquals(day.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC), steps.endedAt)
    }

    /** The server summarises these by name: a renamed one is stored and never seen again. */
    @Test
    fun `every figure has the server's name`() {
        assertEquals(
            setOf(
                "steps",
                "active_calories",
                "resting_heart_rate",
                "hrv_rmssd",
                "vo2max",
                "sleep_asleep",
                "dietary_water",
                "dietary_energy",
                "dietary_protein",
                "dietary_carbs",
                "dietary_fat",
                "dietary_vitamin_a",
                "dietary_vitamin_c",
                "dietary_vitamin_d",
                "distance_walking_running",
                "flights_climbed",
                "mindful_minutes",
                "respiratory_rate",
                "spo2",
            ),
            DailyMetric.entries.map { it.wire }.toSet(),
        )
    }

    @Test
    fun `nothing read, or only zeros, makes no request`() {
        assertTrue(requests(HealthSnapshot()).isEmpty())
        assertTrue(requests(HealthSnapshot(mapOf(DailyMetric.Steps to listOf(DailyAmount(day, 0.0))))).isEmpty())
    }

    @Test
    fun `nothing left on foot is sent, to replace what was sent before the ride came in`() {
        val sent = requests(HealthSnapshot(mapOf(DailyMetric.Distance to listOf(DailyAmount(day, 0.0)))))
        assertEquals(listOf(0.0), sent.single().readings.orEmpty().map { it.value })
    }

    @Test
    fun `many readings are batched, with the workouts in the first`() {
        val days = (0L until HealthPayload.BATCH_SIZE + 10).map { DailyAmount(day.minusDays(it), 100.0) }
        val sent = requests(HealthSnapshot(mapOf(DailyMetric.Steps to days), exercises = listOf(run())))
        assertEquals(listOf(HealthPayload.BATCH_SIZE, 10), sent.map { it.readings.orEmpty().size })
        assertEquals(listOf(1, 0), sent.map { it.workouts.orEmpty().size })
        assertTrue(sent.all { it.source == HealthSyncRequestDto.Source.HEALTH_CONNECT })
    }

    @Test
    fun `workouts with no readings still go in one request`() {
        val request = requests(HealthSnapshot(exercises = listOf(run()))).single()
        assertEquals(0 to 1, request.readings.orEmpty().size to request.workouts.orEmpty().size)
    }

    @Test
    fun `a workout keeps its own id and what was measured, and a zero was not measured`() {
        val measured =
            run(
                HealthTotal.Meters to 10_000.0,
                HealthTotal.ActiveKilocalories to 612.0,
                HealthTotal.AverageHeartRate to 151.0,
                HealthTotal.HighestHeartRate to 177.0,
                HealthTotal.MetersClimbed to 0.0,
            )
        val sent = requests(HealthSnapshot(exercises = listOf(measured))).single().workouts.orEmpty().single()
        assertEquals("abc" to "running_9_8kmh", sent.externalId to sent.activityCode)
        assertEquals(
            listOf(10_000.0, 612.0, 151.0, 177.0),
            listOf(sent.distanceM, sent.calories, sent.avgHeartRate, sent.maxHeartRate),
        )
        assertNull(sent.elevationM)
        assertNull(sent.indoor)
    }

    @Test
    fun `a pressure is two instants, a weighing one a day, a stage its own block`() {
        val snapshot =
            HealthSnapshot(
                weight = listOf(DailyAmount(day, 80.2)),
                stages =
                    listOf(
                        StageBlock(SleepStage.Light, at(1), at(1, 30)),
                        StageBlock(SleepStage.Awake, at(1, 30), at(1, 31)),
                        StageBlock(SleepStage.Asleep, at(2), at(3)),
                    ),
                pressures = listOf(PressureReading(at(9), 121.0, 79.0)),
            )
        val sent = requests(snapshot).single().readings.orEmpty().associateBy { it.metric }
        assertEquals(setOf("body_mass", "bp_systolic", "bp_diastolic", "sleep_core", "sleep_awake"), sent.keys)
        assertEquals(at(0) to null, sent.getValue("body_mass").let { it.startedAt to it.endedAt })
        assertEquals(at(9) to null, sent.getValue("bp_systolic").let { it.startedAt to it.endedAt })
        assertEquals(79.0 to "mmHg", sent.getValue("bp_diastolic").let { it.value to it.unit })
        assertEquals(at(1) to at(1, 30), sent.getValue("sleep_core").let { it.startedAt to it.endedAt })
        assertEquals(30.0 to "min", sent.getValue("sleep_core").let { it.value to it.unit })
    }

    @Test
    fun `speed grades a run, a walk and a ride`() {
        fun codes(type: Int, vararg kmh: Double?) = kmh.map { ActivityCodes.codeFor(type, it) }
        assertEquals(
            listOf("running_8kmh", "running_9_8kmh", "running_11_3kmh", "running_fast", "running_9_8kmh"),
            codes(Exercise.EXERCISE_TYPE_RUNNING_TREADMILL, 7.5, 10.0, 12.0, 14.0, null),
        )
        assertEquals(
            listOf("walking_slow", "walking_moderate", "walking_brisk", "walking_moderate"),
            codes(Exercise.EXERCISE_TYPE_WALKING, 3.0, 5.0, 6.0, null),
        )
        assertEquals(
            listOf("cycling_leisure", "cycling_moderate", "cycling_vigorous", "cycling_moderate"),
            codes(Exercise.EXERCISE_TYPE_BIKING, 12.0, 17.0, 20.0, null),
        )
        assertEquals(listOf("cycling_stationary_moderate"), codes(Exercise.EXERCISE_TYPE_BIKING_STATIONARY, 30.0))
        assertEquals(listOf(null), codes(Exercise.EXERCISE_TYPE_OTHER_WORKOUT, 5.0))
    }

    @Test
    fun `only a treadmill and a stationary bike say they are indoors`() {
        assertEquals(true, ActivityCodes.indoor(Exercise.EXERCISE_TYPE_RUNNING_TREADMILL))
        assertEquals(true, ActivityCodes.indoor(Exercise.EXERCISE_TYPE_BIKING_STATIONARY))
        assertNull(ActivityCodes.indoor(Exercise.EXERCISE_TYPE_STRENGTH_TRAINING))
    }
}

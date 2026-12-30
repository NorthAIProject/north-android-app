package com.fernandocorreia.khepri.core.health.fitness

import androidx.health.connect.client.records.ExerciseSessionRecord
import com.fernandocorreia.khepri.core.common.FitnessSpan
import com.fernandocorreia.khepri.core.common.HEALTH_UNREADABLE
import com.fernandocorreia.khepri.core.common.HealthAvailability
import com.fernandocorreia.khepri.core.health.HealthKind
import com.fernandocorreia.khepri.core.health.read.DayTotals
import com.fernandocorreia.khepri.core.health.read.ExerciseRecord
import com.fernandocorreia.khepri.core.health.read.FakeHealthRecords
import com.fernandocorreia.khepri.core.health.read.HealthReading
import com.fernandocorreia.khepri.core.health.read.HealthSeries
import com.fernandocorreia.khepri.core.health.read.HealthTotal
import com.fernandocorreia.khepri.core.health.read.Written
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DailyAmount
import com.fernandocorreia.khepri.core.model.FitnessSnapshot
import com.fernandocorreia.khepri.core.model.FitnessWorkout
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.WorkoutKind
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HealthFitnessSourceTest {
    private val lisbon = ZoneId.of("Europe/Lisbon")
    private val today = LocalDate.of(2026, 9, 20)
    private val records = FakeHealthRecords()
    private var inFront = true
    private val source =
        HealthFitnessSource(records, DayTotals(records), { inFront }, Clock.fixed(at(today, 12), lisbon))
    private val unreadable = Outcome.Err(AppError.Refused(HEALTH_UNREADABLE, message = null))

    private fun at(day: LocalDate, hour: Int): Instant = day.atTime(hour, 0).atZone(lisbon).toInstant()

    private suspend fun snapshot(): FitnessSnapshot = (source.read(today, FitnessSpan.All) as Outcome.Ok).value

    private fun wrote(total: HealthTotal, amount: Double, day: LocalDate, from: Int, to: Int, app: String = "watch") {
        records.written += Written(total, amount, at(day, from), at(day, to), app)
    }

    private fun exercise(id: String, type: Int, day: LocalDate, from: Int, to: Int, own: Boolean = false) =
        ExerciseRecord(id, "watch", type, at(day, from), at(day, to), own)

    @Test
    fun `two weeks of steps, a month of workouts and three months of VO2 max, no further`() = runTest {
        listOf(0L, 13L, 14L).forEach { wrote(HealthTotal.Steps, 1_000.0 + it, today.minusDays(it), 8, 9) }
        records.workouts =
            listOf(31L, 30L, 0L).map {
                exercise("$it", ExerciseSessionRecord.EXERCISE_TYPE_YOGA, today.minusDays(it), 7, 8)
            }
        records.readings[HealthSeries.Vo2Max] =
            listOf(91L, 90L, 0L).map { HealthReading(at(today.minusDays(it), 7), 40.0 + it) }
        val read = snapshot()
        assertEquals(listOf(DailyAmount(today.minusDays(13), 1_013.0), DailyAmount(today, 1_000.0)), read.steps)
        assertEquals(listOf("0", "30"), read.workouts.map { it.id }, "newest first")
        assertEquals(listOf(DailyAmount(today.minusDays(90), 130.0), DailyAmount(today, 40.0)), read.vo2Max)
    }

    @Test
    fun `Today's week is seven days, asked for with as little as it takes`() = runTest {
        listOf(0L, 6L, 7L).forEach { wrote(HealthTotal.Steps, 1_000.0 + it, today.minusDays(it), 8, 9) }
        wrote(HealthTotal.Meters, 5_000.0, today, 7, 8)
        wrote(HealthTotal.Meters, 20_000.0, today, 9, 10)
        records.workouts =
            listOf(
                exercise("ride", ExerciseSessionRecord.EXERCISE_TYPE_BIKING, today, 9, 10),
                exercise("run", ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, today, 7, 8),
                exercise("old", ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, today.minusDays(8), 7, 8),
            )
        records.readings[HealthSeries.Vo2Max] = listOf(HealthReading(at(today, 7), 40.0))
        val read = (source.read(today, FitnessSpan.Week) as Outcome.Ok).value
        assertEquals(listOf(DailyAmount(today.minusDays(6), 1_006.0), DailyAmount(today, 1_000.0)), read.steps)
        assertEquals(listOf(DailyAmount(today, 5.0)), read.distanceKm, "the ride is still taken off")
        assertEquals(listOf("ride" to null, "run" to null), read.workouts.map { it.id to it.meters })
        assertTrue(read.vo2Max.isEmpty())
        assertEquals(8, records.asked.size, "a day each, and the ride")
    }

    @Test
    fun `a ride is a workout with its distance, and not walked`() = runTest {
        wrote(HealthTotal.Meters, 3_250.0, today, 7, 8)
        wrote(HealthTotal.Meters, 20_000.0, today, 9, 10)
        wrote(HealthTotal.Meters, 12_000.0, today.minusDays(1), 9, 10)
        records.workouts =
            listOf(today, today.minusDays(1)).map {
                exercise("$it", ExerciseSessionRecord.EXERCISE_TYPE_BIKING, it, 9, 10)
            }
        val read = snapshot()
        assertEquals(listOf(DailyAmount(today, 3.25)), read.distanceKm, "no zero for the day of nothing but a ride")
        val ride = FitnessWorkout("$today", WorkoutKind.Ride, at(today, 9), Duration.ofHours(1), 20_000.0)
        assertEquals(ride, read.workouts.first())
    }

    @Test
    fun `a workout the server has no code for shows, and so does the app's own`() = runTest {
        records.workouts =
            listOf(
                exercise("fencing", ExerciseSessionRecord.EXERCISE_TYPE_FENCING, today, 8, 9),
                exercise("own", ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING, today, 6, 7, own = true),
            )
        assertEquals(
            listOf("fencing" to WorkoutKind.Other, "own" to WorkoutKind.Strength),
            snapshot().workouts.map { it.id to it.kind },
        )
        assertEquals(listOf(null, null), snapshot().workouts.map { it.meters })
    }

    @Test
    fun `only what is allowed is asked for`() = runTest {
        wrote(HealthTotal.Steps, 900.0, today, 8, 9)
        wrote(HealthTotal.Meters, 700.0, today, 8, 9)
        records.workouts = listOf(exercise("run", ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, today, 8, 9))
        records.allowed = emptySet()
        assertTrue(snapshot().isEmpty)
        records.allowed = setOf(HealthKind.Steps, HealthKind.Distance)
        assertEquals(FitnessSnapshot(steps = listOf(DailyAmount(today, 900.0))), snapshot())
        records.allowed = setOf(HealthKind.Exercise)
        assertEquals(listOf(null), snapshot().workouts.map { it.meters })
    }

    @Test
    fun `a refusal, silence and an answer in the background are errors, not an empty screen`() = runTest {
        records.fails = IllegalStateException("gone")
        assertEquals(unreadable, source.read(today, FitnessSpan.All))
        records.fails = null
        records.onCall = { awaitCancellation() }
        assertEquals(unreadable, source.read(today, FitnessSpan.All))
        records.onCall = { inFront = false }
        assertEquals(unreadable, source.read(today, FitnessSpan.All))
        // Begun in the background, though the person is back before it ends.
        records.onCall = { inFront = true }
        assertEquals(unreadable, source.read(today, FitnessSpan.All))
    }

    @Test
    fun `there is something to read from only with Health Connect on the phone`() {
        assertTrue(source.isAvailable)
        records.availability = HealthAvailability.NeedsInstall
        assertFalse(source.isAvailable)
    }
}

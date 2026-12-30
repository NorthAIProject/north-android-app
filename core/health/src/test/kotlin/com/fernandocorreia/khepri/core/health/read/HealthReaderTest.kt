package com.fernandocorreia.khepri.core.health.read

import androidx.health.connect.client.records.ExerciseSessionRecord
import com.fernandocorreia.khepri.core.health.HealthKind
import com.fernandocorreia.khepri.core.model.DailyAmount
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HealthReaderTest {
    private val lisbon = ZoneId.of("Europe/Lisbon")
    private val today = LocalDate.of(2026, 9, 20)
    private val records = FakeHealthRecords()

    private fun at(day: LocalDate, hour: Int, minute: Int = 0): Instant =
        day.atTime(hour, minute).atZone(lisbon).toInstant()

    private suspend fun read(
        first: LocalDate = today,
        now: Instant = at(today, 12),
        granted: Set<HealthKind> = records.allowed,
    ) = HealthReader(records, DayTotals(records), Clock.fixed(now, lisbon)).read(first, granted)

    @Test
    fun `each day is read from midnight to midnight, today to its end`() = runTest {
        read(first = today.minusDays(2))
        val midnights = (0L..3L).map { at(today.minusDays(2).plusDays(it), 0) }
        assertEquals(midnights.zipWithNext(), records.asked.distinct())
    }

    @Test
    fun `the day the clocks go back is 25 hours long, and the day they go forward 23`() = runTest {
        val back = LocalDate.of(2026, 10, 25)
        read(first = back, now = at(back, 12))
        val forward = LocalDate.of(2026, 3, 29)
        read(first = forward, now = at(forward, 12))
        assertEquals(
            listOf(25L, 23L),
            records.asked.distinct().map { (from, to) -> Duration.between(from, to).toHours() },
        )
    }

    @Test
    fun `figures are in the server's units`() = runTest {
        fun add(total: HealthTotal, amount: Double) {
            records.written += Written(total, amount, at(today, 8), at(today, 9))
        }
        add(HealthTotal.Steps, 8421.0)
        add(HealthTotal.Meters, 6_440.0)
        add(HealthTotal.WaterMilliliters, 1500.04)
        records.readings[HealthSeries.OxygenPercent] =
            listOf(HealthReading(at(today, 1), 96.0), HealthReading(at(today, 2), 97.5))
        val daily = read().daily
        assertEquals(listOf(DailyAmount(today, 8421.0)), daily[DailyMetric.Steps])
        assertEquals(listOf(DailyAmount(today, 6.4)), daily[DailyMetric.Distance])
        assertEquals(listOf(DailyAmount(today, 1500.0)), daily[DailyMetric.Water])
        assertEquals(listOf(DailyAmount(today, 96.8)), daily[DailyMetric.OxygenSaturation])
        assertEquals(null, daily[DailyMetric.FoodEnergy])
    }

    @Test
    fun `two apps that logged one sit count it once, on the day it began`() = runTest {
        val yesterday = today.minusDays(1)
        records.meditations =
            listOf(
                Stretch(at(yesterday, 23, 50), at(today, 0, 5)),
                Stretch(at(today, 0), at(today, 0, 10)),
                Stretch(at(today, 8), at(today, 8, 10)),
                Stretch(at(today, 8, 5), at(today, 8, 12)),
            )
        val both = listOf(DailyAmount(yesterday, 20.0), DailyAmount(today, 12.0))
        assertEquals(both, read(first = yesterday).daily[DailyMetric.Mindful])
        assertEquals(both.takeLast(1), read().daily[DailyMetric.Mindful], "one that began before the first day")
    }

    @Test
    fun `a ride's distance is not walked, and a run's is`() = runTest {
        records.written += Written(HealthTotal.Meters, 3_000.0, at(today, 7), at(today, 8), app = "phone")
        records.written += Written(HealthTotal.Meters, 20_000.0, at(today, 9), at(today, 10))
        records.written += Written(HealthTotal.Meters, 5_000.0, at(today, 10), at(today, 11))
        records.workouts =
            listOf(
                ExerciseRecord(
                    "ride",
                    "watch",
                    ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
                    at(today, 9),
                    at(today, 10),
                ),
                ExerciseRecord(
                    "run",
                    "watch",
                    ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
                    at(today, 10),
                    at(today, 11),
                ),
            )
        assertEquals(listOf(DailyAmount(today, 8.0)), read().daily[DailyMetric.Distance])
    }

    @Test
    fun `a ride over midnight leaves each day its part`() = runTest {
        val yesterday = today.minusDays(1)
        records.written += Written(HealthTotal.Meters, 30_000.0, at(yesterday, 22), at(today, 1))
        records.written += Written(HealthTotal.Meters, 2_000.0, at(yesterday, 8), at(yesterday, 9), app = "phone")
        records.written += Written(HealthTotal.Meters, 1_000.0, at(today, 8), at(today, 9), app = "phone")
        records.workouts =
            listOf(
                ExerciseRecord(
                    "ride",
                    "watch",
                    ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
                    at(yesterday, 22),
                    at(today, 1),
                )
            )
        val both = listOf(DailyAmount(yesterday, 2.0), DailyAmount(today, 1.0))
        assertEquals(both, read(first = yesterday).daily[DailyMetric.Distance])
        assertEquals(both.takeLast(1), read().daily[DailyMetric.Distance], "a ride that began before the first day")
    }

    @Test
    fun `a ride two apps recorded is taken off once`() = runTest {
        // Health Connect counts it once in the day: the fake holds what is left after that.
        records.written += Written(HealthTotal.Meters, 3_000.0, at(today, 7), at(today, 8), app = "phone")
        records.written += Written(HealthTotal.Meters, 20_000.0, at(today, 9), at(today, 10))
        records.workouts =
            listOf("watch", "phone").map {
                ExerciseRecord(it, it, ExerciseSessionRecord.EXERCISE_TYPE_BIKING, at(today, 9), at(today, 10))
            }
        assertEquals(listOf(DailyAmount(today, 3.0)), read().daily[DailyMetric.Distance])
    }

    @Test
    fun `without the workouts no distance is read, since a ride could be in it`() = runTest {
        records.allowed = setOf(HealthKind.Distance, HealthKind.Steps)
        records.written += Written(HealthTotal.Meters, 40_000.0, at(today, 9), at(today, 11))
        records.written += Written(HealthTotal.Steps, 100.0, at(today, 8), at(today, 9))
        assertEquals(setOf(DailyMetric.Steps), read().daily.keys)
    }

    @Test
    fun `only what was granted is asked for`() = runTest {
        records.allowed = setOf(HealthKind.Steps, HealthKind.Exercise)
        records.written += Written(HealthTotal.Steps, 100.0, at(today, 8), at(today, 9))
        records.workouts =
            listOf(
                ExerciseRecord("yoga", "watch", ExerciseSessionRecord.EXERCISE_TYPE_YOGA, at(today, 8), at(today, 9))
            )
        val snapshot = read()
        assertEquals(mapOf(DailyMetric.Steps to listOf(DailyAmount(today, 100.0))), snapshot.daily)
        assertEquals(listOf(MeasuredExercise(records.workouts.single())), snapshot.exercises)
    }

    @Test
    fun `the app's own workout and one the server cannot name are left out`() = runTest {
        fun workout(id: String, type: Int, own: Boolean = false) =
            ExerciseRecord(id, "app", type, at(today, 8), at(today, 9), own)
        records.workouts =
            listOf(
                workout("own", ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING, own = true),
                workout("fencing", ExerciseSessionRecord.EXERCISE_TYPE_FENCING),
                workout("golf", ExerciseSessionRecord.EXERCISE_TYPE_GOLF),
            )
        assertEquals(listOf("golf"), read().exercises.map { it.record.id })
    }

    @Test
    fun `a workout has the figures of the app that recorded it`() = runTest {
        records.workouts =
            listOf(
                ExerciseRecord("run", "watch", ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, at(today, 8), at(today, 9))
            )
        records.written += Written(HealthTotal.Meters, 10_000.0, at(today, 8), at(today, 9))
        records.written += Written(HealthTotal.Meters, 9_000.0, at(today, 8), at(today, 9), app = "phone")
        assertEquals(mapOf(HealthTotal.Meters to 10_000.0), read().exercises.single().figures)
    }

    @Test
    fun `the day's last weighing wins`() = runTest {
        records.readings[HealthSeries.WeightKilograms] =
            listOf(HealthReading(at(today, 20), 80.24), HealthReading(at(today, 7), 81.0))
        assertEquals(listOf(DailyAmount(today, 80.2)), read(now = at(today, 22)).weight)
    }

    @Test
    fun `the first day's night is read from the evening before, and an earlier night is not`() = runTest {
        val before = today.minusDays(1)
        records.nights =
            listOf(
                SleepRecord("watch", at(before, 13), at(before, 14)),
                SleepRecord("watch", at(before, 23), at(today, 7)),
            )
        assertEquals(listOf(DailyAmount(today, 480.0)), read().daily[DailyMetric.Asleep])
    }

    @Test
    fun `nothing allowed reads nothing`() = runTest {
        records.allowed = emptySet()
        assertEquals(HealthSnapshot(), read())
        assertEquals(0, records.calls)
        assertTrue(records.asked.isEmpty())
    }
}

package com.fernandocorreia.khepri.core.model

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The port of iOS `FitnessWeekTests`, `StepDayTests` and the pace cases of `FitnessFormatTests`. */
class FitnessWeekTest {
    /** September 2026: the 20th is a Sunday, the 25th a Friday. */
    private fun day(day: Int): LocalDate = LocalDate.of(2026, 9, day)

    private fun workout(kind: WorkoutKind, day: Int, minutes: Long = 45, meters: Double? = null) =
        FitnessWorkout(
            "$kind-$day",
            kind,
            day(day).atTime(17, 0).toInstant(ZoneOffset.UTC),
            Duration.ofMinutes(minutes),
            meters,
        )

    @Test
    fun `buckets the calendar week and marks today`() {
        val snapshot =
            FitnessSnapshot(
                steps =
                    listOf(
                        DailyAmount(day(19), 9_999.0),
                        DailyAmount(day(20), 10_000.0),
                        DailyAmount(day(21), 5_000.0),
                        DailyAmount(day(25), 3_000.0),
                    ),
                distanceKm = listOf(DailyAmount(day(19), 4.0), DailyAmount(day(20), 6.5)),
                workouts =
                    listOf(
                        workout(WorkoutKind.Walk, 25, minutes = 30),
                        workout(WorkoutKind.Strength, 21),
                        workout(WorkoutKind.Run, 18),
                    ),
            )
        val week = snapshot.week(day(25), ZoneOffset.UTC, DayOfWeek.SUNDAY)
        assertEquals((20..26).map(::day), week.days.map { it.date })
        assertEquals(18_000.0, week.steps, "Saturday the 19th belongs to last week")
        assertEquals(75, week.activeMinutes, "the time in this week's workouts")
        assertEquals(6.5, week.distanceKm)
        assertEquals(2, week.workouts)
        assertEquals(6_000.0, week.stepsPerDay, "averaged over days with steps")
        assertEquals(listOf(day(21), day(25)), week.days.filter { it.active }.map { it.date })
        assertEquals(listOf(day(25)), week.days.filter { it.isToday }.map { it.date })
        assertEquals(listOf(day(26)), week.days.filter { it.isFuture }.map { it.date })
    }

    @Test
    fun `follows the first weekday`() {
        val week = FitnessSnapshot().week(day(20), ZoneOffset.UTC, DayOfWeek.MONDAY)
        assertEquals(day(14), week.days.first().date, "a Sunday ends a week that starts on Monday")
        assertTrue(week.days.last().isToday)
        assertEquals(0.0, week.stepsPerDay)
    }

    @Test
    fun `a workout counts on the phone's day`() {
        val lateRun =
            FitnessWorkout("run", WorkoutKind.Run, Instant.parse("2026-09-24T14:30:00Z"), Duration.ofMinutes(20))
        val snapshot = FitnessSnapshot(workouts = listOf(lateRun))
        fun trained(zone: String) =
            snapshot.week(day(25), ZoneId.of(zone), DayOfWeek.MONDAY).days.single { it.active }.date
        assertEquals(day(24), trained("Europe/Lisbon"))
        assertEquals(day(25), trained("Pacific/Auckland"), "02:30 on the 25th there")
    }

    @Test
    fun `a week across the clock change has seven days`() {
        // Lisbon goes back an hour on Sunday 25 October 2026.
        val lisbon = ZoneId.of("Europe/Lisbon")
        val sunday = LocalDate.of(2026, 10, 25)
        val late = LocalDateTime.of(2026, 10, 25, 23, 30).atZone(lisbon).toInstant()
        val week =
            FitnessSnapshot(workouts = listOf(FitnessWorkout("walk", WorkoutKind.Walk, late, Duration.ofMinutes(10))))
                .week(sunday, lisbon, DayOfWeek.MONDAY)
        assertEquals((19..25).map { LocalDate.of(2026, 10, it) }, week.days.map { it.date })
        assertTrue(week.days.last().active)
    }

    @Test
    fun `recent steps are newest first, each with the change from the day before`() {
        val recent =
            listOf(DailyAmount(day(21), 4_900.0), DailyAmount(day(20), 10_500.0), DailyAmount(day(22), 5_300.0))
                .recentSteps()
        assertEquals(listOf(day(22), day(21), day(20)), recent.map { it.day })
        assertEquals(listOf(400.0, -5_600.0, null), recent.map { it.change })
    }

    @Test
    fun `recent steps keep only the latest days`() {
        val recent = (1..10).map { DailyAmount(day(it), it.toDouble()) }.recentSteps(limit = 5)
        assertEquals(5, recent.size)
        assertEquals(1.0, recent.last().change, "the oldest shown still compares with the day before it")
    }

    @Test
    fun `only walks, runs and hikes have a pace`() {
        assertEquals(720.0, workout(WorkoutKind.Walk, 25, minutes = 60, meters = 5_000.0).paceSecondsPerKm)
        assertNull(workout(WorkoutKind.Ride, 25, minutes = 60, meters = 20_000.0).paceSecondsPerKm)
        assertNull(workout(WorkoutKind.Walk, 25).paceSecondsPerKm, "no distance, no pace")
        assertNull(workout(WorkoutKind.Walk, 25, meters = 50.0).paceSecondsPerKm, "too short for one")
    }

    @Test
    fun `a snapshot with only distance is empty, as on iOS`() {
        assertTrue(FitnessSnapshot(distanceKm = listOf(DailyAmount(day(20), 1.0))).isEmpty)
        assertFalse(FitnessSnapshot(vo2Max = listOf(DailyAmount(day(20), 41.9))).isEmpty)
        assertEquals(0.0, FitnessSnapshot().averageSteps)
        assertEquals(4_000.0, FitnessSnapshot(listOf(DailyAmount(day(1), 3e3), DailyAmount(day(2), 5e3))).averageSteps)
    }
}

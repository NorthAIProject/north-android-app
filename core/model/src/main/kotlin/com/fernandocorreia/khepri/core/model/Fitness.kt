package com.fernandocorreia.khepri.core.model

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** What one day adds up to, or its average, by the phone's midnights. */
public data class DailyAmount(val day: LocalDate, val value: Double)

/** The kinds of workout the Fitness screen names. Any other is [Other]. */
public enum class WorkoutKind(public val hasPace: Boolean = false) {
    Walk(hasPace = true),
    Run(hasPace = true),
    Ride,
    Hike(hasPace = true),
    Swim,
    Row,
    Elliptical,
    Strength,
    Core,
    Hiit,
    Yoga,
    Pilates,
    Stretching,
    Dance,
    Stairs,
    Cardio,
    Other,
}

public data class FitnessWorkout(
    val id: String,
    val kind: WorkoutKind,
    val start: Instant,
    val duration: Duration,
    val meters: Double? = null,
) {
    val km: Double?
        get() = meters?.let { it / METERS_PER_KM }

    /** For the kinds people think of in pace, over a distance worth one. */
    val paceSecondsPerKm: Double?
        get() = km?.takeIf { kind.hasPace && it >= SHORTEST_PACED_KM }?.let { duration.seconds / it }
}

/**
 * What the phone's health store says about movement. Days are oldest first and only those with a value; workouts are
 * newest first. Never written to disk.
 */
public data class FitnessSnapshot(
    val steps: List<DailyAmount> = emptyList(),
    /** Walked and run, in kilometres. */
    val distanceKm: List<DailyAmount> = emptyList(),
    val workouts: List<FitnessWorkout> = emptyList(),
    val vo2Max: List<DailyAmount> = emptyList(),
) {
    val isEmpty: Boolean
        get() = steps.isEmpty() && workouts.isEmpty() && vo2Max.isEmpty()

    val averageSteps: Double
        get() = if (steps.isEmpty()) 0.0 else steps.sumOf { it.value } / steps.size
}

/** The calendar week at a glance. */
public data class FitnessWeek(
    val days: List<FitnessDay>,
    val distanceKm: Double,
    /** Time spent in workouts. iOS shows Apple's exercise minutes, which Health Connect does not have. */
    val activeMinutes: Int,
    val workouts: Int,
) {
    val steps: Double
        get() = days.sumOf { it.steps }

    /** Over the days that have any, so a week just begun is not dragged down by the days to come. */
    val stepsPerDay: Double
        get() = days.count { it.steps > 0 }.let { if (it == 0) 0.0 else steps / it }
}

/** [active]: a workout started that day. */
public data class FitnessDay(
    val date: LocalDate,
    val steps: Double,
    val active: Boolean,
    val isToday: Boolean,
    val isFuture: Boolean,
)

/** The week [today] is in, from [firstDay] on. A workout belongs to the day it started on in [zone]. */
public fun FitnessSnapshot.week(today: LocalDate, zone: ZoneId, firstDay: DayOfWeek): FitnessWeek {
    val start = today.with(TemporalAdjusters.previousOrSame(firstDay))
    val dates = List(DAYS_PER_WEEK) { start.plusDays(it.toLong()) }
    val stepsByDay = steps.associate { it.day to it.value }
    val done = workouts.filter { it.start.atZone(zone).toLocalDate() in dates }
    val trained = done.map { it.start.atZone(zone).toLocalDate() }.toSet()
    return FitnessWeek(
        days = dates.map { FitnessDay(it, stepsByDay[it] ?: 0.0, it in trained, it == today, it > today) },
        distanceKm = distanceKm.filter { it.day in dates }.sumOf { it.value },
        activeMinutes = done.fold(Duration.ZERO) { sum, workout -> sum + workout.duration }.toMinutes().toInt(),
        workouts = done.size,
    )
}

/** One day's steps, and [change] against the day before it in the data; null when there is none. */
public data class StepDay(val day: LocalDate, val steps: Double, val change: Double?)

/** The last [limit] days, newest first. */
public fun List<DailyAmount>.recentSteps(limit: Int = RECENT_DAYS): List<StepDay> {
    val sorted = sortedBy { it.day }
    return sorted
        .mapIndexed { index, step ->
            StepDay(step.day, step.value, sorted.getOrNull(index - 1)?.let { step.value - it.value })
        }
        .takeLast(limit)
        .reversed()
}

private const val METERS_PER_KM = 1000
private const val SHORTEST_PACED_KM = 0.1
private const val DAYS_PER_WEEK = 7
private const val RECENT_DAYS = 5

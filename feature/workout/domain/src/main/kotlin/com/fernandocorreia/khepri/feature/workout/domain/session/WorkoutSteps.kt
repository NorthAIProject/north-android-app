package com.fernandocorreia.khepri.feature.workout.domain.session

import com.fernandocorreia.khepri.feature.workout.domain.model.LiftMath
import com.fernandocorreia.khepri.feature.workout.domain.model.LoggedSet
import com.fernandocorreia.khepri.feature.workout.domain.model.Pause
import com.fernandocorreia.khepri.feature.workout.domain.model.SetEntry
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutPhase
import java.time.Duration
import java.time.Instant

private const val MOST_RESERVE = 10

/** The set in hand as it was done; null when the workout has no exercise in hand. */
internal fun Workout.setDone(entry: SetEntry, id: String, now: Instant): LoggedSet? = current?.let {
    LoggedSet(
        id = id,
        exerciseKey = LiftMath.key(it.catalogSlug, it.name),
        exerciseName = it.name,
        exerciseSlug = it.catalogSlug,
        setNumber = setNumber,
        weightKg = entry.weightKg.coerceAtLeast(0.0),
        reps = entry.reps.coerceAtLeast(1),
        kind = entry.kind,
        rir = entry.rir?.coerceIn(0, MOST_RESERVE),
        performedAt = now,
    )
}

/** The set in hand counted: rest, with the next one waiting. Not for the last set, which ends the workout. */
internal fun Workout.afterSet(now: Instant): Workout {
    val done = current ?: return this
    val rest = Duration.ofSeconds(done.restSeconds.toLong())
    val counted = copy(completedSets = completedSets + 1, phase = resting(rest, now))
    return if (setNumber < done.sets) counted.copy(setNumber = setNumber + 1)
    else counted.copy(exerciseIndex = exerciseIndex + 1, setNumber = 1)
}

internal fun Workout.withoutRest(): Workout =
    if (restEndsAt == null || isPaused) this else copy(phase = WorkoutPhase.Working)

/** Rest is measured by the clock, so one that ran out while nothing was watching is over. */
internal fun Workout.at(now: Instant): Workout = if (restEndsAt?.isAfter(now) == false) withoutRest() else this

internal fun Workout.withLongerRest(by: Duration, now: Instant): Workout {
    val until = restEndsAt?.takeUnless { isPaused } ?: return this
    return copy(phase = WorkoutPhase.Resting(maxOf(until, now) + by))
}

internal fun Workout.paused(now: Instant): Workout =
    if (isOver || isPaused) this
    else copy(pause = Pause(now, restEndsAt?.let { maxOf(Duration.between(now, it), Duration.ZERO) }))

internal fun Workout.resumed(now: Instant): Workout {
    val pause = pause ?: return this
    return copy(
        pause = null,
        pausedTotal = pausedTotal + Duration.between(pause.since, now),
        phase = pause.restLeft?.let { resting(it, now) } ?: phase,
    )
}

private fun resting(rest: Duration, now: Instant): WorkoutPhase =
    if (rest > Duration.ZERO) WorkoutPhase.Resting(now + rest) else WorkoutPhase.Working

package com.fernandocorreia.khepri.feature.workout.domain.model

import com.fernandocorreia.khepri.core.model.WorkoutDay
import com.fernandocorreia.khepri.core.model.WorkoutExercise
import java.time.Duration
import java.time.Instant

/** A training day being done, whole: what the screen shows, and what is written down to pick it up again. */
data class Workout(
    val day: WorkoutDay,
    val startedAt: Instant,
    val phase: WorkoutPhase = WorkoutPhase.Working,
    val exerciseIndex: Int = 0,
    /** From 1, as shown. */
    val setNumber: Int = 1,
    val completedSets: Int = 0,
    val pause: Pause? = null,
    val pausedTotal: Duration = Duration.ZERO,
    /** The server's session; null until it answers, and for good if it refused. */
    val recorded: RecordedSession? = null,
    val notice: WorkoutNotice? = null,
    /** Every set done with a weight, in order. */
    val logged: List<LoggedSet> = emptyList(),
    /** The last workout's sets by [LiftMath.key]. */
    val lastTime: Map<String, List<PastSet>> = emptyMap(),
    /** Where to start each lift, by [LiftMath.key]; empty offline or when no lift has enough history. */
    val nextSets: Map<String, NextSet> = emptyMap(),
) {
    val exercises: List<WorkoutExercise>
        get() = day.exercises

    val isPaused: Boolean
        get() = pause != null

    val isOver: Boolean
        get() = phase is WorkoutPhase.Finished || phase == WorkoutPhase.Discarded

    val current: WorkoutExercise?
        get() = exercises.getOrNull(exerciseIndex)

    /** What comes after the set in hand: the same exercise again, or the next one. */
    val next: WorkoutExercise?
        get() = current?.let { if (setNumber < it.sets) it else exercises.getOrNull(exerciseIndex + 1) }

    val totalSets: Int
        get() = exercises.sumOf { it.sets }

    val isLastSet: Boolean
        get() = exerciseIndex == exercises.lastIndex && setNumber == current?.sets

    /** Start moved later by paused time: a timer from here shows moving time. */
    val movingSince: Instant
        get() = startedAt + pausedTotal

    val restEndsAt: Instant?
        get() = (phase as? WorkoutPhase.Resting)?.until

    /** The rest running down now, for the alert at its end; null while working or paused. */
    val restEnd: RestEnd?
        get() {
            val until = restEndsAt?.takeUnless { isPaused }
            return if (until == null) null else current?.let { RestEnd(until, it.name, setNumber, it.sets) }
        }

    val unsavedSets: Int
        get() = logged.count { it.upload == SetUpload.Failed }

    val volumeKg: Double
        get() = logged.sumOf { it.volumeKg }

    /** This workout's sets of the exercise in hand, in order. */
    val loggedForCurrent: List<LoggedSet>
        get() = currentKey.let { key -> logged.filter { it.exerciseKey == key } }

    /** Last time's sets of the exercise in hand, warm-ups too. */
    val lastTimeForCurrent: List<PastSet>
        get() = lastTime[currentKey].orEmpty()

    /**
     * The server's suggestion for the set in hand: only for an exercise's first set of the workout. After that the set
     * just done is the better guide.
     */
    val nextSetForCurrent: NextSet?
        get() = if (loggedForCurrent.isEmpty()) nextSets[currentKey] else null

    /**
     * What the set in hand starts from: this workout's previous set of the exercise, else the suggestion, else the same
     * set last time, else last time's final one. Null when it was never done with a weight.
     */
    val suggestedWeightKg: Double?
        get() = loggedForCurrent.lastOrNull()?.weightKg ?: nextSetForCurrent?.weightKg ?: sameSetLastTime?.weightKg

    /** The suggestion's reps, else the plan's number, else last time's. */
    val suggestedReps: Int
        get() =
            nextSetForCurrent?.reps ?: current?.let { LiftMath.reps(it.reps) } ?: sameSetLastTime?.reps ?: DEFAULT_REPS

    /** Warm-ups usually come in a row, then work sets. The first set of an exercise is work. */
    val suggestedKind: SetKind
        get() = loggedForCurrent.lastOrNull()?.kind ?: SetKind.Work

    /**
     * Each exercise's best set today, where it beat every set of the last workout by estimated max. Sets that give no
     * estimate never count.
     */
    val improvements: List<LoggedSet>
        get() =
            logged
                .groupBy { it.exerciseKey }
                .mapNotNull { (key, sets) ->
                    val best = sets.maxBy { it.estimatedMaxKg ?: 0.0 }
                    val before = lastTime[key].orEmpty().mapNotNull { it.estimatedMaxKg }.maxOrNull()
                    val now = best.estimatedMaxKg
                    best.takeIf { before != null && now != null && now > before + NOTICEABLE_KG }
                }
                .sortedBy { it.exerciseName }

    /** Time not paused, up to [now] or the end. */
    fun movingTime(now: Instant): Duration {
        val end = (phase as? WorkoutPhase.Finished)?.at ?: pause?.since ?: now
        return Duration.between(startedAt, end) - pausedTotal
    }

    private val currentKey: String?
        get() = current?.let { LiftMath.key(it.catalogSlug, it.name) }

    private val sameSetLastTime: PastSet?
        get() {
            val work = lastTimeForCurrent.filter { it.kind.counts }
            return work.firstOrNull { it.setNumber == setNumber } ?: work.lastOrNull()
        }

    private companion object {
        const val DEFAULT_REPS = 10
        const val NOTICEABLE_KG = 0.05
    }
}

sealed interface WorkoutPhase {
    data object Working : WorkoutPhase

    data class Resting(val until: Instant) : WorkoutPhase

    data class Finished(val at: Instant) : WorkoutPhase

    data object Discarded : WorkoutPhase
}

/** Paused [since], with [restLeft] when it was in the middle of a rest. */
data class Pause(val since: Instant, val restLeft: Duration? = null)

/** The end of a rest and the set waiting after it. */
data class RestEnd(val endsAt: Instant, val exerciseName: String, val setNumber: Int, val totalSets: Int)

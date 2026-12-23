package com.fernandocorreia.khepri.feature.workout.domain.model

import java.time.Instant

/**
 * What a set was for. A warm-up is logged so the workout reads as it happened, but it is left out of volume and
 * records, and does not use up one of the plan's sets. A drop set is work.
 */
enum class SetKind {
    Work,
    WarmUp,
    Drop;

    val counts: Boolean
        get() = this != WarmUp
}

/** A set as the person says it was done. No [rir], reps in reserve, when they did not say. */
data class SetEntry(val weightKg: Double, val reps: Int, val kind: SetKind = SetKind.Work, val rir: Int? = null)

/** A set of this workout. [id] is made on the phone and sent on every try, so a retry never logs it twice. */
data class LoggedSet(
    val id: String,
    val exerciseKey: String,
    val exerciseName: String,
    val exerciseSlug: String?,
    val setNumber: Int,
    val weightKg: Double,
    val reps: Int,
    val kind: SetKind,
    val rir: Int?,
    val performedAt: Instant,
    val upload: SetUpload = SetUpload.Pending,
) {
    /** Weight times reps. A warm-up has none, as on the server. */
    val volumeKg: Double
        get() = if (kind.counts) weightKg * reps else 0.0

    val estimatedMaxKg: Double?
        get() = LiftMath.estimatedMax(weightKg, reps, rir, kind)
}

/** Whether the server has a set. */
sealed interface SetUpload {
    /** Not answered yet, or the app was killed before it was. */
    data object Pending : SetUpload

    data class Saved(val id: String) : SetUpload

    data object Failed : SetUpload
}

/** A set of the last workout that had the exercise. */
data class PastSet(
    val setNumber: Int,
    val weightKg: Double,
    val reps: Int,
    val kind: SetKind = SetKind.Work,
    val rir: Int? = null,
) {
    /** By the same rule as a set done now, never the server's plain estimate, which leaves the reserve out. */
    val estimatedMaxKg: Double?
        get() = LiftMath.estimatedMax(weightKg, reps, rir, kind)
}

/** Where the server would start an exercise, with its [reason] in the person's language. */
data class NextSet(val weightKg: Double, val reps: Int, val reason: String)

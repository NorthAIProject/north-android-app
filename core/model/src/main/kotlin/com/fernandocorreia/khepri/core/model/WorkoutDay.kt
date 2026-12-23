package com.fernandocorreia.khepri.core.model

/** A training day to be done set by set. [weekday] is the server's English name, sent back as it came. */
public data class WorkoutDay(val weekday: String, val focus: String, val exercises: List<WorkoutExercise>)

/**
 * One exercise of a [WorkoutDay], as this week asks for it: [sets] is never 0. An imported plan can leave [restSeconds]
 * at 0 and [reps] blank.
 */
public data class WorkoutExercise(
    val name: String,
    val sets: Int,
    val reps: String,
    val restSeconds: Int,
    val formCues: String? = null,
    val catalogSlug: String? = null,
    val hasArt: Boolean = false,
)

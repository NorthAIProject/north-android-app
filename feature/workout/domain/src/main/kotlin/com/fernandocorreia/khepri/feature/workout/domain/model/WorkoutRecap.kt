package com.fernandocorreia.khepri.feature.workout.domain.model

/** A finished workout, exercise by exercise, against the last time each was done. */
data class WorkoutRecap(
    /** The server's sentence, in the person's language; null in a recap made on the phone, which the screen words. */
    val sentence: String?,
    val exercises: List<RecapExercise>,
) {
    val hasComparison: Boolean
        get() = exercises.any { it.previousVolumeKg != null }

    /** False after bodyweight only: no bars worth drawing. */
    val hasVolume: Boolean
        get() = exercises.any { it.volumeKg > 0 }
}

data class RecapExercise(
    val name: String,
    val sets: Int,
    val volumeKg: Double,
    /** The best set by estimated max; null for a bodyweight movement. */
    val best: BestSet? = null,
    /** Null when no set gives an estimate. */
    val estimatedMaxKg: Double? = null,
    /** How the estimated max moved; null when one of the two workouts gives none. */
    val changeKg: Double? = null,
    /** Null when it was not done before with a weight. */
    val previousVolumeKg: Double? = null,
)

data class BestSet(val weightKg: Double, val reps: Int)

/**
 * The recap from what the phone saw, for when the server's is not there. Warm-ups are left out, as the server leaves
 * them out.
 */
fun Workout.recap(): WorkoutRecap =
    WorkoutRecap(
        sentence = null,
        exercises =
            logged
                .filter { it.kind.counts }
                .groupBy { it.exerciseKey }
                .map { (key, sets) -> recapOf(sets, lastTime[key].orEmpty().filter { it.kind.counts }) },
    )

private fun recapOf(sets: List<LoggedSet>, before: List<PastSet>): RecapExercise {
    val best = sets.best()
    val now = best?.estimatedMaxKg
    val then = before.mapNotNull { it.estimatedMaxKg }.maxOrNull()
    return RecapExercise(
        name = sets.last().exerciseName,
        sets = sets.size,
        volumeKg = sets.sumOf { it.volumeKg },
        best = best?.let { BestSet(it.weightKg, it.reps) },
        estimatedMaxKg = now,
        changeKg = if (now != null && then != null) now - then else null,
        previousVolumeKg = before.takeIf { it.isNotEmpty() }?.sumOf { it.weightKg * it.reps },
    )
}

/** By estimated max, or by plain Epley when every set is too long for one, so the exercise still names a best set. */
private fun List<LoggedSet>.best(): LoggedSet? {
    val loaded = filter { it.weightKg > 0 }
    return loaded.filter { it.estimatedMaxKg != null }.maxByOrNull { it.estimatedMaxKg ?: 0.0 }
        ?: loaded.maxByOrNull { LiftMath.oneRepMax(it.weightKg, it.reps) }
}

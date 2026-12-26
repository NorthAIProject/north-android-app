package com.fernandocorreia.khepri.feature.progress.domain.model

import java.time.LocalDate

/** Lifting over a window, in kilograms. */
data class Lifting(
    val volumeKg: Double,
    /** The window before; zero when nothing was lifted in it. */
    val priorVolumeKg: Double,
    val sets: Int,
    val workouts: Int,
    val reps: Int,
    val records: List<LiftRecord>,
    val weekly: List<DatedAmount>,
    val exercises: List<LiftedExercise>,
    val muscles: List<MuscleSets>,
) {
    /** The change in volume on the window before, in percent; null with none to compare. */
    val volumeChangePct: Double?
        get() = if (priorVolumeKg > 0) (volumeKg - priorVolumeKg) / priorVolumeKg * PERCENT else null

    private companion object {
        const val PERCENT = 100
    }
}

/** A new best estimated max, and by how much. */
data class LiftRecord(
    val exercise: String,
    val date: LocalDate,
    val weightKg: Double,
    val reps: Int,
    val gainKg: Double,
)

/** One exercise. [bestE1rmKg] is 0 when no set gives an estimate; [trend] is the estimated max day by day. */
data class LiftedExercise(
    val key: String,
    val name: String,
    val sets: Int,
    val reps: Int,
    val volumeKg: Double,
    val bestWeightKg: Double,
    val bestE1rmKg: Double,
    val lastOn: LocalDate,
    val trend: List<DatedAmount>,
)

/** [muscle] is the catalog's id, as `upper_back`. */
data class MuscleSets(val muscle: String, val sets: Int)

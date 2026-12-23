package com.fernandocorreia.khepri.feature.training.domain.model

/** One exercise in a list of the library. */
data class ExerciseListing(
    val slug: String,
    val name: String,
    val primaryMuscles: List<String>,
    val equipment: String,
    val hasArt: Boolean,
)

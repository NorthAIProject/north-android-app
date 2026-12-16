package com.fernandocorreia.khepri.feature.coach.domain.model

/** What an exercise card under a reply shows: the movement's name and the muscles it works. */
data class ExerciseSummary(
    val slug: String,
    val name: String,
    val primaryMuscles: List<String>,
    val secondaryMuscles: List<String>,
)

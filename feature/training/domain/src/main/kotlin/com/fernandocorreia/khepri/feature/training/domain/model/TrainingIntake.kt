package com.fernandocorreia.khepri.feature.training.domain.model

/** What a plan is built from. [experience], [equipment] and [weekdays] are the server's own words. */
data class TrainingIntake(
    val goal: String,
    val experience: String,
    val daysPerWeek: Int,
    val sessionMinutes: Int,
    val equipment: Set<String> = emptySet(),
    val limitations: String = "",
    val weekdays: Set<String> = emptySet(),
)

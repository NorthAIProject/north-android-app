package com.fernandocorreia.khepri.feature.progress.domain.model

import java.time.LocalDate

/** What the server keeps about the body that Fitness shows; null is not logged yet. [sex] is the server's word. */
data class FitnessBody(
    val weightKg: Double? = null,
    val born: LocalDate? = null,
    val sex: String? = null,
    val goal: CalorieGoal? = null,
)

/** The goal the day's calories were worked out for. [kind] is the server's word: "cutting". */
data class CalorieGoal(val kind: String, val calories: Double, val proteinG: Double)

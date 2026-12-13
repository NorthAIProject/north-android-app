package com.fernandocorreia.khepri.feature.coach.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.coach.domain.model.ExerciseSummary

/** The exercises a reply names, for their cards. Live, never stored. */
fun interface ExerciseCatalog {
    suspend fun exercise(slug: String): Outcome<ExerciseSummary>
}

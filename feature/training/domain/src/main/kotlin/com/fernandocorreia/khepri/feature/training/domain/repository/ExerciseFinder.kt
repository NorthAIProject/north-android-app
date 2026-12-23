package com.fernandocorreia.khepri.feature.training.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.training.domain.model.ExerciseListing

/** Lists of exercises: what fits a day, what could take one's place, and the library. */
interface ExerciseFinder {
    suspend fun suggestions(planId: String, day: Int): Outcome<List<ExerciseListing>>

    suspend fun replacements(planId: String, day: Int, index: Int): Outcome<List<ExerciseListing>>

    /** [muscle] is a key of the catalog, such as `quads`. */
    suspend fun search(query: String, muscle: String? = null): Outcome<List<ExerciseListing>>
}

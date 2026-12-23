package com.fernandocorreia.khepri.core.common

import com.fernandocorreia.khepri.core.model.ExerciseDetail
import com.fernandocorreia.khepri.core.model.Outcome

/**
 * The exercise catalog, for every feature that names or draws a movement (coach cards, training days, the workout).
 * Drawn by the training feature's data; what it has answered once is kept for as long as the process lives.
 */
public fun interface ExerciseCatalog {
    public suspend fun exercise(slug: String): Outcome<ExerciseDetail>
}

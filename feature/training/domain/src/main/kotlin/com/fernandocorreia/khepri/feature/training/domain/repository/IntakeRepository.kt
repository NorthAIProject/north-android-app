package com.fernandocorreia.khepri.feature.training.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingIntake

/** Building a plan from the training intake. */
interface IntakeRepository {
    /** The answers the last plan was built from; null when there are none. */
    suspend fun latest(): Outcome<TrainingIntake?>

    /** Builds a plan, which can take a minute, and follows it. */
    suspend fun create(intake: TrainingIntake): Outcome<Unit>
}

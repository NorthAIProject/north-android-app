package com.fernandocorreia.khepri.feature.progress.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.FitnessBody

/** Live only, never stored. */
interface FitnessBodyRepository {
    suspend fun body(): Outcome<FitnessBody>
}

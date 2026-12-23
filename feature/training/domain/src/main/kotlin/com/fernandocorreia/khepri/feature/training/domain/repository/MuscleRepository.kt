package com.fernandocorreia.khepri.feature.training.domain.repository

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.training.domain.model.MuscleHeat
import kotlinx.coroutines.flow.Flow

/** What the last week of training worked. Never on disk. */
interface MuscleRepository {
    fun observe(): Flow<Cached<MuscleHeat>?>

    suspend fun refresh(): Outcome<Unit>
}

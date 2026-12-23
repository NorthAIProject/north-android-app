package com.fernandocorreia.khepri.feature.training.domain.repository

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.training.domain.model.ExerciseListing
import kotlinx.coroutines.flow.Flow

/** The library as it opens: its first exercises, with no search and no filter. */
interface LibraryRepository {
    fun observe(): Flow<Cached<List<ExerciseListing>>?>

    suspend fun refresh(): Outcome<Unit>
}

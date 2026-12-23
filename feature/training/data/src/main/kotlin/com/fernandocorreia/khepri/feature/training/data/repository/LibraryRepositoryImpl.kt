package com.fernandocorreia.khepri.feature.training.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.ExercisesApi
import com.fernandocorreia.khepri.core.api.model.ExerciseListDto
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.Snapshot
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.training.data.remote.toListings
import com.fernandocorreia.khepri.feature.training.domain.model.ExerciseListing
import com.fernandocorreia.khepri.feature.training.domain.repository.LibraryRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

internal class LibraryRepositoryImpl
@Inject
constructor(private val api: ExercisesApi, private val snapshots: AccountSnapshots) : LibraryRepository {
    override fun observe(): Flow<Cached<List<ExerciseListing>>?> = snapshots.observe(LIBRARY)

    override suspend fun refresh(): Outcome<Unit> =
        snapshots.refresh(
            LIBRARY,
            fetch = {
                apiCall(map = { it.also(ExerciseListDto::toListings) }) { api.searchExercises(limit = LIBRARY_PAGE) }
            },
        )

    private companion object {
        val LIBRARY = Snapshot("exercise_library", ExerciseListDto.serializer(), ExerciseListDto::toListings)
    }
}

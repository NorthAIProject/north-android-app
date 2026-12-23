package com.fernandocorreia.khepri.feature.training.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.ExercisesApi
import com.fernandocorreia.khepri.core.api.endpoint.TrainingApi
import com.fernandocorreia.khepri.core.api.model.ExerciseListDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.training.data.remote.toListings
import com.fernandocorreia.khepri.feature.training.domain.model.ExerciseListing
import com.fernandocorreia.khepri.feature.training.domain.repository.ExerciseFinder
import javax.inject.Inject
import retrofit2.Response

internal class ExerciseFinderImpl
@Inject
constructor(private val training: TrainingApi, private val exercises: ExercisesApi) : ExerciseFinder {
    override suspend fun suggestions(planId: String, day: Int): Outcome<List<ExerciseListing>> = listed {
        training.suggestExercisesForDay(planId, day)
    }

    override suspend fun replacements(planId: String, day: Int, index: Int): Outcome<List<ExerciseListing>> = listed {
        training.suggestReplacements(planId, day, index)
    }

    override suspend fun search(query: String, muscle: String?): Outcome<List<ExerciseListing>> = listed {
        exercises.searchExercises(q = query.trim().ifEmpty { null }, muscle = muscle, limit = LIBRARY_PAGE)
    }

    private suspend fun listed(call: suspend () -> Response<ExerciseListDto>): Outcome<List<ExerciseListing>> =
        apiCall(map = { list -> list.toListings() }, call)
}

/** How many exercises one look at the library brings. */
internal const val LIBRARY_PAGE = 60

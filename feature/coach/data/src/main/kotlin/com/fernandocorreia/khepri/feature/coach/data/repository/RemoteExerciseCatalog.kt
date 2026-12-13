package com.fernandocorreia.khepri.feature.coach.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.ExercisesApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.coach.data.remote.toExercise
import com.fernandocorreia.khepri.feature.coach.domain.model.ExerciseSummary
import com.fernandocorreia.khepri.feature.coach.domain.repository.ExerciseCatalog
import javax.inject.Inject

internal class RemoteExerciseCatalog @Inject constructor(private val api: ExercisesApi) : ExerciseCatalog {
    override suspend fun exercise(slug: String): Outcome<ExerciseSummary> =
        apiCall(map = { it.toExercise() }) { api.getExercise(slug) }
}

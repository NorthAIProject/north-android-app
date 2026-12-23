package com.fernandocorreia.khepri.feature.training.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.ExercisesApi
import com.fernandocorreia.khepri.core.common.ExerciseCatalog
import com.fernandocorreia.khepri.core.model.ExerciseDetail
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.training.data.remote.toExercise
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** Each exercise is asked for once while the process lives (iOS `ExerciseCache`); a failure is asked again. */
@Singleton
internal class RemoteExerciseCatalog @Inject constructor(private val api: ExercisesApi) : ExerciseCatalog {
    @Suppress("AccountStateNeedsCleaner") // The catalog, the same for every account.
    private val known = ConcurrentHashMap<String, ExerciseDetail>()

    override suspend fun exercise(slug: String): Outcome<ExerciseDetail> =
        known[slug]?.let { Outcome.Ok(it) }
            ?: apiCall(map = { it.toExercise() }) { api.getExercise(slug) }
                .also { if (it is Outcome.Ok) known[slug] = it.value }
}

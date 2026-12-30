package com.fernandocorreia.khepri.feature.progress.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.CalculatorApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.progress.data.remote.toFitnessBody
import com.fernandocorreia.khepri.feature.progress.domain.model.FitnessBody
import com.fernandocorreia.khepri.feature.progress.domain.repository.FitnessBodyRepository
import javax.inject.Inject

/** The weight and the goal from the calculator, which Nutrition's Body & Goal page writes. */
internal class FitnessBodyRepositoryImpl @Inject constructor(private val api: CalculatorApi) : FitnessBodyRepository {
    override suspend fun body(): Outcome<FitnessBody> = apiCall(map = { it.toFitnessBody() }) { api.getCalculator() }
}

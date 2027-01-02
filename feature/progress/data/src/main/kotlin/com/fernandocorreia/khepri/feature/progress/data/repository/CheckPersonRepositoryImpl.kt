package com.fernandocorreia.khepri.feature.progress.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.CalculatorApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.progress.data.remote.toCheckPerson
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPerson
import com.fernandocorreia.khepri.feature.progress.domain.repository.CheckPersonRepository
import javax.inject.Inject

/** The weight, height, age and sex the calculator holds, which Body & Goal writes. */
internal class CheckPersonRepositoryImpl @Inject constructor(private val api: CalculatorApi) : CheckPersonRepository {
    override suspend fun person(): Outcome<CheckPerson> = apiCall(map = { it.toCheckPerson() }) { api.getCalculator() }
}

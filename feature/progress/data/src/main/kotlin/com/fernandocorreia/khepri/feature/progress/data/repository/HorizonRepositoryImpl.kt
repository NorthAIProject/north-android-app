package com.fernandocorreia.khepri.feature.progress.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.HorizonApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.progress.data.remote.toHorizon
import com.fernandocorreia.khepri.feature.progress.data.remote.toLiftForecast
import com.fernandocorreia.khepri.feature.progress.domain.model.Horizon
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftForecast
import com.fernandocorreia.khepri.feature.progress.domain.model.WhatIf
import com.fernandocorreia.khepri.feature.progress.domain.repository.HorizonRepository
import javax.inject.Inject

/** iOS `HorizonService`, live only, as `TrainingStatsRepositoryImpl`. */
internal class HorizonRepositoryImpl @Inject constructor(private val api: HorizonApi) : HorizonRepository {
    override suspend fun horizon(whatIf: WhatIf): Outcome<Horizon> =
        apiCall(map = { it.toHorizon() }) {
            api.getHorizon(whatIf.weeksOff, if (whatIf.extraSession) 1 else 0, whatIf.lighterWeek)
        }

    override suspend fun lift(key: String): Outcome<LiftForecast> =
        apiCall(map = { it.toLiftForecast() }) { api.getHorizonLift(key) }
}

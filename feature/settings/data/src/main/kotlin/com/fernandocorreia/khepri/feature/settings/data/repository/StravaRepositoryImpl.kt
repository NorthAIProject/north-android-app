package com.fernandocorreia.khepri.feature.settings.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.FitnessApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.settings.data.remote.toAuthorizeUrl
import com.fernandocorreia.khepri.feature.settings.data.remote.toStravaStatus
import com.fernandocorreia.khepri.feature.settings.domain.model.StravaStatus
import com.fernandocorreia.khepri.feature.settings.domain.repository.StravaRepository
import javax.inject.Inject

internal class StravaRepositoryImpl @Inject constructor(private val api: FitnessApi) : StravaRepository {
    override suspend fun strava(): Outcome<StravaStatus> =
        apiCall(map = { it.toStravaStatus() }) { api.getStravaStatus() }

    override suspend fun authorizeUrl(): Outcome<String> =
        apiCall(map = { it.toAuthorizeUrl() }) { api.connectStrava() }

    override suspend fun sync(): Outcome<Unit> = apiCallUnit { api.syncStrava() }

    override suspend fun disconnect(): Outcome<Unit> = apiCallUnit { api.disconnectStrava() }
}

package com.fernandocorreia.khepri.core.health.send

import com.fernandocorreia.khepri.core.api.endpoint.HealthApi
import com.fernandocorreia.khepri.core.api.model.HealthSyncRequestDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import javax.inject.Inject

internal data class Sent(val readings: Int, val workouts: Int)

internal class HealthUploader @Inject constructor(private val api: HealthApi) {
    suspend fun send(request: HealthSyncRequestDto): Outcome<Sent> =
        apiCall(map = { Sent(it.readings, it.workouts) }) { api.syncHealth(request) }

    /** Names the source: without it the server deletes what an iPhone sent. */
    suspend fun forget(): Outcome<Unit> = apiCallUnit { api.forgetHealth(HealthApi.SourceForgetHealth.HEALTH_CONNECT) }
}

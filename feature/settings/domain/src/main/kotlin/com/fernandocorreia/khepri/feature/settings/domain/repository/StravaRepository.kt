package com.fernandocorreia.khepri.feature.settings.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.StravaStatus

interface StravaRepository {
    suspend fun strava(): Outcome<StravaStatus>

    /** Where Strava signs the person in; an `https` address. The browser comes back on `khepri://fitness/strava`. */
    suspend fun authorizeUrl(): Outcome<String>

    /** Queues a sync; the server answers before it runs. */
    suspend fun sync(): Outcome<Unit>

    suspend fun disconnect(): Outcome<Unit>
}

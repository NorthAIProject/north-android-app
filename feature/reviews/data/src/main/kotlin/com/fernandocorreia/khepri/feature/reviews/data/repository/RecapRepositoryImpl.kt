package com.fernandocorreia.khepri.feature.reviews.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.RecapApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.reviews.data.remote.toAudience
import com.fernandocorreia.khepri.feature.reviews.data.remote.toQuery
import com.fernandocorreia.khepri.feature.reviews.data.remote.toRecap
import com.fernandocorreia.khepri.feature.reviews.data.remote.toRequest
import com.fernandocorreia.khepri.feature.reviews.domain.model.Recap
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapAudience
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapRange
import com.fernandocorreia.khepri.feature.reviews.domain.repository.RecapRepository
import javax.inject.Inject

/** iOS `PeriodRecapService`. Computed by the server each time and kept nowhere. */
internal class RecapRepositoryImpl @Inject constructor(private val api: RecapApi) : RecapRepository {
    override suspend fun recap(range: RecapRange): Outcome<Recap> =
        apiCall(map = { it.toRecap() }) { api.getRecap(range.toQuery()) }

    override suspend fun post(range: RecapRange, shareTraining: Boolean): Outcome<RecapAudience> =
        apiCall(map = { it.toAudience() }) { api.shareRecap(range.toRequest(shareTraining)) }
}

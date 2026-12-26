package com.fernandocorreia.khepri.feature.reviews.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.WeeklyApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.reviews.data.remote.toRequest
import com.fernandocorreia.khepri.feature.reviews.data.remote.toReview
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekDraft
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeeklyReview
import com.fernandocorreia.khepri.feature.reviews.domain.repository.WeeklyReviewRepository
import javax.inject.Inject

/** iOS `WeeklyService`, live only: reading the review is what asks for the week's report. */
internal class WeeklyReviewRepositoryImpl @Inject constructor(private val api: WeeklyApi) : WeeklyReviewRepository {
    override suspend fun review(): Outcome<WeeklyReview> = apiCall(map = { it.toReview() }) { api.getWeeklyReview() }

    override suspend fun save(draft: WeekDraft): Outcome<Unit> =
        apiCall(map = {}) { api.setWeeklyFocus(draft.toRequest()) }
}

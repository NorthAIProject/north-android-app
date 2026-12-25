package com.fernandocorreia.khepri.feature.reviews.ui.weekly

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekDraft
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeeklyReview
import com.fernandocorreia.khepri.feature.reviews.domain.repository.WeeklyReviewRepository
import kotlinx.coroutines.CompletableDeferred

class FakeWeeks : WeeklyReviewRepository {
    var review: WeeklyReview = previewWeeklyReview
    var unread: AppError? = null
    var refusal: AppError? = null
    /** Holds each save before it is answered. */
    var gate: CompletableDeferred<Unit>? = null
    val saved = mutableListOf<WeekDraft>()

    override suspend fun review(): Outcome<WeeklyReview> = unread?.let { Outcome.Err(it) } ?: Outcome.Ok(review)

    override suspend fun save(draft: WeekDraft): Outcome<Unit> {
        saved += draft
        gate?.await()
        return refusal?.let { Outcome.Err(it) } ?: Outcome.Ok(Unit)
    }
}

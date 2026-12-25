package com.fernandocorreia.khepri.feature.reviews.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekDraft
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeeklyReview

interface WeeklyReviewRepository {
    suspend fun review(): Outcome<WeeklyReview>

    suspend fun save(draft: WeekDraft): Outcome<Unit>
}

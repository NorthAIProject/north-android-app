package com.fernandocorreia.khepri.feature.reviews.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.reviews.domain.model.Recap
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapAudience
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapRange

interface RecapRepository {
    suspend fun recap(range: RecapRange): Outcome<Recap>

    /**
     * Posts the recap to the feed. The same range on the same day is one post, updated. [shareTraining] also turns on
     * sharing training, without which nobody else sees it.
     */
    suspend fun post(range: RecapRange, shareTraining: Boolean): Outcome<RecapAudience>
}

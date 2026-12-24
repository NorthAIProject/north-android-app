package com.fernandocorreia.khepri.feature.today.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.today.domain.model.DailyPosts

/** iOS `DailyPostService`. */
interface DailyPostRepository {
    suspend fun posts(): Outcome<DailyPosts>

    /** Gives kudos or takes them back; asking for what already is changes nothing. */
    suspend fun kudos(id: String, given: Boolean): Outcome<Unit>
}

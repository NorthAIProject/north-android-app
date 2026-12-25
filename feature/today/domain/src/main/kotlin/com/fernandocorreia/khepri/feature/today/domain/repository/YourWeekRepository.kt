package com.fernandocorreia.khepri.feature.today.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.today.domain.model.YourWeek

/** Read live each time, never stored. */
fun interface YourWeekRepository {
    suspend fun week(): Outcome<YourWeek>
}

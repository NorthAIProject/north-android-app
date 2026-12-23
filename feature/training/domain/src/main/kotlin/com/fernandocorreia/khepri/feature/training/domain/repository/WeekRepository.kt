package com.fernandocorreia.khepri.feature.training.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.training.domain.model.Week
import com.fernandocorreia.khepri.feature.training.domain.model.WeekRequest
import com.fernandocorreia.khepri.feature.training.domain.model.WeekSuggestion

/** Which days a week trains. This week, once changed, is the one in [TrainingRepository.observe]. */
interface WeekRepository {
    suspend fun nextWeek(): Outcome<Week>

    /** The week [request] would make, without saving it. */
    suspend fun suggest(request: WeekRequest, next: Boolean): Outcome<WeekSuggestion>

    suspend fun save(request: WeekRequest, next: Boolean): Outcome<Unit>

    /** Back to the plan's usual week. */
    suspend fun reset(next: Boolean): Outcome<Unit>
}

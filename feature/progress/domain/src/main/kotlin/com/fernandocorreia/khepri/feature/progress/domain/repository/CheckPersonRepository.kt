package com.fernandocorreia.khepri.feature.progress.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPerson

fun interface CheckPersonRepository {
    /** What the account already knows about the person that a check needs. */
    suspend fun person(): Outcome<CheckPerson>
}

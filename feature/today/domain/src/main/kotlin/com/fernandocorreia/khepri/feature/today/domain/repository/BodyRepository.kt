package com.fernandocorreia.khepri.feature.today.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.today.domain.model.BodyEntry

/** Everything the body sheet saves. */
fun interface BodyRepository {
    suspend fun log(entry: BodyEntry): Outcome<Unit>
}

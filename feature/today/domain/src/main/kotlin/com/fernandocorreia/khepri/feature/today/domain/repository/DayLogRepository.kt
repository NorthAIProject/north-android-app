package com.fernandocorreia.khepri.feature.today.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.today.domain.model.DayEntry

/** Everything Quick Add can log (iOS `DayActions`). Never retried by itself: a second try would log twice. */
fun interface DayLogRepository {
    suspend fun log(entry: DayEntry): Outcome<Unit>
}

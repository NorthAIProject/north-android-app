package com.fernandocorreia.khepri.feature.coach.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryChange
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryList

/** Live calls only: memories are read fresh each time, never stored, as iOS does. */
interface MemoryRepository {
    suspend fun memories(): Outcome<MemoryList>

    suspend fun change(change: MemoryChange): Outcome<Unit>
}

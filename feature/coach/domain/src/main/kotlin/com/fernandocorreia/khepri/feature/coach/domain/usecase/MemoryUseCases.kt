package com.fernandocorreia.khepri.feature.coach.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryChange
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryList
import com.fernandocorreia.khepri.feature.coach.domain.repository.MemoryRepository
import javax.inject.Inject

class LoadMemories @Inject constructor(private val repository: MemoryRepository) {
    suspend operator fun invoke(): Outcome<MemoryList> = repository.memories()
}

/** Announces nothing on the bus: no other screen shows memories. */
class ChangeMemory @Inject constructor(private val repository: MemoryRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(change: MemoryChange): Outcome<Unit> = writes.run { repository.change(change) }
}

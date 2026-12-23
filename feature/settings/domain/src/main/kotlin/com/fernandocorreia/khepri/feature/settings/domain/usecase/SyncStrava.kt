package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.repository.StravaRepository
import javax.inject.Inject

/** Queues a sync. The activities arrive later on the server, so it announces nothing. */
class SyncStrava @Inject constructor(private val repository: StravaRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(): Outcome<Unit> = writes.run {
        repository.sync()
    }
}

package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.repository.StravaRepository
import javax.inject.Inject

/** Imported activities stay, so no other screen changes and it announces nothing. */
class DisconnectStrava
@Inject
constructor(private val repository: StravaRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(): Outcome<Unit> = writes.run {
        repository.disconnect()
    }
}

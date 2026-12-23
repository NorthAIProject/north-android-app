package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.repository.StravaRepository
import javax.inject.Inject

/** The address of Strava's sign-in. The server keeps the attempt open until the browser comes back. */
class BeginStravaConnect
@Inject
constructor(private val repository: StravaRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(): Outcome<String> = writes.run {
        repository.authorizeUrl()
    }
}

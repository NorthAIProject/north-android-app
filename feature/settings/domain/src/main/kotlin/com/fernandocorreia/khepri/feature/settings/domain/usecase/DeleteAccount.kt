package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.repository.SettingsRepository
import javax.inject.Inject

/** Erases the account; the caller signs out on `Ok`. Run as a write, so closing the sheet does not cancel it. */
class DeleteAccount @Inject constructor(private val repository: SettingsRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(confirmEmail: String): Outcome<Unit> = writes.run {
        repository.deleteAccount(confirmEmail)
    }
}

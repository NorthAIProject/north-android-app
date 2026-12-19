package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.SignOutAction
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.repository.SettingsRepository
import javax.inject.Inject

/**
 * Erases the account, then signs out. Both run as one write, so a sheet closed while it runs still ends signed out: an
 * account deleted on the server never stays signed in here.
 */
class DeleteAccount
@Inject
constructor(
    private val repository: SettingsRepository,
    private val writes: AccountWrites,
    private val signOut: SignOutAction,
) {
    suspend operator fun invoke(confirmEmail: String): Outcome<Unit> = writes.run {
        repository.deleteAccount(confirmEmail).also { if (it is Outcome.Ok) signOut.signOut() }
    }
}

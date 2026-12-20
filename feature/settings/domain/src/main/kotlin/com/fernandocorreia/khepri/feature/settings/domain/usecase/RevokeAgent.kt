package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.repository.AgentsRepository
import javax.inject.Inject

/** Cuts the agent off at once; the Assistants page reloads on [DataScope.Profile]. */
class RevokeAgent
@Inject
constructor(
    private val repository: AgentsRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(id: String): Outcome<Unit> = writes.run {
        repository.revoke(id).also { if (it is Outcome.Ok) bus.changed(DataScope.Profile) }
    }
}

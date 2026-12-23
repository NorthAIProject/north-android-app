package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentKind
import com.fernandocorreia.khepri.feature.settings.domain.model.CreatedAgent
import com.fernandocorreia.khepri.feature.settings.domain.repository.AgentsRepository
import javax.inject.Inject

/** Connects an agent; the Assistants page reloads on [DataScope.Profile]. */
class CreateAgent
@Inject
constructor(
    private val repository: AgentsRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(name: String, kind: AgentKind): Outcome<CreatedAgent> = writes.run {
        repository.create(name.trim(), kind).also { if (it is Outcome.Ok) bus.changed(DataScope.Profile) }
    }
}

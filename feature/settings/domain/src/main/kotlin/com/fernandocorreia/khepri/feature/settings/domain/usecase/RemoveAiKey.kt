package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.repository.AiProviderRepository
import javax.inject.Inject

/** Back to Khepri's providers; the AI Provider page reloads on [DataScope.Profile]. */
class RemoveAiKey
@Inject
constructor(
    private val repository: AiProviderRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(): Outcome<Unit> = writes.run {
        repository.removeAiKey().also { if (it is Outcome.Ok) bus.changed(DataScope.Profile) }
    }
}

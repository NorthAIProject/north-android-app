package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.AiKey
import com.fernandocorreia.khepri.feature.settings.domain.model.AiSettings
import com.fernandocorreia.khepri.feature.settings.domain.repository.AiProviderRepository
import javax.inject.Inject

/**
 * The coach answers with the person's own key from the next turn; the AI Provider page reloads on [DataScope.Profile].
 */
class SaveAiKey
@Inject
constructor(
    private val repository: AiProviderRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(key: AiKey): Outcome<AiSettings> = writes.run {
        repository.saveAiKey(key).also { if (it is Outcome.Ok) bus.changed(DataScope.Profile) }
    }
}

package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.Preferences
import com.fernandocorreia.khepri.feature.settings.domain.repository.SettingsRepository
import javax.inject.Inject

/** Units change how other screens show weights and distances. */
class SavePreferences
@Inject
constructor(
    private val repository: SettingsRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(preferences: Preferences): Outcome<Preferences> = writes.run {
        repository.savePreferences(preferences).also { if (it is Outcome.Ok) bus.changed(DataScope.Profile) }
    }
}

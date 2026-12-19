package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.Profile
import com.fernandocorreia.khepri.feature.settings.domain.repository.SettingsRepository
import javax.inject.Inject

/** Name, time zone and language show elsewhere: the profile changes for every screen. */
class SaveProfile
@Inject
constructor(
    private val repository: SettingsRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(profile: Profile): Outcome<Profile> = writes.run {
        repository.saveProfile(profile).also { if (it is Outcome.Ok) bus.changed(DataScope.Profile) }
    }
}

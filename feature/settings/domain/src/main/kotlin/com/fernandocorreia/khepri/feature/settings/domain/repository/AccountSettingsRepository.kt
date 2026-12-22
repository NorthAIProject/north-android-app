package com.fernandocorreia.khepri.feature.settings.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceSetting
import com.fernandocorreia.khepri.feature.settings.domain.model.AccountSettings

/** The part of the account's profile that every device follows. Every call is live. */
interface AccountSettingsRepository {
    suspend fun accountSettings(): Outcome<AccountSettings>

    /**
     * Saves only the appearance; [SettingsRepository.saveProfile] never sends it, so an older profile cannot undo a
     * newer choice. Refused with [UNKNOWN_VALUE] while the profile holds a tone this build does not know.
     */
    suspend fun saveAppearance(setting: AppearanceSetting): Outcome<Unit>
}

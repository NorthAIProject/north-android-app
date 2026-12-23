package com.fernandocorreia.khepri.feature.settings.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.SettingsApi
import com.fernandocorreia.khepri.core.api.model.ProfileDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.settings.data.remote.toAccountSettings
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceSetting
import com.fernandocorreia.khepri.feature.settings.domain.model.AccountSettings
import com.fernandocorreia.khepri.feature.settings.domain.repository.AccountSettingsRepository
import com.fernandocorreia.khepri.feature.settings.domain.repository.UnknownField
import javax.inject.Inject

internal class AccountSettingsRepositoryImpl @Inject constructor(private val api: SettingsApi) :
    AccountSettingsRepository {
    override suspend fun accountSettings(): Outcome<AccountSettings> =
        apiCall(map = { it.toAccountSettings() }) { api.getProfile() }

    /** The server takes a whole profile, so its own is read and sent back with only the appearance changed, as iOS. */
    override suspend fun saveAppearance(setting: AppearanceSetting): Outcome<Unit> =
        when (val stored = apiCall { api.getProfile() }) {
            is Outcome.Err -> stored
            is Outcome.Ok ->
                if (stored.value.coachingTone == ProfileDto.CoachingTone.UNKNOWN) {
                    unsendable(UnknownField.COACHING_TONE)
                } else {
                    apiCall(map = {}) { api.updateProfile(stored.value.copy(appearance = setting.wire)) }
                }
        }
}

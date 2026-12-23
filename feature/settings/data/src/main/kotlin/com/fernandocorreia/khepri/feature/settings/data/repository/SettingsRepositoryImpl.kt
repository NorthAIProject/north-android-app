package com.fernandocorreia.khepri.feature.settings.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.AccountApi
import com.fernandocorreia.khepri.core.api.endpoint.SettingsApi
import com.fernandocorreia.khepri.core.api.model.DeleteAccountRequestDto
import com.fernandocorreia.khepri.core.api.model.UpdateDietsRequestDto
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.settings.data.remote.toDiets
import com.fernandocorreia.khepri.feature.settings.data.remote.toPreferences
import com.fernandocorreia.khepri.feature.settings.data.remote.toProfile
import com.fernandocorreia.khepri.feature.settings.data.remote.toRequest
import com.fernandocorreia.khepri.feature.settings.data.remote.toSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.Diet
import com.fernandocorreia.khepri.feature.settings.domain.model.NotificationSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.Preferences
import com.fernandocorreia.khepri.feature.settings.domain.model.Profile
import com.fernandocorreia.khepri.feature.settings.domain.repository.SettingsRepository
import com.fernandocorreia.khepri.feature.settings.domain.repository.UNKNOWN_VALUE
import com.fernandocorreia.khepri.feature.settings.domain.repository.UnknownField
import javax.inject.Inject

/** Live calls only, as iOS `SettingsService`: nothing is stored, so there is nothing to clear at sign-out. */
internal class SettingsRepositoryImpl
@Inject
constructor(private val api: SettingsApi, private val accountApi: AccountApi) : SettingsRepository {
    override suspend fun profile(): Outcome<Profile> = apiCall(map = { it.toProfile() }) { api.getProfile() }

    override suspend fun saveProfile(profile: Profile): Outcome<Profile> {
        val request = profile.toRequest() ?: return unsendable(UnknownField.COACHING_TONE)
        return apiCall(map = { it.toProfile() }) { api.updateProfile(request) }
    }

    override suspend fun preferences(): Outcome<Preferences> =
        apiCall(map = { it.toPreferences() }) { api.getPreferences() }

    override suspend fun savePreferences(preferences: Preferences): Outcome<Preferences> {
        val request = preferences.toRequest() ?: return unsendable(UnknownField.UNITS_SYSTEM)
        return apiCall(map = { it.toPreferences() }) { api.updatePreferences(request) }
    }

    override suspend fun notifications(): Outcome<NotificationSettings> =
        apiCall(map = { it.toSettings() }) { api.getNotificationSettings() }

    override suspend fun saveNotifications(settings: NotificationSettings): Outcome<NotificationSettings> {
        val request = settings.toRequest() ?: return unsendable(UnknownField.STATS_DIGEST_CADENCE)
        return apiCall(map = { it.toSettings() }) { api.updateNotificationSettings(request) }
    }

    override suspend fun diets(): Outcome<List<Diet>> = apiCall(map = { it.toDiets() }) { api.getDiets() }

    override suspend fun saveDiets(ids: List<String>): Outcome<List<Diet>> =
        apiCall(map = { it.toDiets() }) { api.updateDiets(UpdateDietsRequestDto(dietIds = ids)) }

    override suspend fun deleteAccount(confirmEmail: String): Outcome<Unit> = apiCallUnit {
        accountApi.deleteAccount(DeleteAccountRequestDto(confirmEmail = confirmEmail))
    }
}

/** The refusal of a save that would send a value this build does not know. */
internal fun unsendable(field: String): Outcome<Nothing> =
    Outcome.Err(AppError.FieldValidation(UNKNOWN_VALUE, mapOf(field to UNKNOWN_VALUE)))

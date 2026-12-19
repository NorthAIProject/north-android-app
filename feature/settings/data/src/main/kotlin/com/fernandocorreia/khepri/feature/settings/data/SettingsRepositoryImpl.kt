package com.fernandocorreia.khepri.feature.settings.data

import com.fernandocorreia.khepri.core.api.endpoint.AccountApi
import com.fernandocorreia.khepri.core.api.endpoint.SettingsApi
import com.fernandocorreia.khepri.core.api.model.DeleteAccountRequestDto
import com.fernandocorreia.khepri.core.api.model.UpdateDietsRequestDto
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
import javax.inject.Inject

/** Live calls only, as iOS `SettingsService`: nothing is stored, so there is nothing to clear at sign-out. */
internal class SettingsRepositoryImpl
@Inject
constructor(private val api: SettingsApi, private val accountApi: AccountApi) : SettingsRepository {
    override suspend fun profile(): Outcome<Profile> = apiCall(map = { it.toProfile() }) { api.getProfile() }

    override suspend fun saveProfile(profile: Profile): Outcome<Profile> =
        apiCall(map = { it.toProfile() }) { api.updateProfile(profile.toRequest()) }

    override suspend fun preferences(): Outcome<Preferences> =
        apiCall(map = { it.toPreferences() }) { api.getPreferences() }

    override suspend fun savePreferences(preferences: Preferences): Outcome<Preferences> =
        apiCall(map = { it.toPreferences() }) { api.updatePreferences(preferences.toRequest()) }

    override suspend fun notifications(): Outcome<NotificationSettings> =
        apiCall(map = { it.toSettings() }) { api.getNotificationSettings() }

    override suspend fun saveNotifications(settings: NotificationSettings): Outcome<NotificationSettings> =
        apiCall(map = { it.toSettings() }) { api.updateNotificationSettings(settings.toRequest()) }

    override suspend fun diets(): Outcome<List<Diet>> = apiCall(map = { it.toDiets() }) { api.getDiets() }

    override suspend fun saveDiets(ids: List<String>): Outcome<List<Diet>> =
        apiCall(map = { it.toDiets() }) { api.updateDiets(UpdateDietsRequestDto(dietIds = ids)) }

    override suspend fun deleteAccount(confirmEmail: String): Outcome<Unit> = apiCallUnit {
        accountApi.deleteAccount(DeleteAccountRequestDto(confirmEmail = confirmEmail))
    }
}

package com.fernandocorreia.khepri.feature.settings.domain

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.AiKey
import com.fernandocorreia.khepri.feature.settings.domain.model.AiSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.CoachingTone
import com.fernandocorreia.khepri.feature.settings.domain.model.Diet
import com.fernandocorreia.khepri.feature.settings.domain.model.NotificationSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.Preferences
import com.fernandocorreia.khepri.feature.settings.domain.model.Profile
import com.fernandocorreia.khepri.feature.settings.domain.repository.AiProviderRepository
import com.fernandocorreia.khepri.feature.settings.domain.repository.SettingsRepository

val sampleProfile = Profile("ana@example.com", "Ana", "Europe/Lisbon", "en", "", CoachingTone.Direct)

/** Answers [failure] when set, else what it was given. */
class FakeSettingsRepository : SettingsRepository, AiProviderRepository {
    var failure: Outcome.Err? = null
    val calls = mutableListOf<String>()

    private fun <T> answer(call: String, value: T): Outcome<T> {
        calls += call
        return failure ?: Outcome.Ok(value)
    }

    override suspend fun profile() = answer("profile", sampleProfile)

    override suspend fun saveProfile(profile: Profile) = answer("saveProfile", profile)

    override suspend fun preferences(): Outcome<Preferences> = error("not used")

    override suspend fun savePreferences(preferences: Preferences) = answer("savePreferences", preferences)

    override suspend fun notifications(): Outcome<NotificationSettings> = error("not used")

    override suspend fun saveNotifications(settings: NotificationSettings) = answer("saveNotifications", settings)

    override suspend fun diets(): Outcome<List<Diet>> = error("not used")

    override suspend fun saveDiets(ids: List<String>) = answer("saveDiets", ids.map { Diet(it, it, "", true) })

    override suspend fun aiSettings(): Outcome<AiSettings> = error("not used")

    override suspend fun saveAiKey(key: AiKey) = answer("saveAiKey", AiSettings(true, emptyList(), null))

    override suspend fun removeAiKey() = answer("removeAiKey", Unit)

    override suspend fun deleteAccount(confirmEmail: String) = answer("deleteAccount", Unit)
}

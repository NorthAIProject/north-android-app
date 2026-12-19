package com.fernandocorreia.khepri.feature.settings.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.Diet
import com.fernandocorreia.khepri.feature.settings.domain.model.NotificationSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.Preferences
import com.fernandocorreia.khepri.feature.settings.domain.model.Profile

/**
 * Settings, one card per call, as the web page and iOS have them. Every call is live: nothing is stored, and each page
 * loads its card when it opens. A save answers the server's copy.
 */
interface SettingsRepository {
    suspend fun profile(): Outcome<Profile>

    suspend fun saveProfile(profile: Profile): Outcome<Profile>

    suspend fun preferences(): Outcome<Preferences>

    suspend fun savePreferences(preferences: Preferences): Outcome<Preferences>

    suspend fun notifications(): Outcome<NotificationSettings>

    suspend fun saveNotifications(settings: NotificationSettings): Outcome<NotificationSettings>

    suspend fun diets(): Outcome<List<Diet>>

    /** The selected diets become exactly [ids]. */
    suspend fun saveDiets(ids: List<String>): Outcome<List<Diet>>

    /** Erases the account everywhere. [confirmEmail] must be the account's email. */
    suspend fun deleteAccount(confirmEmail: String): Outcome<Unit>
}

package com.fernandocorreia.khepri.feature.settings.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.Diet
import com.fernandocorreia.khepri.feature.settings.domain.model.NotificationSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.Preferences
import com.fernandocorreia.khepri.feature.settings.domain.model.Profile

/**
 * Settings, one card per call, as the web page and iOS have them. Every call is live: nothing is stored, and each page
 * loads its card when it opens. A save answers the server's copy.
 *
 * A card holding a value this build does not know (a tone, units or a digest cadence read as `Unknown`) cannot be sent
 * back as it came: its save sends nothing and answers `AppError.FieldValidation` with [UNKNOWN_VALUE] as the message
 * and as that field's entry (one of [UnknownField]). The page asks for a known value.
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

/** The [com.fernandocorreia.khepri.core.model.AppError.FieldValidation] code of a save holding an `Unknown` value. */
const val UNKNOWN_VALUE: String = "unknown_value"

/** The fields a save holding an `Unknown` value names in its [UNKNOWN_VALUE] refusal. */
object UnknownField {
    const val COACHING_TONE: String = "coachingTone"
    const val UNITS_SYSTEM: String = "unitsSystem"
    const val STATS_DIGEST_CADENCE: String = "statsDigestCadence"
    const val AGENT_KIND: String = "kind"
}

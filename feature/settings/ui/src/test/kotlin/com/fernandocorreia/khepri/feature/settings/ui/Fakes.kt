package com.fernandocorreia.khepri.feature.settings.ui

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.tour.TourFlagStore
import com.fernandocorreia.khepri.feature.settings.domain.model.CoachingTone
import com.fernandocorreia.khepri.feature.settings.domain.model.Diet
import com.fernandocorreia.khepri.feature.settings.domain.model.NotificationSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.Preferences
import com.fernandocorreia.khepri.feature.settings.domain.model.Profile
import com.fernandocorreia.khepri.feature.settings.domain.repository.SettingsRepository

internal val sampleProfile = Profile("ana@example.com", "Ana", "Europe/Lisbon", "en", "", CoachingTone.Direct)

/** Answers [profile] (or [failure]) for reads and echoes saves; counts profile loads. */
internal class FakeSettingsRepository : SettingsRepository {
    var profile: Profile = sampleProfile
    var failure: Outcome.Err? = null
    var profileLoads = 0

    override suspend fun profile(): Outcome<Profile> {
        profileLoads++
        return failure ?: Outcome.Ok(profile)
    }

    override suspend fun saveProfile(profile: Profile): Outcome<Profile> = failure ?: Outcome.Ok(profile)

    override suspend fun preferences(): Outcome<Preferences> = error("not used")

    override suspend fun savePreferences(preferences: Preferences): Outcome<Preferences> = error("not used")

    override suspend fun notifications(): Outcome<NotificationSettings> = error("not used")

    override suspend fun saveNotifications(settings: NotificationSettings): Outcome<NotificationSettings> =
        error("not used")

    override suspend fun diets(): Outcome<List<Diet>> = error("not used")

    override suspend fun saveDiets(ids: List<String>): Outcome<List<Diet>> = error("not used")

    override suspend fun deleteAccount(confirmEmail: String): Outcome<Unit> = error("not used")
}

/** A tour stored as finished, with what was written. */
internal class FakeTourFlags : TourFlagStore {
    val written = mutableListOf<Boolean>()

    override suspend fun finished() = true

    override suspend fun setFinished(value: Boolean) {
        written += value
    }
}

/** Records each call by name; opens nothing. */
internal class RecordingNavigator : Navigator {
    val calls = mutableListOf<String>()

    override fun open(destination: AppDestination) {
        calls += "open"
    }

    override fun open(link: String): Boolean = true.also { calls += "open" }

    override fun push(route: Route) {
        calls += "push"
    }

    override fun pop() {
        calls += "pop"
    }

    override fun close(route: Route) {
        calls += "close"
    }

    override fun popToRoot() {
        calls += "popToRoot"
    }

    override fun select(tab: AppTab) {
        calls += "select"
    }
}

package com.fernandocorreia.khepri.feature.settings.ui

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.tour.TourFlagStore
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceChoice
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceSetting
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceStore
import com.fernandocorreia.khepri.feature.settings.domain.appearance.StoredAppearance
import com.fernandocorreia.khepri.feature.settings.domain.model.AccountSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.AiCurrent
import com.fernandocorreia.khepri.feature.settings.domain.model.AiKey
import com.fernandocorreia.khepri.feature.settings.domain.model.AiSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.CoachingTone
import com.fernandocorreia.khepri.feature.settings.domain.model.Diet
import com.fernandocorreia.khepri.feature.settings.domain.model.NotificationSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.Preferences
import com.fernandocorreia.khepri.feature.settings.domain.model.Profile
import com.fernandocorreia.khepri.feature.settings.domain.model.UnitsSystem
import com.fernandocorreia.khepri.feature.settings.domain.repository.AccountSettingsRepository
import com.fernandocorreia.khepri.feature.settings.domain.repository.AiProviderRepository
import com.fernandocorreia.khepri.feature.settings.domain.repository.ExportRepository
import com.fernandocorreia.khepri.feature.settings.domain.repository.SettingsRepository
import com.fernandocorreia.khepri.feature.settings.domain.repository.UNKNOWN_VALUE
import com.fernandocorreia.khepri.feature.settings.domain.repository.UnknownField
import com.fernandocorreia.khepri.feature.settings.domain.usecase.ExportAccount
import com.fernandocorreia.khepri.feature.settings.ui.ai.previewAi
import com.fernandocorreia.khepri.feature.settings.ui.notifications.previewNotifications
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow

internal val sampleProfile = Profile("ana@example.com", "Ana", "Europe/Lisbon", "en", "", CoachingTone.Direct)

/**
 * Answers [profile], [preferences], [diets], [notifications] and [ai] (or [failure]) for reads. A save answers
 * [saveFailure] or echoes what it was sent, after [gate] when one is set; [sent] records each save. A read of
 * preferences or diets waits for [loadGate] when one is set; [loads] counts those reads.
 */
internal class FakeSettingsRepository : SettingsRepository, AccountSettingsRepository, AiProviderRepository {
    var profile: Profile = sampleProfile
    var preferences: Preferences = samplePreferences
    var diets: List<Diet> = sampleDiets
    var notifications: NotificationSettings = previewNotifications
    var ai: AiSettings = previewAi
    var failure: Outcome.Err? = null
    var saveFailure: Outcome.Err? = null
    var gate: CompletableDeferred<Unit>? = null
    var loadGate: CompletableDeferred<Unit>? = null
    var loads = 0
    var profileLoads = 0
    val sent = mutableListOf<Any>()

    private suspend fun <T> answer(request: Any, stored: () -> T): Outcome<T> {
        sent += request
        gate?.await()
        return saveFailure ?: Outcome.Ok(stored())
    }

    override suspend fun profile(): Outcome<Profile> {
        profileLoads++
        return failure ?: Outcome.Ok(profile)
    }

    override suspend fun saveProfile(profile: Profile): Outcome<Profile> =
        if (profile.coachingTone == CoachingTone.Unknown) {
            Outcome.Err(AppError.FieldValidation(UNKNOWN_VALUE, mapOf(UnknownField.COACHING_TONE to UNKNOWN_VALUE)))
        } else {
            answer(profile) { profile.also { this.profile = it } }
        }

    override suspend fun accountSettings(): Outcome<AccountSettings> =
        failure ?: Outcome.Ok(AccountSettings(profile.locale, appearance = null))

    override suspend fun saveAppearance(setting: AppearanceSetting): Outcome<Unit> = answer(setting) {}

    override suspend fun preferences(): Outcome<Preferences> {
        val answer = failure ?: Outcome.Ok(preferences)
        loads++
        loadGate?.await()
        return answer
    }

    override suspend fun savePreferences(preferences: Preferences): Outcome<Preferences> =
        answer(preferences) { preferences.also { this.preferences = it } }

    override suspend fun notifications(): Outcome<NotificationSettings> {
        loads++
        return failure ?: Outcome.Ok(notifications)
    }

    override suspend fun saveNotifications(settings: NotificationSettings): Outcome<NotificationSettings> =
        answer(settings) { settings.also { notifications = it } }

    override suspend fun diets(): Outcome<List<Diet>> {
        val answer = failure ?: Outcome.Ok(diets)
        loads++
        loadGate?.await()
        return answer
    }

    override suspend fun saveDiets(ids: List<String>): Outcome<List<Diet>> =
        answer(ids) { diets.map { it.copy(selected = it.id in ids) }.also { diets = it } }

    override suspend fun aiSettings(): Outcome<AiSettings> {
        loads++
        return failure ?: Outcome.Ok(ai)
    }

    override suspend fun saveAiKey(key: AiKey): Outcome<AiSettings> =
        answer(key) {
            ai.copy(current = AiCurrent(key.provider, "…" + key.apiKey.takeLast(4), key.model.ifEmpty { null })).also {
                ai = it
            }
        }

    override suspend fun removeAiKey(): Outcome<Unit> = answer("remove-ai") { ai = ai.copy(current = null) }

    override suspend fun deleteAccount(confirmEmail: String): Outcome<Unit> = answer("delete:$confirmEmail") {}
}

internal val samplePreferences =
    Preferences(UnitsSystem.Metric, defaultGoal = "maintain", defaultMacroSplit = "balanced")

internal val sampleDiets =
    listOf(
        Diet("vegetarian", "Vegetarian", "No meat or fish.", selected = false),
        Diet("gluten_free", "Gluten-free", "No wheat, barley or rye.", selected = false),
    )

/** A tour stored as finished, with what was written. */
internal class FakeTourFlags : TourFlagStore {
    val written = mutableListOf<Boolean>()

    override suspend fun finished() = true

    override suspend fun setFinished(value: Boolean) {
        written += value
    }
}

/** Ana's choice, saved through [repository], with everything run at once; [initial] is what the phone had. */
internal fun appearanceChoice(
    repository: AccountSettingsRepository,
    initial: StoredAppearance = StoredAppearance(),
): AppearanceChoice {
    val store =
        object : AppearanceStore {
            override suspend fun read() = initial

            override suspend fun write(stored: StoredAppearance) = Unit
        }
    val signedIn =
        object : SignedInState {
            override val account = MutableStateFlow<String?>("ana")
        }
    val atOnce = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    return AppearanceChoice(store, repository, signedIn, AccountWrites(atOnce), atOnce)
}

/** Answers [outcome] after [gate], when one is set; [destinations] records where each export went. */
internal class FakeExportRepository : ExportRepository {
    var outcome: Outcome<Unit> = Outcome.Ok(Unit)
    var gate: CompletableDeferred<Unit>? = null
    val destinations = mutableListOf<String>()

    override suspend fun export(destination: String): Outcome<Unit> {
        destinations += destination
        gate?.await()
        return outcome
    }
}

internal fun exportAccount(repository: ExportRepository = FakeExportRepository()): ExportAccount =
    ExportAccount(repository, AccountWrites(CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)))

/** Records each call by name; opens nothing. */
internal class RecordingNavigator : Navigator {
    val calls = mutableListOf<String>()

    /** The route of each push and close. */
    val routes = mutableListOf<Route>()

    override fun open(destination: AppDestination) {
        calls += "open"
    }

    override fun open(link: String): Boolean = true.also { calls += "open" }

    override fun push(route: Route) {
        calls += "push"
        routes += route
    }

    override fun pop() {
        calls += "pop"
    }

    override fun close(route: Route) {
        calls += "close"
        routes += route
    }

    override fun popToRoot() {
        calls += "popToRoot"
    }

    override fun select(tab: AppTab) {
        calls += "select"
    }
}

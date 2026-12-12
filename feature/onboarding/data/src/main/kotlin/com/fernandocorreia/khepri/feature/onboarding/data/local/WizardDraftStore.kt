package com.fernandocorreia.khepri.feature.onboarding.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fernandocorreia.khepri.core.common.OnboardingGateway
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.feature.onboarding.domain.model.CoachingStyle
import com.fernandocorreia.khepri.feature.onboarding.domain.model.FocusArea
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardStep
import java.io.IOException
import javax.inject.Provider
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * The wizard's draft per user, on disk so a quit resumes it. Cleared at sign-out, unlike iOS, which keeps it: the phone
 * may pass to someone else. A draft is written only while its account is the one in onboarding, so a save that lands
 * after sign-out or after the wizard finished does not bring it back. Best effort: a full disk loses the draft, never
 * the wizard. Takes a `Provider`: the session holds the cleaner set, so a direct injection is a Hilt cycle.
 */
internal class WizardDraftStore(
    private val dataStore: DataStore<Preferences>,
    private val gateway: Provider<OnboardingGateway>,
) : SignOutCleaner {
    suspend fun read(userId: String): WizardDraft? =
        try {
            dataStore.data.first()[key(userId)]?.let { json.decodeFromString<StoredDraft>(it).toDraft() }
        } catch (expected: IOException) {
            null
        } catch (expected: SerializationException) {
            null
        } catch (expected: IllegalArgumentException) {
            null
        }

    suspend fun write(userId: String, draft: WizardDraft) = bestEffort {
        dataStore.edit {
            if (gateway.get().onboardingProfile()?.userId == userId) {
                it[key(userId)] = json.encodeToString(StoredDraft.serializer(), StoredDraft.of(draft))
            }
        }
    }

    suspend fun clear(userId: String) = bestEffort { dataStore.edit { it.remove(key(userId)) } }

    suspend fun clearAll() = bestEffort { dataStore.edit { it.clear() } }

    private suspend fun bestEffort(step: suspend () -> Unit) {
        try {
            step()
        } catch (expected: IOException) {
            // A full or failing disk: the draft is a convenience.
        }
    }

    override suspend fun afterLogout(reason: SignOutReason) = clearAll()

    private fun key(userId: String) = stringPreferencesKey("wizard.draft.$userId")

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}

/** Names, not ordinals, so a reordered enum still reads an old draft; an unknown name fails the read. */
@Serializable
private data class StoredDraft(
    val step: String,
    val focusAreas: List<String> = emptyList(),
    val coachingStyle: String? = null,
    val customStyle: String = "",
    val goal: String = "",
    val submitted: Boolean = false,
) {
    fun toDraft() =
        WizardDraft(
            step = WizardStep.valueOf(step),
            focusAreas = focusAreas.map(FocusArea::valueOf).distinct(),
            coachingStyle = coachingStyle?.let(CoachingStyle::valueOf),
            customStyle = customStyle,
            goal = goal,
            submitted = submitted,
        )

    companion object {
        fun of(draft: WizardDraft) =
            StoredDraft(
                step = draft.step.name,
                focusAreas = draft.focusAreas.map { it.name },
                coachingStyle = draft.coachingStyle?.name,
                customStyle = draft.customStyle,
                goal = draft.goal,
                submitted = draft.submitted,
            )
    }
}

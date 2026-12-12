package com.fernandocorreia.khepri.feature.onboarding.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.feature.onboarding.domain.model.CoachingStyle
import com.fernandocorreia.khepri.feature.onboarding.domain.model.FocusArea
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardStep
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * The wizard's draft per user, on disk so a quit resumes it. Cleared at sign-out, unlike iOS, which keeps it: the phone
 * may pass to someone else.
 */
internal class WizardDraftStore(private val dataStore: DataStore<Preferences>) : SignOutCleaner {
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

    suspend fun write(userId: String, draft: WizardDraft) {
        dataStore.edit { it[key(userId)] = json.encodeToString(StoredDraft.serializer(), StoredDraft.of(draft)) }
    }

    suspend fun clear(userId: String) {
        dataStore.edit { it.remove(key(userId)) }
    }

    suspend fun clearAll() {
        dataStore.edit { it.clear() }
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
    val focusAreas: List<String>,
    val coachingStyle: String? = null,
    val customStyle: String = "",
    val goal: String = "",
    val submitted: Boolean = false,
) {
    fun toDraft() =
        WizardDraft(
            step = WizardStep.valueOf(step),
            focusAreas = focusAreas.map(FocusArea::valueOf).toSet(),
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

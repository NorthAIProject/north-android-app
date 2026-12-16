package com.fernandocorreia.khepri.feature.onboarding.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.model.AccountProfile
import com.fernandocorreia.khepri.feature.onboarding.data.local.WizardDraftStore
import com.fernandocorreia.khepri.feature.onboarding.domain.model.CoachingStyle
import com.fernandocorreia.khepri.feature.onboarding.domain.model.FocusArea
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardStep
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class WizardDraftStoreTest {
    @TempDir lateinit var dir: File
    private val gateway = OnboardingGatewayFake()

    private val draft =
        WizardDraft(
            step = WizardStep.CoachingStyle,
            focusAreas = listOf(FocusArea.Work, FocusArea.Learning),
            coachingStyle = CoachingStyle.Custom,
            customStyle = "blunt, but ask first",
            goal = "Read twelve books",
            submitted = true,
        )

    private fun TestScope.data(name: String) =
        PreferenceDataStoreFactory.create(scope = backgroundScope) { File(dir, "$name.preferences_pb") }

    private fun TestScope.store(name: String) = WizardDraftStore(data(name)) { gateway }

    @Test
    fun `a draft reads back for its user only, areas in the order picked`() = runTest {
        val store = store("a")
        store.write("u1", draft)
        assertEquals(draft, store.read("u1"))
        assertNull(store.read("u2"))
        store.clear("u1")
        assertNull(store.read("u1"))
    }

    @Test
    fun `sign-out clears every user's draft`() = runTest {
        val store = store("b")
        store.write("u1", draft)
        gateway.profile = AccountProfile("u2", "Bea")
        store.write("u2", WizardDraft())
        store.afterLogout(SignOutReason.Explicit)
        assertNull(store.read("u1"))
        assertNull(store.read("u2"))
    }

    @Test
    fun `a save that lands after sign-out or for another account is not written`() = runTest {
        val store = store("c")
        gateway.profile = null
        store.write("u1", draft)
        assertNull(store.read("u1"))
        gateway.profile = AccountProfile("u2", "Bea")
        store.write("u1", draft)
        assertNull(store.read("u1"))
    }

    @Test
    fun `a draft this build cannot read is no draft`() = runTest {
        val data = data("d")
        val store = WizardDraftStore(data) { gateway }
        val unreadable =
            mapOf(
                "u1" to """{"step":"Paywall","focusAreas":[]}""",
                "u2" to "not json",
                "u3" to """{"step":"Welcome","focusAreas":["Travel"]}""",
                "u4" to """{"step":"Welcome","focusAreas":[],"coachingStyle":"Gentle"}""",
            )
        data.edit { prefs ->
            unreadable.forEach { (user, json) -> prefs[stringPreferencesKey("wizard.draft.$user")] = json }
        }
        unreadable.keys.forEach { assertNull(store.read(it), it) }
    }

    @Test
    fun `an older or newer draft still reads`() = runTest {
        val data = data("e")
        val store = WizardDraftStore(data) { gateway }
        data.edit {
            it[stringPreferencesKey("wizard.draft.u1")] = """{"step":"FocusAreas"}"""
            it[stringPreferencesKey("wizard.draft.u2")] = """{"step":"Health","focusAreas":["Fitness"],"mood":"good"}"""
        }
        assertEquals(WizardDraft(step = WizardStep.FocusAreas), store.read("u1"))
        assertEquals(WizardDraft(step = WizardStep.Health, focusAreas = listOf(FocusArea.Fitness)), store.read("u2"))
    }

    @Test
    fun `a failing disk loses the draft, never the caller`() = runTest {
        val store = WizardDraftStore(FailingDataStore) { gateway }
        store.write("u1", draft)
        store.clear("u1")
        store.afterLogout(SignOutReason.Explicit)
        assertNull(store.read("u1"))
    }

    private object FailingDataStore : DataStore<Preferences> {
        override val data: Flow<Preferences> = flowOf(emptyPreferences())

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            throw IOException("No space left on device")
    }
}

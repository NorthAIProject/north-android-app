package com.fernandocorreia.khepri.feature.onboarding.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.feature.onboarding.data.local.WizardDraftStore
import com.fernandocorreia.khepri.feature.onboarding.domain.model.CoachingStyle
import com.fernandocorreia.khepri.feature.onboarding.domain.model.FocusArea
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardStep
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class WizardDraftStoreTest {
    @TempDir lateinit var dir: File

    private val draft =
        WizardDraft(
            step = WizardStep.CoachingStyle,
            focusAreas = setOf(FocusArea.Learning, FocusArea.Work),
            coachingStyle = CoachingStyle.Custom,
            customStyle = "blunt, but ask first",
            goal = "Read twelve books",
            submitted = true,
        )

    @Test
    fun `a draft reads back for its user only`() = runTest {
        val store =
            WizardDraftStore(
                PreferenceDataStoreFactory.create(scope = backgroundScope) { File(dir, "a.preferences_pb") }
            )
        store.write("u1", draft)
        assertEquals(draft, store.read("u1"))
        assertNull(store.read("u2"))
        store.clear("u1")
        assertNull(store.read("u1"))
    }

    @Test
    fun `sign-out clears every user's draft`() = runTest {
        val store =
            WizardDraftStore(
                PreferenceDataStoreFactory.create(scope = backgroundScope) { File(dir, "b.preferences_pb") }
            )
        store.write("u1", draft)
        store.write("u2", WizardDraft())
        store.afterLogout(SignOutReason.Explicit)
        assertNull(store.read("u1"))
        assertNull(store.read("u2"))
    }

    @Test
    fun `a draft this build cannot read is no draft`() = runTest {
        val data = PreferenceDataStoreFactory.create(scope = backgroundScope) { File(dir, "c.preferences_pb") }
        val store = WizardDraftStore(data)
        data.edit { it[stringPreferencesKey("wizard.draft.u1")] = """{"step":"Paywall","focusAreas":[]}""" }
        data.edit { it[stringPreferencesKey("wizard.draft.u2")] = "not json" }
        assertNull(store.read("u1"))
        assertNull(store.read("u2"))
    }
}

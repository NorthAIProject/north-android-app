package com.fernandocorreia.khepri.feature.settings.domain.language

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.feature.settings.domain.AccountSettingsSync
import com.fernandocorreia.khepri.feature.settings.domain.FakeSettingsRepository
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceChoice
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceStore
import com.fernandocorreia.khepri.feature.settings.domain.appearance.StoredAppearance
import com.fernandocorreia.khepri.feature.settings.domain.sampleProfile
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveLanguage
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveProfile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** iOS `AppLanguageTests`, and when the app follows the account. */
class LanguageChoiceTest {
    private val repository = FakeSettingsRepository()
    private val switch = FakeLanguageSwitch()
    private val language = LanguageChoice(switch)
    private val signedInAs = MutableStateFlow<String?>(null)
    private val offline = Outcome.Err(AppError.Network(interrupted = false))

    private val bus = FakeDataChangeBus()

    private fun TestScope.save(): SaveLanguage {
        val writes = AccountWrites(backgroundScope)
        return SaveLanguage(SaveProfile(repository, bus, writes), language, bus, writes)
    }

    private fun TestScope.startSync() {
        val signedIn =
            object : SignedInState {
                override val account = signedInAs
            }
        val store =
            object : AppearanceStore {
                override suspend fun read() = StoredAppearance()

                override suspend fun write(stored: StoredAppearance) = Unit
            }
        val appearance = AppearanceChoice(store, repository, signedIn, AccountWrites(backgroundScope), backgroundScope)
        AccountSettingsSync(repository, appearance, language, signedIn, backgroundScope, backgroundScope)
        runCurrent()
    }

    @Test
    fun `reads the four languages an account can have, and no other`() {
        AccountLanguage.entries.forEach { assertEquals(it, AccountLanguage.of(it.tag)) }
        listOf("fr", "pt", "EN", "").forEach { assertNull(AccountLanguage.of(it)) }
    }

    @Test
    fun `a saved language shows, one the app does not ship is ignored`() = runTest {
        val save = save()
        save(sampleProfile.copy(locale = "pt-PT"))
        save(sampleProfile.copy(locale = "fr"))
        assertEquals(listOf(AccountLanguage.PortuguesePortugal), switch.shown)
    }

    @Test
    fun `every screen reloads what the server wrote in the old language, once the account holds the new one`() =
        runTest {
            save()(sampleProfile.copy(locale = "es"))
            assertEquals(DataScope.entries.toSet(), bus.emitted.toSet())
            bus.emitted.clear()
            repository.failure = offline
            save()(sampleProfile.copy(locale = "pt-PT"))
            assertEquals(emptyList<DataScope>(), bus.emitted)
        }

    @Test
    fun `a refused save leaves the app as it was`() = runTest {
        repository.failure = offline
        assertEquals(offline, save()(sampleProfile.copy(locale = "es")))
        assertEquals(emptyList<AccountLanguage>(), switch.shown)
    }

    @Test
    fun `each sign-in shows the account's language, with one read for it and the appearance`() = runTest {
        repository.accountLocale = "es"
        startSync()
        assertEquals(emptyList<AccountLanguage>(), switch.shown)
        signedInAs.value = "ana"
        runCurrent()
        assertEquals(listOf(AccountLanguage.Spanish), switch.shown)
        assertEquals(listOf("accountSettings"), repository.calls)
    }

    @Test
    fun `an account that cannot be reached leaves the app as it was`() = runTest {
        repository.accountLocale = "es"
        repository.failure = offline
        startSync()
        signedInAs.value = "ana"
        runCurrent()
        assertEquals(emptyList<AccountLanguage>(), switch.shown)
    }

    @Test
    fun `a language saved while the account is read is not undone by its older one`() = runTest {
        val gate = CompletableDeferred<Unit>()
        repository.loadGate = gate
        startSync()
        signedInAs.value = "ana"
        runCurrent()
        save()(sampleProfile.copy(locale = "es"))
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf(AccountLanguage.Spanish), switch.shown)
    }

    @Test
    fun `a language saved while the account's older one is being shown comes last`() = runTest {
        val gate = CompletableDeferred<Unit>()
        switch.gate = gate
        backgroundScope.launch { language.adopt("en", language.mark()) }
        runCurrent()
        switch.gate = null
        backgroundScope.launch { language.saved("es") }
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf(AccountLanguage.English, AccountLanguage.Spanish), switch.shown)
    }
}

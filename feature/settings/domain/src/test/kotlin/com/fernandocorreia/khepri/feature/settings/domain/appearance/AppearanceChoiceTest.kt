package com.fernandocorreia.khepri.feature.settings.domain.appearance

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.AccountSettingsSync
import com.fernandocorreia.khepri.feature.settings.domain.FakeSettingsRepository
import com.fernandocorreia.khepri.feature.settings.domain.language.FakeLanguageSwitch
import com.fernandocorreia.khepri.feature.settings.domain.language.LanguageChoice
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** iOS `AppearanceSettingTests` and `AppModelAppearanceTests`, and what only this phone keeps. */
class AppearanceChoiceTest {
    private val repository = FakeSettingsRepository()
    private val store = FakeAppearanceStore()
    private val account = MutableStateFlow<String?>(null)
    private val accountWork = SupervisorJob()
    private val offline = Outcome.Err(AppError.Network(interrupted = false))

    private fun TestScope.build(): AppearanceChoice {
        val work = CoroutineScope(accountWork + StandardTestDispatcher(testScheduler))
        val signedIn =
            object : SignedInState {
                override val account = this@AppearanceChoiceTest.account
            }
        val choice = AppearanceChoice(store, repository, signedIn, AccountWrites(work), backgroundScope)
        AccountSettingsSync(repository, choice, LanguageChoice(FakeLanguageSwitch()), signedIn, work, backgroundScope)
        runCurrent()
        return choice
    }

    private fun TestScope.signIn(id: String?) {
        accountWork.cancelChildren()
        account.value = id
        runCurrent()
    }

    @Test
    fun `reads each value the profile stores, and anything else follows the phone`() {
        assertEquals(AppearanceSetting.System, AppearanceSetting.of("system"))
        assertEquals(AppearanceSetting.Light, AppearanceSetting.of("light"))
        assertEquals(AppearanceSetting.Dark, AppearanceSetting.of("dark"))
        listOf(null, "sepia", "Dark", "").forEach { assertEquals(AppearanceSetting.System, AppearanceSetting.of(it)) }
    }

    @Test
    fun `unknown until this phone's copy is read, then what was stored`() = runTest {
        store.stored = StoredAppearance(AppearanceSetting.Dark)
        store.gate = CompletableDeferred()
        val choice = build()
        assertNull(choice.stored.value)
        store.gate?.complete(Unit)
        runCurrent()
        assertEquals(AppearanceSetting.Dark, choice.stored.value?.setting)
    }

    @Test
    fun `signed out, a choice stays on this phone`() = runTest {
        val choice = build()
        assertEquals(Outcome.Ok(Unit), choice.choose(AppearanceSetting.Dark))
        runCurrent()
        assertEquals(StoredAppearance(AppearanceSetting.Dark), store.stored)
        assertEquals(emptyList<AppearanceSetting>(), repository.appearances)
    }

    @Test
    fun `signed in, a choice is saved to the account`() = runTest {
        val choice = build()
        signIn("ana")
        assertEquals(Outcome.Ok(Unit), choice.choose(AppearanceSetting.Light))
        runCurrent()
        assertEquals(listOf(AppearanceSetting.Light), repository.appearances)
        assertEquals(StoredAppearance(AppearanceSetting.Light), store.stored)
    }

    @Test
    fun `the account's choice replaces this phone's`() = runTest {
        store.stored = StoredAppearance(AppearanceSetting.Light)
        repository.accountAppearance = AppearanceSetting.Dark
        val choice = build()
        signIn("ana")
        assertEquals(StoredAppearance(AppearanceSetting.Dark), choice.stored.value)
        assertEquals(StoredAppearance(AppearanceSetting.Dark), store.stored)
        assertEquals(emptyList<AppearanceSetting>(), repository.appearances)
    }

    @Test
    fun `an account that never chose, or cannot be reached, keeps this phone's choice`() = runTest {
        store.stored = StoredAppearance(AppearanceSetting.Dark)
        val choice = build()
        signIn("ana")
        assertEquals(AppearanceSetting.Dark, choice.stored.value?.setting)
        repository.failure = offline
        repository.accountAppearance = AppearanceSetting.Light
        signIn(null)
        signIn("ana")
        assertEquals(AppearanceSetting.Dark, choice.stored.value?.setting)
    }

    @Test
    fun `a choice that failed to save says why, and is sent the next time its account signs in`() = runTest {
        val choice = build()
        signIn("ana")
        repository.failure = offline
        assertEquals(offline, choice.choose(AppearanceSetting.Dark))
        runCurrent()
        assertEquals(StoredAppearance(AppearanceSetting.Dark, unsentFor = "ana"), store.stored)
        repository.failure = null
        repository.accountAppearance = AppearanceSetting.Light
        signIn(null)
        signIn("ana")
        assertEquals(listOf(AppearanceSetting.Dark), repository.appearances)
        assertEquals(StoredAppearance(AppearanceSetting.Dark), store.stored)
    }

    @Test
    fun `an unsent choice never reaches another account`() = runTest {
        store.stored = StoredAppearance(AppearanceSetting.Dark, unsentFor = "ana")
        repository.accountAppearance = AppearanceSetting.Light
        val choice = build()
        signIn("rui")
        assertEquals(emptyList<AppearanceSetting>(), repository.appearances)
        assertEquals(StoredAppearance(AppearanceSetting.Light), choice.stored.value)
    }

    @Test
    fun `a sign-out in the middle of a save leaves the choice to be sent later`() = runTest {
        val choice = build()
        signIn("ana")
        repository.saveGate = CompletableDeferred()
        val save = async { choice.choose(AppearanceSetting.Dark) }
        runCurrent()
        signIn(null)
        assertEquals(Outcome.Err(AppError.SignedOut), save.await())
        assertEquals(StoredAppearance(AppearanceSetting.Dark, unsentFor = "ana"), store.stored)
    }

    @Test
    fun `an unsent choice waits out another account that never chose`() = runTest {
        store.stored = StoredAppearance(AppearanceSetting.Dark, unsentFor = "ana")
        val choice = build()
        signIn("rui")
        assertEquals(StoredAppearance(AppearanceSetting.Dark, unsentFor = "ana"), choice.stored.value)
        signIn(null)
        signIn("ana")
        assertEquals(listOf(AppearanceSetting.Dark), repository.appearances)
        assertEquals(StoredAppearance(AppearanceSetting.Dark), store.stored)
    }

    @Test
    fun `quick choices leave the last one on the account`() = runTest {
        val choice = build()
        signIn("ana")
        val gate = CompletableDeferred<Unit>()
        repository.saveGate = gate
        val first = async { choice.choose(AppearanceSetting.Dark) }
        runCurrent()
        val second = async { choice.choose(AppearanceSetting.Light) }
        runCurrent()
        gate.complete(Unit)
        assertEquals(listOf(Outcome.Ok(Unit), Outcome.Ok(Unit)), listOf(first.await(), second.await()))
        runCurrent()
        assertEquals(listOf(AppearanceSetting.Dark, AppearanceSetting.Light), repository.appearances)
        assertEquals(StoredAppearance(AppearanceSetting.Light), store.stored)
    }

    @Test
    fun `of two quick choices that both fail, only the last says so`() = runTest {
        val choice = build()
        signIn("ana")
        val gate = CompletableDeferred<Unit>()
        repository.saveGate = gate
        repository.failure = offline
        val first = async { choice.choose(AppearanceSetting.Dark) }
        runCurrent()
        val second = async { choice.choose(AppearanceSetting.Light) }
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        assertEquals(Outcome.Ok(Unit), first.await())
        assertEquals(offline, second.await())
        repository.failure = null
        choice.choose(AppearanceSetting.Dark)
        assertEquals(AppearanceSetting.Dark, repository.appearances.last())
    }

    @Test
    fun `a choice made while the profile loads wins over the account's older one`() = runTest {
        repository.accountAppearance = AppearanceSetting.Light
        val gate = CompletableDeferred<Unit>()
        repository.loadGate = gate
        val choice = build()
        signIn("ana")
        choice.choose(AppearanceSetting.Dark)
        runCurrent()
        assertFalse(gate.isCompleted)
        gate.complete(Unit)
        runCurrent()
        assertEquals(StoredAppearance(AppearanceSetting.Dark), choice.stored.value)
        assertEquals(listOf(AppearanceSetting.Dark), repository.appearances)
    }
}

/** [read] waits for [gate] when one is set. */
private class FakeAppearanceStore : AppearanceStore {
    var stored = StoredAppearance()
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun read(): StoredAppearance {
        gate?.await()
        return stored
    }

    override suspend fun write(stored: StoredAppearance) {
        this.stored = stored
    }
}

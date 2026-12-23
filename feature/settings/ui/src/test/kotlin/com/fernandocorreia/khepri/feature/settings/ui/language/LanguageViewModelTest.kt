package com.fernandocorreia.khepri.feature.settings.ui.language

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.settings.domain.language.AccountLanguage
import com.fernandocorreia.khepri.feature.settings.domain.language.LanguageChoice
import com.fernandocorreia.khepri.feature.settings.domain.language.LanguageSwitch
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadProfile
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveLanguage
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveProfile
import com.fernandocorreia.khepri.feature.settings.ui.FakeSettingsRepository
import com.fernandocorreia.khepri.feature.settings.ui.sampleProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class LanguageViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeSettingsRepository()
    private val bus = FakeDataChangeBus()
    private val watching = CoroutineScope(SupervisorJob())
    private val shown = mutableListOf<AccountLanguage>()

    private fun model(saved: SavedStateHandle = SavedStateHandle()): LanguageViewModel {
        val writes = immediateAccountWrites()
        val switch =
            object : LanguageSwitch {
                override suspend fun show(language: AccountLanguage) {
                    shown += language
                }
            }
        val save = SaveLanguage(SaveProfile(repository, bus, writes), LanguageChoice(switch), bus, writes)
        val model = LanguageViewModel(LoadProfile(repository), save, saved, bus)
        watching.launch(main.dispatcher) { model.state.collect {} }
        settle()
        return model
    }

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    @AfterEach fun stop() = watching.cancel()

    @Test
    fun `a pick waits for Save, then the account holds it and the app shows it`() {
        val model = model()
        model.onEvent(LanguageEvent.Pick(AccountLanguage.Spanish))
        settle()
        assertTrue(model.state.value.hasChanges)
        assertEquals(emptyList<Any>(), repository.sent)
        model.onEvent(LanguageEvent.Save)
        settle()
        assertEquals(listOf<Any>(sampleProfile.copy(locale = "es")), repository.sent)
        assertEquals(listOf(AccountLanguage.Spanish), shown)
        assertEquals(DataScope.entries.toSet(), bus.emitted.toSet())
        assertFalse(model.state.value.hasChanges)
    }

    @Test
    fun `a refused save keeps the pick, says why and leaves the app's language alone`() {
        val refused = AppError.Server(status = 500, message = "Try later.", code = null)
        repository.saveFailure = Outcome.Err(refused)
        val model = model()
        model.onEvent(LanguageEvent.Pick(AccountLanguage.PortugueseBrazil))
        model.onEvent(LanguageEvent.Save)
        settle()
        assertEquals("pt-BR", model.state.value.value?.locale)
        assertEquals(refused, model.state.value.error)
        assertEquals(emptyList<AccountLanguage>(), shown)
    }

    @Test
    fun `an unsaved pick survives process death, and a saved one does not come back`() {
        val saved = SavedStateHandle()
        model(saved).onEvent(LanguageEvent.Pick(AccountLanguage.Spanish))
        val restored = model(saved)
        assertEquals("es", restored.state.value.value?.locale)
        restored.onEvent(LanguageEvent.Save)
        settle()
        repository.profile = sampleProfile.copy(locale = "en")
        assertEquals("en", model(saved).state.value.value?.locale)
    }
}

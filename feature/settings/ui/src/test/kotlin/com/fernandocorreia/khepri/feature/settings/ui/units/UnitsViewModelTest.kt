package com.fernandocorreia.khepri.feature.settings.ui.units

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.settings.domain.model.UnitsSystem
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadPreferences
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SavePreferences
import com.fernandocorreia.khepri.feature.settings.ui.FakeSettingsRepository
import com.fernandocorreia.khepri.feature.settings.ui.samplePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class UnitsViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeSettingsRepository()
    private val bus = FakeDataChangeBus()
    private val watching = CoroutineScope(SupervisorJob())

    private val model by lazy {
        val writes = immediateAccountWrites()
        UnitsViewModel(LoadPreferences(repository), SavePreferences(repository, bus, writes), writes, bus).also { model
            ->
            watching.launch(main.dispatcher) { model.state.collect {} }
        }
    }

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    @AfterEach fun stop() = watching.cancel()

    @Test
    fun `picking units saves them with the rest of the card as it came`() {
        model
        settle()
        model.onEvent(UnitsEvent.Pick(UnitsSystem.Imperial))
        settle()
        assertEquals(listOf<Any>(samplePreferences.copy(units = UnitsSystem.Imperial)), repository.sent)
        assertEquals(UnitsSystem.Imperial, model.state.value.value?.units)
        assertEquals(listOf(DataScope.Profile), bus.emitted)
    }

    @Test
    fun `units this build does not know show neither, and picking one saves it`() {
        repository.preferences = samplePreferences.copy(units = UnitsSystem.Unknown)
        model
        settle()
        assertEquals(UnitsSystem.Unknown, model.state.value.value?.units)
        model.onEvent(UnitsEvent.Pick(UnitsSystem.Metric))
        settle()
        assertEquals(UnitsSystem.Metric, repository.preferences.units)
    }

    @Test
    fun `picking what is already picked sends nothing`() {
        model
        settle()
        model.onEvent(UnitsEvent.Pick(UnitsSystem.Metric))
        settle()
        assertEquals(emptyList<Any>(), repository.sent)
    }

    @Test
    fun `refused units go back to what the server has and say why`() {
        model
        settle()
        val refused = AppError.Server(status = 500, message = "Try later.", code = null)
        repository.saveFailure = Outcome.Err(refused)
        model.onEvent(UnitsEvent.Pick(UnitsSystem.Imperial))
        settle()
        assertEquals(UnitsSystem.Metric, model.state.value.value?.units)
        assertEquals(refused, model.state.value.error)
    }
}

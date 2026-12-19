package com.fernandocorreia.khepri.feature.settings.ui.diets

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadDiets
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveDiets
import com.fernandocorreia.khepri.feature.settings.ui.FakeSettingsRepository
import com.fernandocorreia.khepri.feature.settings.ui.sampleDiets
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class DietsViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeSettingsRepository()
    private val bus = FakeDataChangeBus()
    private val watching = CoroutineScope(SupervisorJob())

    private val model by lazy {
        val writes = immediateAccountWrites()
        DietsViewModel(LoadDiets(repository), SaveDiets(repository, bus, writes), writes, bus).also { model ->
            watching.launch(main.dispatcher) { model.state.collect {} }
        }
    }

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun selected() = model.state.value.value.orEmpty().filter { it.selected }.map { it.id }

    @AfterEach fun stop() = watching.cancel()

    @Test
    fun `a switch shows at once and saves every diet switched on`() {
        model
        settle()
        model.onEvent(DietsEvent.Toggle("vegetarian", on = true))
        settle()
        assertEquals(listOf("vegetarian"), selected())
        settle()
        assertEquals(listOf<Any>(listOf("vegetarian")), repository.sent)
        assertFalse(model.state.value.hasChanges)
        assertEquals(listOf(DataScope.Nutrition), bus.emitted)
    }

    @Test
    fun `two quick switches are both sent, the second after the first`() {
        model
        settle()
        val gate = CompletableDeferred<Unit>()
        repository.gate = gate
        model.onEvent(DietsEvent.Toggle("vegetarian", on = true))
        settle()
        model.onEvent(DietsEvent.Toggle("gluten_free", on = true))
        settle()
        assertEquals(listOf<Any>(listOf("vegetarian")), repository.sent)
        assertEquals(listOf("vegetarian", "gluten_free"), selected())
        gate.complete(Unit)
        settle()
        assertEquals(listOf<Any>(listOf("vegetarian"), listOf("vegetarian", "gluten_free")), repository.sent)
        assertEquals(listOf("vegetarian", "gluten_free"), selected())
        assertFalse(model.state.value.hasChanges)
    }

    @Test
    fun `a refused switch goes back and says why`() {
        model
        settle()
        val refused = AppError.Server(status = 500, message = "Try later.", code = null)
        repository.saveFailure = Outcome.Err(refused)
        model.onEvent(DietsEvent.Toggle("vegetarian", on = true))
        settle()
        assertEquals(sampleDiets, model.state.value.value)
        assertEquals(refused, model.state.value.error)
    }

    @Test
    fun `a page opened again while an earlier save is still sending shows it once it lands`() {
        model
        settle()
        val gate = CompletableDeferred<Unit>()
        repository.gate = gate
        model.onEvent(DietsEvent.Toggle("vegetarian", true))
        settle()
        val writes = immediateAccountWrites()
        val again = DietsViewModel(LoadDiets(repository), SaveDiets(repository, bus, writes), writes, bus)
        watching.launch(main.dispatcher) { again.state.collect {} }
        settle()
        assertEquals(emptyList<String>(), again.state.value.value.orEmpty().filter { it.selected }.map { it.id })
        gate.complete(Unit)
        settle()
        assertEquals(listOf("vegetarian"), again.state.value.value.orEmpty().filter { it.selected }.map { it.id })
    }
}

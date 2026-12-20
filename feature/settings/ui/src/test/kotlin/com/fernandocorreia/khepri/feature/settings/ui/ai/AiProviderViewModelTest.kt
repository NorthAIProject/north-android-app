package com.fernandocorreia.khepri.feature.settings.ui.ai

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadAiSettings
import com.fernandocorreia.khepri.feature.settings.domain.usecase.RemoveAiKey
import com.fernandocorreia.khepri.feature.settings.ui.FakeSettingsRepository
import com.fernandocorreia.khepri.feature.settings.ui.RecordingNavigator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class AiProviderViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension()

    private val repository = FakeSettingsRepository()
    private val navigator = RecordingNavigator()
    private val bus = FakeDataChangeBus()
    private val watching = CoroutineScope(SupervisorJob())

    private fun build() =
        AiProviderViewModel(
                LoadAiSettings(repository),
                RemoveAiKey(repository, bus, immediateAccountWrites()),
                navigator,
                bus,
            )
            .also { model -> watching.launch(main.dispatcher) { model.state.collect {} } }

    @AfterEach fun stop() = watching.cancel()

    @Test
    fun `the page shows the key in use, and Change Key opens the key sheet`() {
        val model = build()
        assertEquals(previewAi, model.state.value.value)
        model.onEvent(AiProviderEvent.EditKey)
        assertEquals(listOf(Sheet.AiKey), navigator.routes)
    }

    @Test
    fun `Use Khepri's Providers removes the key and the page shows Khepri's providers`() {
        val model = build()
        model.onEvent(AiProviderEvent.UseKhepris)
        assertEquals(listOf<Any>("remove-ai"), repository.sent)
        assertNull(model.state.value.value?.current)
        assertEquals(listOf(DataScope.Profile), bus.emitted)
    }

    @Test
    fun `a refused removal keeps the key on the page with the reason`() {
        val model = build()
        val refused = AppError.Server(503, "Your AI provider could not be removed.", null)
        repository.saveFailure = Outcome.Err(refused)
        model.onEvent(AiProviderEvent.UseKhepris)
        assertEquals(previewAi.current, model.state.value.value?.current)
        assertEquals(refused, model.state.value.error)
    }

    @Test
    fun `a key saved from the sheet shows when its change lands`() {
        val model = build()
        repository.ai = previewAi.copy(current = previewAi.current?.copy(keyHint = "…abcd", supportsTools = null))
        bus.changed(DataScope.Profile)
        assertEquals("…abcd", model.state.value.value?.current?.keyHint)
    }
}

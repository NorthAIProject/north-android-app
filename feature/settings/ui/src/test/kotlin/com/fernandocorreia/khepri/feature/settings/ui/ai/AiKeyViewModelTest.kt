package com.fernandocorreia.khepri.feature.settings.ui.ai

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.settings.domain.model.AiKey
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadAiSettings
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveAiKey
import com.fernandocorreia.khepri.feature.settings.ui.FakeSettingsRepository
import com.fernandocorreia.khepri.feature.settings.ui.RecordingNavigator
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class AiKeyViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension()

    private val repository = FakeSettingsRepository()
    private val navigator = RecordingNavigator()
    private val bus = FakeDataChangeBus()
    private val watching = CoroutineScope(SupervisorJob())

    private fun build() =
        AiKeyViewModel(LoadAiSettings(repository), SaveAiKey(repository, bus, immediateAccountWrites()), navigator)
            .also { model -> watching.launch(main.dispatcher) { model.state.collect {} } }

    @AfterEach fun stop() = watching.cancel()

    private fun AiKeyViewModel.typeKey(key: String = "key-under-test") = onEvent(AiKeyEvent.KeyTyped(key))

    @Test
    fun `the sheet opens on the provider and model in use, or the first provider`() {
        assertEquals("openrouter", build().state.value.provider)
        assertEquals("openai/gpt-4o-mini", build().state.value.model)
        repository.ai = previewAi.copy(current = null)
        val fresh = build().state.value
        assertEquals("openrouter", fresh.provider)
        assertEquals("", fresh.model)
    }

    @Test
    fun `Save waits for a key, and for a base URL where the provider needs its own gateway`() {
        val model = build()
        assertFalse(model.state.value.canSave)
        model.typeKey()
        assertTrue(model.state.value.canSave)
        model.onEvent(AiKeyEvent.Pick("hermes"))
        assertFalse(model.state.value.canSave)
        model.onEvent(AiKeyEvent.BaseUrlTyped("https://gateway.example.com/v1"))
        assertTrue(model.state.value.canSave)
        model.onEvent(AiKeyEvent.Pick("nobody"))
        assertFalse(model.state.value.canSave)
    }

    @Test
    fun `a saved key closes the sheet and tells the page, and a base URL goes only to a gateway`() {
        val model = build()
        model.onEvent(AiKeyEvent.BaseUrlTyped("https://ignored.example.com"))
        model.typeKey()
        model.onEvent(AiKeyEvent.ModelTyped(""))
        model.onEvent(AiKeyEvent.Save)
        val sent = repository.sent.single() as AiKey
        assertEquals(
            listOf("openrouter", "key-under-test", "", ""),
            listOf(sent.provider, sent.apiKey, sent.model, sent.baseUrl),
        )
        assertEquals(listOf(Sheet.AiKey), navigator.routes)
        assertEquals(listOf(DataScope.Profile), bus.emitted)
    }

    @Test
    fun `a refused key keeps the sheet and the form, and says why`() {
        val model = build()
        val refused = AppError.FieldValidation("Check the form", mapOf("api_key" to "That key is too long."))
        repository.saveFailure = Outcome.Err(refused)
        model.typeKey()
        model.onEvent(AiKeyEvent.Save)
        assertEquals(refused, model.state.value.error)
        assertFalse(model.state.value.saving)
        assertEquals("key-under-test", model.state.value.apiKey)
        assertEquals(emptyList<Any>(), navigator.routes)
    }

    @Test
    fun `another provider starts without the model in use, and the one in use brings it back`() {
        val model = build()
        model.onEvent(AiKeyEvent.Pick("hermes"))
        assertEquals("", model.state.value.model)
        model.onEvent(AiKeyEvent.Pick("openrouter"))
        assertEquals("openai/gpt-4o-mini", model.state.value.model)
    }

    @Test
    fun `a key of spaces keeps Save off`() {
        val model = build()
        model.typeKey("   ")
        assertFalse(model.state.value.canSave)
    }

    @Test
    fun `while it saves, the provider, Cancel and a second Save do nothing`() {
        val model = build()
        val gate = CompletableDeferred<Unit>()
        repository.gate = gate
        model.typeKey()
        model.onEvent(AiKeyEvent.Save)
        assertTrue(model.state.value.saving)
        model.onEvent(AiKeyEvent.Pick("hermes"))
        model.onEvent(AiKeyEvent.Cancel)
        model.onEvent(AiKeyEvent.Save)
        assertEquals("openrouter", model.state.value.provider)
        assertEquals(emptyList<Any>(), navigator.routes)
        gate.complete(Unit)
        assertEquals(1, repository.sent.size)
        assertEquals(listOf(Sheet.AiKey), navigator.routes)
    }

    @Test
    fun `a refusal names the field the server names`() {
        val model = build()
        repository.saveFailure =
            Outcome.Err(AppError.FieldValidation(COULD_NOT_SAVE, mapOf("api_key" to "The provider refused this key.")))
        model.typeKey()
        model.onEvent(AiKeyEvent.Save)
        assertEquals("The provider refused this key.", model.state.value.fieldError("api_key"))
        assertEquals(null, model.state.value.fieldError("base_url"))
    }

    @Test
    fun `the key never shows in the state's or an event's text`() {
        val model = build()
        model.typeKey()
        assertFalse(model.state.value.toString().contains("key-under-test"))
        assertFalse(AiKeyEvent.KeyTyped("key-under-test").toString().contains("key-under-test"))
    }

    @Test
    fun `a failed load offers Try Again, and Cancel closes the sheet`() {
        repository.failure = Outcome.Err(AppError.Network(interrupted = false))
        val model = build()
        assertTrue(model.state.value.canRetry)
        repository.failure = null
        model.onEvent(AiKeyEvent.Retry)
        assertEquals(previewAi, model.state.value.settings)
        model.onEvent(AiKeyEvent.Cancel)
        assertEquals(listOf(Sheet.AiKey), navigator.routes)
    }

    private companion object {
        const val COULD_NOT_SAVE = "That provider could not be saved."
    }
}

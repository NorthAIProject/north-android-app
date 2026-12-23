package com.fernandocorreia.khepri.feature.auth.ui.sharing

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.feature.auth.domain.model.AiConsent
import com.fernandocorreia.khepri.feature.auth.domain.model.ConsentChoice
import com.fernandocorreia.khepri.feature.auth.domain.repository.AiConsentRepository
import com.fernandocorreia.khepri.feature.auth.domain.usecase.DecideAiConsent
import com.fernandocorreia.khepri.feature.auth.domain.usecase.LoadAiConsent
import com.fernandocorreia.khepri.feature.auth.domain.usecase.ObserveAiConsent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class AiDataSharingViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension()

    private class FakeConsent : AiConsentRepository {
        val flow = MutableStateFlow(AiConsent.Unknown)
        override val consent: StateFlow<AiConsent> = flow
        val decisions = mutableListOf<Boolean>()
        var loads = 0
        var loadResult: Outcome<Unit> = Outcome.Ok(Unit)
        var decideResult: Outcome<Unit> = Outcome.Ok(Unit)
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun load(): Outcome<Unit> {
            loads++
            if (loadResult is Outcome.Ok) flow.value = AiConsent(ConsentChoice.Allowed, listOf("Anthropic"))
            return loadResult
        }

        override suspend fun decide(allow: Boolean): Outcome<Unit> {
            decisions += allow
            gate?.await()
            if (decideResult is Outcome.Ok) {
                flow.value = flow.value.copy(choice = if (allow) ConsentChoice.Allowed else ConsentChoice.Declined)
            }
            return decideResult
        }

        override fun reset() = Unit
    }

    private val repository = FakeConsent()
    private val watching = CoroutineScope(SupervisorJob())
    private val model by lazy {
        AiDataSharingViewModel(ObserveAiConsent(repository), LoadAiConsent(repository), DecideAiConsent(repository))
            .also { model -> watching.launch(main.dispatcher) { model.state.collect {} } }
    }

    @AfterEach fun stop() = watching.cancel()

    @Test
    fun `opening loads the answer and shows the switch on for an account that allowed it`() {
        model
        assertEquals(1, repository.loads)
        assertTrue(model.state.value.allowed)
        assertTrue(model.state.value.canAnswer)
        assertEquals(listOf("Anthropic"), model.state.value.recipients)
    }

    @Test
    fun `turning it off decides through the repository, and the switch waits while it saves`() {
        model
        val gate = CompletableDeferred<Unit>()
        repository.gate = gate
        model.onEvent(AiDataSharingEvent.Allow(false))
        assertFalse(model.state.value.canAnswer)
        model.onEvent(AiDataSharingEvent.Allow(true))
        gate.complete(Unit)
        assertEquals(listOf(false), repository.decisions)
        assertFalse(model.state.value.allowed)
        assertTrue(model.state.value.canAnswer)
    }

    @Test
    fun `a refused answer keeps the switch where it was and says why in the footer's place`() {
        model
        val refused = AppError.Server(status = 500, message = "Try later.", code = null)
        repository.decideResult = Outcome.Err(refused)
        model.onEvent(AiDataSharingEvent.Allow(false))
        assertTrue(model.state.value.allowed)
        assertEquals(refused, model.state.value.error)
    }

    @Test
    fun `a refresh that fails once the answer is known keeps the footer`() {
        model
        repository.loadResult = Outcome.Err(AppError.Network(interrupted = false))
        model.onEvent(AiDataSharingEvent.Retry)
        assertEquals(2, repository.loads)
        assertNull(model.state.value.error)
        assertTrue(model.state.value.allowed)
    }

    @Test
    fun `an answer that never loaded keeps the switch off limits, and Try Again loads it`() {
        repository.loadResult = Outcome.Err(AppError.Network(interrupted = false))
        model
        assertFalse(model.state.value.canAnswer)
        assertTrue(model.state.value.canRetry)
        model.onEvent(AiDataSharingEvent.Allow(true))
        assertEquals(emptyList<Boolean>(), repository.decisions)
        repository.loadResult = Outcome.Ok(Unit)
        model.onEvent(AiDataSharingEvent.Retry)
        assertEquals(2, repository.loads)
        assertTrue(model.state.value.canAnswer)
        assertFalse(model.state.value.canRetry)
    }
}

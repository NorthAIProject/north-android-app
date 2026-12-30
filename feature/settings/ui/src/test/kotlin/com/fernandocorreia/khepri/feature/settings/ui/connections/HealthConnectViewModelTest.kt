package com.fernandocorreia.khepri.feature.settings.ui.connections

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.HealthAvailability
import com.fernandocorreia.khepri.core.common.HealthLink
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class HealthConnectViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension()

    private val now = Instant.parse("2026-12-20T10:00:00Z")
    private val health = FakeHealthConnection(now)
    private val watching = CoroutineScope(SupervisorJob())
    private val saved = SavedStateHandle()
    private val asked = mutableListOf<Set<String>>()

    private fun page() =
        HealthConnectViewModel(health, Clock.fixed(now, ZoneOffset.UTC), saved).also { model ->
            watching.launch(main.dispatcher) { model.state.collect {} }
            watching.launch(main.dispatcher) { model.effects.collect { asked += it } }
            model.onEvent(HealthConnectEvent.Resumed)
        }

    private val HealthConnectViewModel.now
        get() = state.value

    @AfterEach fun stop() = watching.cancel()

    @Test
    fun `switching on asks first, and syncs once something is allowed`() {
        val model = page()
        model.onEvent(HealthConnectEvent.TurnOn)
        assertEquals(listOf(setOf("steps", "sleep")), asked)
        assertTrue(model.now.page.working)
        assertTrue(health.calls.isEmpty(), "nothing before the person answered")
        model.onEvent(HealthConnectEvent.TurnOn)
        assertEquals(1, asked.size, "one screen at a time")
        model.onEvent(HealthConnectEvent.Answered)
        assertEquals(listOf("answered", "sync"), health.calls)
        assertEquals(now, model.now.link?.lastSync?.at)
        assertFalse(model.now.page.working)
        assertFalse(model.now.nothingAllowed)
    }

    @Test
    fun `with nothing allowed it stays off and says so, until something is`() {
        health.allowed = false
        val model = page()
        assertFalse(model.now.nothingAllowed, "not before it was asked")
        model.onEvent(HealthConnectEvent.TurnOn)
        model.onEvent(HealthConnectEvent.Answered)
        assertEquals(listOf("answered"), health.calls)
        assertEquals(HealthLink(), model.now.link)
        assertTrue(model.now.nothingAllowed)
        health.allowed = true
        model.onEvent(HealthConnectEvent.Resumed)
        assertFalse(model.now.nothingAllowed)
    }

    @Test
    fun `everything taken away in Health Connect shows when the page comes back`() {
        health.link.value = previewHealth.link ?: HealthLink()
        val model = page()
        assertFalse(model.now.nothingAllowed)
        health.allowed = false
        model.onEvent(HealthConnectEvent.Resumed)
        assertTrue(model.now.nothingAllowed)
    }

    @Test
    fun `Sync Now says it is syncing, runs once, and a failure is told and then forgotten`() {
        health.link.value = HealthLink(enabled = true)
        health.gate = CompletableDeferred()
        health.failure = Outcome.Err(AppError.Network(interrupted = false))
        val model = page()
        model.onEvent(HealthConnectEvent.Sync)
        assertTrue(model.now.page.syncing)
        model.onEvent(HealthConnectEvent.Sync)
        assertEquals(listOf("sync"), health.calls)
        health.gate?.complete(Unit)
        assertEquals(AppError.Network(interrupted = false), model.now.page.error)
        assertFalse(model.now.page.syncing)
        health.failure = null
        model.onEvent(HealthConnectEvent.Sync)
        assertNull(model.now.page.error)
    }

    @Test
    fun `new data is offered until the person has been asked`() {
        health.link.value = HealthLink(enabled = true)
        health.newKinds = true
        val model = page()
        assertEquals(true, model.now.page.access?.hasNewKinds)
        model.onEvent(HealthConnectEvent.AllowNew)
        assertEquals(1, asked.size)
        model.onEvent(HealthConnectEvent.Answered)
        assertEquals(listOf("answered", "sync"), health.calls)
        assertEquals(false, model.now.page.access?.hasNewKinds)
    }

    @Test
    fun `switching off asks, and either answer closes the question`() {
        health.link.value = HealthLink(enabled = true)
        val model = page()
        model.onEvent(HealthConnectEvent.AskStop)
        assertTrue(model.now.page.confirming)
        assertTrue(page().now.page.confirming, "it survives the process")
        model.onEvent(HealthConnectEvent.CancelStop)
        assertFalse(model.now.page.confirming)
        assertTrue(health.calls.isEmpty())
        model.onEvent(HealthConnectEvent.AskStop)
        model.onEvent(HealthConnectEvent.Stop)
        assertFalse(model.now.page.confirming)
        assertEquals(false, model.now.link?.enabled)
    }

    @Test
    fun `a delete that fails leaves it on and says why`() {
        health.link.value = HealthLink(enabled = true)
        health.failure = Outcome.Err(AppError.Server(500, "Try later.", null))
        val model = page()
        model.onEvent(HealthConnectEvent.StopAndDelete)
        assertEquals(listOf("delete"), health.calls)
        assertEquals(true, model.now.link?.enabled)
        assertEquals(health.failure?.error, model.now.page.error)
    }

    @Test
    fun `Health Connect installed meanwhile is there when the page comes back`() {
        health.availability = HealthAvailability.NeedsInstall
        val model = page()
        assertEquals(HealthAvailability.NeedsInstall, model.now.page.availability)
        assertNull(model.now.page.access, "nothing to ask yet")
        health.availability = HealthAvailability.Available
        model.onEvent(HealthConnectEvent.Resumed)
        assertEquals(HealthAvailability.Available, model.now.page.availability)
    }
}

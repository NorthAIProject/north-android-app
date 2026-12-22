package com.fernandocorreia.khepri.feature.settings.ui.connections

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.settings.domain.model.StravaConnectResult
import com.fernandocorreia.khepri.feature.settings.domain.model.StravaStatus
import com.fernandocorreia.khepri.feature.settings.domain.usecase.BeginStravaConnect
import com.fernandocorreia.khepri.feature.settings.domain.usecase.DisconnectStrava
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadStrava
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SyncStrava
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

class StravaViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension()

    private val repository = FakeStrava()
    private val clock = Clock.fixed(Instant.parse("2026-12-20T10:00:00Z"), ZoneOffset.UTC)
    private val watching = CoroutineScope(SupervisorJob())
    private val writes = immediateAccountWrites()
    private val saved = SavedStateHandle()
    private val opened = mutableListOf<String>()

    /** On its page, in front, unless [inFront] says it is not. */
    private fun strava(inFront: Boolean = true) =
        StravaViewModel(
                LoadStrava(repository),
                BeginStravaConnect(repository, writes),
                SyncStrava(repository, writes),
                DisconnectStrava(repository, writes),
                clock,
                saved,
            )
            .also { model ->
                watching.launch(main.dispatcher) { model.state.collect {} }
                watching.launch(main.dispatcher) { model.effects.collect { opened += it } }
                if (inFront) model.onEvent(StravaEvent.Resumed)
            }

    @AfterEach fun stop() = watching.cancel()

    @Test
    fun `Connect opens Strava's sign-in, and coming back connected shows the server's status and no message`() {
        repository.status = NOT_CONNECTED
        val model = strava()
        model.onEvent(StravaEvent.Connect)
        assertEquals(listOf(STRAVA_SIGN_IN), opened)
        assertFalse(model.state.value.status.saving)
        repository.status = previewStrava
        model.onEvent(StravaEvent.Returned("connected"))
        assertEquals(StravaConnectResult.Connected, model.state.value.page.result)
        assertEquals(previewStrava, model.state.value.status.value)
    }

    @Test
    fun `the link's verdict never makes the page connected, and what it said stays through a reload`() {
        repository.status = NOT_CONNECTED
        val model = strava()
        model.onEvent(StravaEvent.Returned("connected"))
        assertFalse(model.state.value.status.value?.connected == true)
        model.onEvent(StravaEvent.Returned("cancelled"))
        model.onEvent(StravaEvent.Resumed)
        assertEquals(StravaConnectResult.Cancelled, model.state.value.page.result)
        model.onEvent(StravaEvent.Connect)
        assertNull(model.state.value.page.result)
    }

    @Test
    fun `a refused Connect opens nothing and says why`() {
        repository.status = NOT_CONNECTED
        val model = strava()
        val refused = AppError.Server(503, "Strava is not available right now.", null)
        repository.saveFailure = Outcome.Err(refused)
        model.onEvent(StravaEvent.Connect)
        assertTrue(opened.isEmpty())
        assertEquals(refused, model.state.value.status.error)
    }

    @Test
    fun `Sync Now shows the server's status after it, or Syncing when that cannot be read`() {
        val model = strava()
        repository.failure = Outcome.Err(AppError.Network(interrupted = false))
        model.onEvent(StravaEvent.Sync)
        assertTrue(model.state.value.status.value?.syncPending == true)
        assertNull(model.state.value.status.error)
        repository.failure = null
        model.onEvent(StravaEvent.Refresh)
        assertEquals(previewStrava, model.state.value.status.value)
        assertFalse(model.state.value.page.refreshing)
        assertEquals(listOf("sync"), repository.sent)
    }

    @Test
    fun `Disconnect asks first, survives process death while asking, and a refusal keeps it connected`() {
        val model = strava()
        model.onEvent(StravaEvent.AskDisconnect)
        assertTrue(strava().state.value.page.confirming)
        model.onEvent(StravaEvent.CancelDisconnect)
        assertFalse(model.state.value.page.confirming)
        assertTrue(repository.sent.isEmpty())
        val refused = AppError.Server(503, "Could not disconnect.", null)
        repository.saveFailure = Outcome.Err(refused)
        model.onEvent(StravaEvent.AskDisconnect)
        model.onEvent(StravaEvent.Disconnect)
        assertFalse(model.state.value.page.confirming)
        assertTrue(model.state.value.status.value?.connected == true)
        assertEquals(refused, model.state.value.status.error)
        repository.saveFailure = null
        repository.failure = Outcome.Err(AppError.Network(interrupted = false))
        model.onEvent(StravaEvent.Disconnect)
        assertFalse(model.state.value.status.value?.connected == true)
    }

    @Test
    fun `a pull spins until the load ends, and says so when it fails`() {
        val model = strava()
        repository.gate = CompletableDeferred()
        model.onEvent(StravaEvent.Refresh)
        assertTrue(model.state.value.page.refreshing)
        val offline = AppError.Network(interrupted = false)
        repository.failure = Outcome.Err(offline)
        repository.gate?.complete(Unit)
        assertFalse(model.state.value.page.refreshing)
        assertEquals(offline, model.state.value.status.error)
        assertEquals(previewStrava, model.state.value.status.value)
    }

    @Test
    fun `a sign-in address that arrives after the person left opens nothing, then or later`() {
        repository.status = NOT_CONNECTED
        val model = strava()
        repository.connecting = CompletableDeferred()
        model.onEvent(StravaEvent.Connect)
        model.onEvent(StravaEvent.Paused)
        repository.connecting?.complete(Unit)
        model.onEvent(StravaEvent.Resumed)
        assertTrue(opened.isEmpty())
        assertFalse(model.state.value.page.opening)
    }

    @Test
    fun `Connect waits while its sign-in opens, until the page is back or no browser took it`() {
        repository.status = NOT_CONNECTED
        val model = strava()
        model.onEvent(StravaEvent.Connect)
        assertTrue(model.state.value.page.opening)
        model.onEvent(StravaEvent.Paused)
        assertTrue(model.state.value.page.opening)
        model.onEvent(StravaEvent.Resumed)
        assertFalse(model.state.value.page.opening)
        model.onEvent(StravaEvent.Connect)
        model.onEvent(StravaEvent.NotOpened)
        assertFalse(model.state.value.page.opening)
    }

    @Test
    fun `a pull while an action runs spins until the reload after it`() {
        val model = strava()
        repository.connecting = CompletableDeferred()
        model.onEvent(StravaEvent.Connect)
        model.onEvent(StravaEvent.Refresh)
        assertTrue(model.state.value.page.refreshing)
        repository.connecting?.complete(Unit)
        assertFalse(model.state.value.page.refreshing)
    }

    private companion object {
        val NOT_CONNECTED = StravaStatus(configured = true, connected = false, syncPending = false)
    }
}

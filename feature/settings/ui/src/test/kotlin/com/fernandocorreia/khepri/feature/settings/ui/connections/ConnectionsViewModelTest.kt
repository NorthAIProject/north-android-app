package com.fernandocorreia.khepri.feature.settings.ui.connections

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.SettingsPageId
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentKind
import com.fernandocorreia.khepri.feature.settings.domain.model.TelegramCode
import com.fernandocorreia.khepri.feature.settings.domain.model.TelegramSettings
import com.fernandocorreia.khepri.feature.settings.domain.usecase.ConnectCalendar
import com.fernandocorreia.khepri.feature.settings.domain.usecase.CreateAgent
import com.fernandocorreia.khepri.feature.settings.domain.usecase.DisconnectCalendar
import com.fernandocorreia.khepri.feature.settings.domain.usecase.IssueTelegramCode
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadAgents
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadCalendar
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadTelegram
import com.fernandocorreia.khepri.feature.settings.domain.usecase.RevokeAgent
import com.fernandocorreia.khepri.feature.settings.domain.usecase.UnlinkTelegram
import com.fernandocorreia.khepri.feature.settings.ui.RecordingNavigator
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class ConnectionsViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension()

    private val repository = FakeConnections()
    private val navigator = RecordingNavigator()
    private val bus = FakeDataChangeBus()
    private val clock = Clock.fixed(Instant.parse("2026-12-20T10:00:00Z"), ZoneOffset.UTC)
    private val watching = CoroutineScope(SupervisorJob())
    private val writes = immediateAccountWrites()

    private fun <T> Flow<T>.watch() = watching.launch(main.dispatcher) { collect {} }

    private fun assistants() =
        AssistantsViewModel(LoadAgents(repository), RevokeAgent(repository, bus, writes), navigator, clock, bus).also {
            it.state.watch()
        }

    private fun newAgent(kind: AgentKind = AgentKind.ClaudeCode) =
        NewAgentViewModel(Sheet.NewAgent(kind.wire), CreateAgent(repository, bus, writes), navigator)

    private fun telegram() =
        TelegramViewModel(
                LoadTelegram(repository),
                IssueTelegramCode(repository, writes),
                UnlinkTelegram(repository, writes),
                clock,
            )
            .also { it.state.watch() }

    private fun calendar() =
        CalendarViewModel(
                LoadCalendar(repository),
                ConnectCalendar(repository, writes),
                DisconnectCalendar(repository, writes),
            )
            .also { it.state.watch() }

    @AfterEach fun stop() = watching.cancel()

    @Test
    fun `Connect an Agent opens on Claude Code, Create a Key on Other, and Activity is a page`() {
        val model = assistants()
        assertEquals(previewAgents, model.state.value.list.value)
        model.onEvent(AssistantsEvent.Connect(AgentKind.ClaudeCode))
        model.onEvent(AssistantsEvent.Connect(AgentKind.Other))
        model.onEvent(AssistantsEvent.OpenActivity)
        assertEquals(
            listOf(
                Sheet.NewAgent("claude_code"),
                Sheet.NewAgent("other"),
                Route.SettingsPage(SettingsPageId.AssistantActivity),
            ),
            navigator.routes,
        )
    }

    @Test
    fun `a revoke drops the agent once the server confirms it, and a refusal keeps it with the reason`() {
        val model = assistants()
        val refused = AppError.Server(503, "Could not revoke.", null)
        repository.saveFailure = Outcome.Err(refused)
        model.onEvent(AssistantsEvent.Revoke("a1"))
        assertEquals(2, model.state.value.list.value?.connections?.size)
        assertEquals(refused, model.state.value.list.error)
        repository.saveFailure = null
        model.onEvent(AssistantsEvent.Revoke("a1"))
        assertEquals(listOf("a2"), model.state.value.list.value?.connections?.map { it.id })
        assertEquals(listOf(DataScope.Profile), bus.emitted)
    }

    @Test
    fun `an agent connected from the sheet shows when its change lands, and a failed reload says so`() {
        val model = assistants()
        repository.agents = previewAgents.copy(connections = previewAgents.connections.take(1))
        bus.changed(DataScope.Profile)
        assertEquals(1, model.state.value.list.value?.connections?.size)
        val offline = AppError.Network(interrupted = false)
        repository.failure = Outcome.Err(offline)
        bus.changed(DataScope.Profile)
        assertEquals(offline, model.state.value.list.error)
        assertEquals(1, model.state.value.list.value?.connections?.size)
    }

    @Test
    fun `an agent connected while a revoke runs shows once the revoke ends, even refused`() {
        val model = assistants()
        repository.gate = CompletableDeferred()
        repository.saveFailure = Outcome.Err(AppError.Server(503, "Could not revoke.", null))
        model.onEvent(AssistantsEvent.Revoke("a1"))
        val third = previewAgents.connections[0].copy(id = "a3", name = "Tablet")
        repository.agents = previewAgents.copy(connections = previewAgents.connections + third)
        bus.changed(DataScope.Profile)
        assertEquals(2, model.state.value.list.value?.connections?.size)
        repository.gate?.complete(Unit)
        assertEquals(listOf("a1", "a2", "a3"), model.state.value.list.value?.connections?.map { it.id })
    }

    @Test
    fun `the sheet opens on the kind its button chose, and Create waits for a name`() {
        val model = newAgent(AgentKind.Other)
        assertEquals(AgentKind.Other, model.state.value.kind)
        assertFalse(model.state.value.canCreate)
        model.onEvent(NewAgentEvent.NameTyped("   "))
        model.onEvent(NewAgentEvent.Create)
        assertTrue(repository.sent.isEmpty())
        assertFalse(model.state.value.held)
    }

    @Test
    fun `creating holds the sheet, the token holds it until copied, and Done closes it`() {
        val model = newAgent()
        repository.gate = CompletableDeferred()
        model.onEvent(NewAgentEvent.NameTyped(" Work laptop "))
        model.onEvent(NewAgentEvent.Pick(AgentKind.Codex))
        model.onEvent(NewAgentEvent.Create)
        assertTrue(model.state.value.held)
        model.onEvent(NewAgentEvent.Cancel)
        model.onEvent(NewAgentEvent.NameTyped("Other"))
        assertTrue(navigator.calls.isEmpty())
        repository.gate?.complete(Unit)
        assertEquals(listOf<Any>("create:Work laptop:codex"), repository.sent)
        assertEquals(previewCreated, model.state.value.created)
        assertTrue(model.state.value.held)
        assertEquals(listOf(DataScope.Profile), bus.emitted)
        model.onEvent(NewAgentEvent.CopiedConfig)
        assertTrue(model.state.value.held)
        model.onEvent(NewAgentEvent.Copied)
        assertFalse(model.state.value.held)
        model.onEvent(NewAgentEvent.Done)
        assertEquals(listOf("close"), navigator.calls)
        assertEquals(listOf<Route>(Sheet.NewAgent("claude_code")), navigator.routes)
    }

    @Test
    fun `a refused connection keeps the form with the reason, and the state never prints the token`() {
        val model = newAgent()
        val refused = AppError.FieldValidation("Name is taken.", mapOf("name" to "Name is taken."))
        repository.saveFailure = Outcome.Err(refused)
        model.onEvent(NewAgentEvent.NameTyped("Work laptop"))
        model.onEvent(NewAgentEvent.Create)
        assertEquals(refused, model.state.value.error)
        assertNull(model.state.value.created)
        repository.saveFailure = null
        model.onEvent(NewAgentEvent.Create)
        assertEquals(previewCreated, model.state.value.created)
        assertFalse(model.state.value.toString().contains(previewCreated.token))
        assertFalse(model.state.value.toString().contains(previewCreated.config.orEmpty()))
    }

    @Test
    fun `Link Telegram shows the code and opens Telegram with it, and the code survives a reload`() {
        val model = telegram()
        repository.telegram = TelegramSettings(enabled = true, linked = false)
        model.onEvent(TelegramEvent.Resumed)
        val opened = mutableListOf<String>()
        watching.launch(main.dispatcher) { model.effects.collect { opened += it } }
        model.onEvent(TelegramEvent.Link)
        assertEquals("ABC123", model.state.value.view.value?.code?.code)
        assertEquals(listOf("https://t.me/khepri_bot?start=ABC123"), opened)
        model.onEvent(TelegramEvent.Resumed)
        assertEquals("ABC123", model.state.value.view.value?.code?.code)
        repository.telegram = previewTelegram
        model.onEvent(TelegramEvent.Resumed)
        assertTrue(model.state.value.view.value?.settings?.linked == true)
    }

    @Test
    fun `a refused link says why, and a code with no link opens nothing`() {
        repository.telegram = TelegramSettings(enabled = true, linked = false)
        val model = telegram()
        val opened = mutableListOf<String>()
        watching.launch(main.dispatcher) { model.effects.collect { opened += it } }
        val refused = AppError.Server(503, "Try again in a moment.", null)
        repository.saveFailure = Outcome.Err(refused)
        model.onEvent(TelegramEvent.Link)
        assertEquals(refused, model.state.value.view.error)
        assertNull(model.state.value.view.value?.code)
        repository.saveFailure = null
        repository.code = TelegramCode("XYZ789")
        model.onEvent(TelegramEvent.Link)
        assertEquals("XYZ789", model.state.value.view.value?.code?.code)
        assertTrue(opened.isEmpty())
    }

    @Test
    fun `Disconnect Telegram unlinks, and a refusal keeps it linked with the reason`() {
        val model = telegram()
        val refused = AppError.Server(503, "Could not unlink.", null)
        repository.saveFailure = Outcome.Err(refused)
        model.onEvent(TelegramEvent.Unlink)
        assertTrue(model.state.value.view.value?.settings?.linked == true)
        assertEquals(refused, model.state.value.view.error)
        repository.saveFailure = null
        model.onEvent(TelegramEvent.Unlink)
        assertFalse(model.state.value.view.value?.settings?.linked == true)
        assertEquals(listOf<Any>("unlink", "unlink"), repository.sent)
        assertTrue(bus.emitted.isEmpty())
    }

    @Test
    fun `a calendar connects with what was typed, the token cleared after, and Connect waits for a URL`() {
        repository.calendar = previewCalendar.copy(connected = null)
        val model = calendar()
        assertFalse(model.state.value.canConnect)
        model.onEvent(CalendarEvent.EndpointTyped(" https://cal.example/mcp "))
        model.onEvent(CalendarEvent.TokenTyped("token-under-test"))
        assertFalse(model.state.value.toString().contains("token-under-test"))
        assertFalse(CalendarEvent.TokenTyped("token-under-test").toString().contains("token-under-test"))
        model.onEvent(CalendarEvent.Connect)
        assertEquals(listOf<Any>("connect:https://cal.example/mcp:token-under-test"), repository.sent)
        assertEquals("https://cal.example/mcp", model.state.value.calendar.value?.connected?.endpoint)
        assertEquals("", model.state.value.form.token)
        model.onEvent(CalendarEvent.Disconnect)
        assertNull(model.state.value.calendar.value?.connected)
    }

    @Test
    fun `a refused calendar keeps what was typed with the reason`() {
        repository.calendar = previewCalendar.copy(connected = null)
        val model = calendar()
        val refused = AppError.Server(502, "The calendar server did not answer.", null)
        repository.saveFailure = Outcome.Err(refused)
        model.onEvent(CalendarEvent.EndpointTyped("https://cal.example/mcp"))
        model.onEvent(CalendarEvent.TokenTyped("token-under-test"))
        model.onEvent(CalendarEvent.Connect)
        assertEquals(refused, model.state.value.calendar.error)
        assertEquals("token-under-test", model.state.value.form.token)
        assertNull(model.state.value.calendar.value?.connected)
    }
}

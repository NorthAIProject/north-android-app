package com.fernandocorreia.khepri.feature.today.ui.nudges

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.today.domain.model.Nudge
import com.fernandocorreia.khepri.feature.today.domain.model.Nudges
import com.fernandocorreia.khepri.feature.today.domain.usecase.DismissNudge
import com.fernandocorreia.khepri.feature.today.domain.usecase.LoadNudges
import com.fernandocorreia.khepri.feature.today.domain.usecase.MarkNudgeRead
import com.fernandocorreia.khepri.feature.today.domain.usecase.OpenNudge
import com.fernandocorreia.khepri.feature.today.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.today.ui.MovableClock
import com.fernandocorreia.khepri.feature.today.ui.NOW
import com.fernandocorreia.khepri.feature.today.ui.ZONE
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class NudgesViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val server = FakeNudges()
    private val navigator = FakeNavigator()
    private val bus = FakeDataChangeBus()
    private val scope = CoroutineScope(SupervisorJob())
    private val model by lazy {
        val writes = AccountWrites(CoroutineScope(scope.coroutineContext + main.dispatcher))
        val actions =
            NudgeActions(
                LoadNudges(server),
                OpenNudge(server, bus, writes),
                MarkNudgeRead(server, bus, writes),
                DismissNudge(server, bus, writes),
            )
        NudgesViewModel(actions, navigator, MovableClock(NOW, ZONE)).also {
            scope.launch(main.dispatcher) { it.state.collect {} }
            settle()
        }
    }
    private val state
        get() = model.state.value

    private val shown: List<Nudge>
        get() = (state.page.content as Loadable.Content<Nudges>).value.items

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun send(vararg events: NudgesEvent) {
        events.forEach(model::onEvent)
        settle()
    }

    @AfterEach fun stop() = scope.cancel()

    @Test
    fun `opening goes where the server says and closes the sheet`() {
        send(NudgesEvent.Open("n1"))
        assertEquals(listOf("open n1"), server.asked)
        assertEquals(listOf<Route>(Sheet.Nudges), navigator.closed)
        assertEquals(listOf("close", "open"), navigator.steps)
        assertEquals(listOf<Any>(AppDestination.Section("check-ins")), navigator.opened)
    }

    @Test
    fun `a link nobody knows stays on the list, read`() {
        server.list = Nudges(listOf(previewNudges.items.first().copy(href = "/app/something-of-tomorrow")), unread = 1)
        send(NudgesEvent.Open("n1"))
        assertEquals(emptyList<String>(), navigator.steps)
        assertFalse(shown.single().unread)
    }

    @Test
    fun `a double tap opens once, and so do two rows`() {
        server.gate = CompletableDeferred()
        send(NudgesEvent.Open("n1"), NudgesEvent.Open("n1"), NudgesEvent.Open("n2"))
        assertEquals(setOf("n1"), state.changing)
        server.gate?.complete(Unit)
        settle()
        assertEquals(listOf("open n1"), server.asked)
        assertEquals(1, navigator.opened.size)
    }

    @Test
    fun `a row opens while another is being dismissed`() {
        server.gate = CompletableDeferred()
        send(NudgesEvent.Dismiss("n2"), NudgesEvent.Open("n1"))
        assertEquals(setOf("n1", "n2"), state.changing)
        server.gate?.complete(Unit)
        settle()
        assertEquals(listOf<Any>(AppDestination.Section("check-ins")), navigator.opened)
    }

    @Test
    fun `the bell hears of each change the server took, and of no other`() {
        send(NudgesEvent.MarkRead("n1"), NudgesEvent.Dismiss("n2"))
        send(NudgesEvent.Open("n1"))
        assertEquals(List(3) { DataScope.Nudges }, bus.emitted)
        server.refusal = AppError.Network(interrupted = false)
        send(NudgesEvent.Dismiss("n1"))
        assertEquals(3, bus.emitted.size)
    }

    @Test
    fun `one marked read stays and one dismissed goes`() {
        send(NudgesEvent.MarkRead("n1"))
        assertEquals(listOf("n1" to false, "n2" to false), shown.map { it.id to it.unread })
        send(NudgesEvent.Dismiss("n2"))
        assertEquals(listOf("n1"), shown.map { it.id })
        assertEquals(emptyList<String>(), navigator.steps)
    }

    @Test
    fun `a nudge that is gone leaves the list`() {
        model
        val left = previewNudges.items.drop(1)
        server.refusal = AppError.NotFound("That notification is gone.")
        server.list = Nudges(left, unread = 0)
        send(NudgesEvent.Open("n1"))
        assertEquals(left, shown)
        assertNull(state.error)
        assertEquals(emptyList<String>(), navigator.steps)
    }

    @Test
    fun `a refused change keeps the row and says why`() {
        server.refusal = AppError.Network(interrupted = false)
        send(NudgesEvent.Dismiss("n1"))
        assertEquals(previewNudges.items, shown)
        assertEquals(server.refusal, state.error)
        assertEquals(emptySet<String>(), state.changing)
        server.refusal = null
        send(NudgesEvent.Dismiss("n1"))
        assertNull(state.error)
        assertEquals(listOf("n2"), shown.map { it.id })
    }

    @Test
    fun `a read that began before a dismissal does not bring the nudge back`() {
        model
        val slow = CompletableDeferred<Unit>().also { server.readGate = it }
        send(NudgesEvent.Retry)
        send(NudgesEvent.Dismiss("n1"))
        // The slow read answers with the old list; the one after it is held, so only the old answer could show.
        server.readGate = CompletableDeferred()
        slow.complete(Unit)
        settle()
        assertEquals(listOf("n2"), shown.map { it.id })
        assertEquals(3, server.reads)
    }

    @Test
    fun `signed out shows nothing`() {
        server.refusal = AppError.SignedOut
        send(NudgesEvent.MarkRead("n1"))
        assertNull(state.error)
        assertEquals(previewNudges.items, shown)
    }

    @Test
    fun `a list that did not load can be asked for again`() {
        server.refusedList = AppError.Network(interrupted = false)
        assertEquals(Loadable.Failed(AppError.Network(interrupted = false)), state.page.content)
        server.refusedList = null
        send(NudgesEvent.Retry)
        assertEquals(previewNudges.items, shown)
    }
}

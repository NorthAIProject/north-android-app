package com.fernandocorreia.khepri.feature.checkins.ui.inbox

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.checkins.domain.model.Inbox
import com.fernandocorreia.khepri.feature.checkins.domain.model.InboxFiling
import com.fernandocorreia.khepri.feature.checkins.domain.model.InboxItem
import com.fernandocorreia.khepri.feature.checkins.domain.repository.InboxRepository
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.AddToInbox
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.DismissInboxItem
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.FileInboxItem
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.LoadCheckInGoals
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.LoadInbox
import com.fernandocorreia.khepri.feature.checkins.ui.FakeCheckInRepository
import com.fernandocorreia.khepri.feature.checkins.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.checkins.ui.TODAY
import com.fernandocorreia.khepri.feature.checkins.ui.goals
import java.time.Clock
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/** Every write is kept as a line; one that succeeds is what the next load returns, as on the server. */
private class FakeInbox : InboxRepository {
    var inbox = previewInbox
    var refusal: AppError? = null
    var unread: AppError? = null
    var gate: CompletableDeferred<Unit>? = null
    val writes = mutableListOf<String>()
    var loads = 0

    override suspend fun inbox(): Outcome<Inbox> {
        loads++
        return unread?.let { Outcome.Err(it) } ?: Outcome.Ok(inbox)
    }

    override suspend fun add(text: String): Outcome<Unit> =
        write("add $text") { Inbox(listOf(InboxItem("new", text, null)) + it.items, it.open + 1) }

    override suspend fun file(id: String, filing: InboxFiling): Outcome<Unit> =
        write("file $id $filing") { it.without(id) }

    override suspend fun dismiss(id: String): Outcome<Unit> = write("dismiss $id") { it.without(id) }

    private suspend fun write(line: String, change: (Inbox) -> Inbox): Outcome<Unit> {
        writes += line
        gate?.await()
        refusal?.let {
            return Outcome.Err(it)
        }
        inbox = change(inbox)
        return Outcome.Ok(Unit)
    }
}

class InboxViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeInbox()
    private val checkIns = FakeCheckInRepository()
    private val bus = FakeDataChangeBus()
    private val saved = SavedStateHandle()
    private val watching = CoroutineScope(SupervisorJob())
    private val model by lazy { build(saved) }

    private fun build(handle: SavedStateHandle) =
        InboxViewModel(
            LoadInbox(repository),
            LoadCheckInGoals(checkIns),
            AddToInbox(repository, immediateAccountWrites()),
            FileInboxItem(repository, bus, immediateAccountWrites()),
            DismissInboxItem(repository, immediateAccountWrites()),
            FakeNavigator(),
            Clock.fixed(TODAY.atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC),
            bus,
            handle,
        )

    private val state
        get() = model.state.value

    private val listed
        get() = (state.page.content as Loadable.Content).value.items.map { it.id }

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun watch() {
        watching.launch(main.dispatcher) { model.state.collect {} }
        settle()
    }

    private fun send(vararg events: InboxEvent) {
        events.forEach(model::onEvent)
        settle()
    }

    @AfterEach fun stopWatching() = watching.cancel()

    @Test
    fun `an item is added once, and what was typed goes only then`() {
        watch()
        send(InboxEvent.Text("  "), InboxEvent.Save)
        assertEquals(emptyList<String>(), repository.writes)
        repository.refusal = AppError.Network(interrupted = false)
        send(InboxEvent.Text("Read later "), InboxEvent.Save)
        assertEquals(repository.refusal, state.error)
        assertEquals("Read later ", state.text)
        repository.refusal = null
        repository.gate = CompletableDeferred()
        send(InboxEvent.Save, InboxEvent.Save, InboxEvent.Text("x"))
        assertEquals("Read later ", state.text)
        repository.gate?.complete(Unit)
        settle()
        assertEquals(List(2) { "add Read later" }, repository.writes)
        assertEquals("", state.text)
        assertEquals(listOf("new", "ran", "zone", "link"), listed)
        assertEquals(4, state.open)
        assertNull(state.error)
    }

    @Test
    fun `an item is filed as suggested with its goal and title`() {
        watch()
        val suggested = previewInbox.items.mapNotNull { item -> item.suggestion?.filing?.let { item.id to it } }
        send(*suggested.map { (id, filing) -> InboxEvent.File(id, filing) }.toTypedArray())
        assertEquals(
            listOf(
                "file ran Goal(id=g1, title=Run a half marathon)",
                "file zone Knowledge(title=Zone 2)",
            ),
            repository.writes,
        )
        assertEquals(listOf("link"), listed)
        assertEquals(1, state.open)
        assertEquals(listOf(DataScope.Goals, DataScope.Knowledge), bus.emitted)
    }

    @Test
    fun `it is filed elsewhere by hand, on a goal chosen among the active ones`() {
        watch()
        assertEquals(goals, state.goals)
        send(InboxEvent.AskGoal("link"), InboxEvent.CloseGoals)
        assertNull(state.choosingGoalFor)
        send(InboxEvent.AskGoal("link"))
        assertEquals("link", state.choosingGoalFor)
        send(InboxEvent.File("link", InboxFiling.Goal("g2")), InboxEvent.File("ran", InboxFiling.Journal))
        assertNull(state.choosingGoalFor)
        assertEquals(listOf("file link Goal(id=g2, title=null)", "file ran Journal"), repository.writes)
    }

    @Test
    fun `a refused filing keeps the item`() {
        repository.refusal = AppError.Server(500, "Try again.", null)
        watch()
        send(InboxEvent.File("ran", InboxFiling.Journal))
        assertEquals(listOf("ran", "zone", "link"), listed)
        assertEquals(repository.refusal, state.error)
        assertEquals(emptySet<String>(), state.leaving)
    }

    @Test
    fun `a goal deleted meanwhile keeps the item and says why, until a pull`() {
        watch()
        repository.refusal = AppError.NotFound("That could not be found.")
        send(InboxEvent.File("ran", InboxFiling.Goal("g1")))
        assertEquals(listOf("ran", "zone", "link"), listed)
        assertEquals(repository.refusal, state.error)
        send(InboxEvent.Refresh)
        assertNull(state.error)
    }

    @Test
    fun `an item filed elsewhere is refused once and leaves the list`() {
        watch()
        repository.inbox = repository.inbox.without("ran")
        repository.refusal = AppError.FieldValidation("Already filed.", mapOf("item" to "Already filed."))
        send(InboxEvent.File("ran", InboxFiling.Journal))
        assertEquals(listOf("zone", "link"), listed)
        assertEquals(repository.refusal, state.error)
    }

    @Test
    fun `a list read before the filing does not bring the item back`() {
        watch()
        val before = repository.inbox
        repository.gate = CompletableDeferred()
        send(InboxEvent.File("ran", InboxFiling.Journal))
        repository.gate?.complete(Unit)
        settle()
        repository.inbox = before
        send(InboxEvent.Refresh)
        assertEquals(listOf("zone", "link"), listed)
        assertEquals(2, state.open)
    }

    @Test
    fun `dismiss sends no filing, once, and one gone already goes too`() {
        watch()
        repository.gate = CompletableDeferred()
        send(InboxEvent.Dismiss("ran"), InboxEvent.Dismiss("ran"))
        assertEquals(setOf("ran"), state.leaving)
        repository.gate?.complete(Unit)
        settle()
        assertEquals(listOf("dismiss ran"), repository.writes)
        repository.inbox = repository.inbox.without("zone")
        repository.refusal = AppError.NotFound("Gone.")
        send(InboxEvent.Dismiss("zone"))
        assertEquals(listOf("link"), listed)
        assertNull(state.error)
    }

    @Test
    fun `a failed refresh keeps what is listed`() {
        watch()
        repository.unread = AppError.Network(interrupted = false)
        send(InboxEvent.Refresh)
        assertEquals(listOf("ran", "zone", "link"), listed)
        assertEquals(true, state.page.stale != null)
    }

    @Test
    fun `what was typed comes back after process death`() {
        watch()
        send(InboxEvent.Text("A thought"))
        val again = build(SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) }))
        assertEquals("A thought", again.state.value.text)
    }
}

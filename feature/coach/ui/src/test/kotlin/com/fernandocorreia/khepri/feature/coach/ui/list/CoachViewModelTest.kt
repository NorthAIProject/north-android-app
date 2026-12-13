package com.fernandocorreia.khepri.feature.coach.ui.list

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationKind
import com.fernandocorreia.khepri.feature.coach.domain.usecase.DeleteConversation
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ObserveConversations
import com.fernandocorreia.khepri.feature.coach.domain.usecase.RefreshConversations
import com.fernandocorreia.khepri.feature.coach.domain.usecase.StartConversation
import com.fernandocorreia.khepri.feature.coach.ui.FakeAiSharing
import com.fernandocorreia.khepri.feature.coach.ui.FakeCoachRepository
import com.fernandocorreia.khepri.feature.coach.ui.MovableClock
import java.time.Instant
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
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class CoachViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val clock = MovableClock(Instant.parse("2026-12-13T10:00:00Z"))
    private val coach = FakeCoachRepository(clock)
    private val sharing = FakeAiSharing()
    private val effects = mutableListOf<CoachEffect>()
    private val watching = CoroutineScope(SupervisorJob())
    private lateinit var model: CoachViewModel

    private val offline = AppError.Network(interrupted = false)

    private val state
        get() = main.dispatcher.scheduler.runCurrent().let { model.state.value }

    private val shown: List<String>?
        get() = (state.conversations as? Loadable.Content)?.value?.map { it.id }

    @AfterEach fun stopWatching() = watching.cancel()

    private fun store(vararg ids: String, error: AppError? = null) {
        coach.stored.value = Cached(ids.map { coach.summary(it) }, clock.now, error)
    }

    private fun open() {
        val writes = immediateAccountWrites()
        model =
            CoachViewModel(
                ObserveConversations(coach),
                RefreshConversations(coach),
                DeleteConversation(coach, writes),
                StartConversation(coach, writes),
                sharing,
                clock,
            )
        watching.launch(main.dispatcher) { model.state.collect {} }
        watching.launch(main.dispatcher) { model.effects.collect { effects += it } }
        settle()
    }

    private fun settle() = main.dispatcher.scheduler.advanceUntilIdle()

    private fun send(event: CoachEvent) {
        model.onEvent(event)
        settle()
    }

    @Test
    fun `the list shows stored conversations first`() {
        coach.refreshGate = CompletableDeferred()
        store("a", "b")
        open()
        assertEquals(listOf("a", "b"), shown)
        assertEquals(1, coach.refreshes)
        assertNull(state.stale)
    }

    @Test
    fun `with nothing stored it loads, then fails with a way to try again`() {
        coach.refreshGate = CompletableDeferred()
        coach.refresh = Outcome.Err(offline)
        open()
        assertEquals(Loadable.Loading, state.conversations)
        coach.refreshGate?.complete(Unit)
        settle()
        assertEquals(Loadable.Failed(offline), state.conversations)
        coach.refreshGate = CompletableDeferred()
        send(CoachEvent.Refresh)
        assertEquals(Loadable.Loading, state.conversations)
        store()
        coach.refresh = Outcome.Ok(Unit)
        coach.refreshGate?.complete(Unit)
        settle()
        assertEquals(emptyList<String>(), shown)
    }

    @Test
    fun `a failed refresh keeps the list and says how old it is, but not for a full disk`() {
        store("a", error = offline)
        open()
        assertEquals(listOf("a"), shown)
        assertEquals(clock.now, state.stale?.fetchedAt)
        assertTrue(state.stale?.offline == true)
        store("a", error = AppError.Storage)
        assertNull(state.stale)
    }

    @Test
    fun `a refresh dropped by sign-out shows no failure`() {
        coach.refresh = Outcome.Err(AppError.SignedOut)
        open()
        assertEquals(Loadable.Loading, state.conversations)
    }

    @Test
    fun `a pull spins until the server answers`() {
        store("a")
        open()
        coach.refreshGate = CompletableDeferred()
        send(CoachEvent.Refresh)
        assertTrue((state.conversations as Loadable.Content).refreshing)
        coach.refreshGate?.complete(Unit)
        settle()
        assertFalse((state.conversations as Loadable.Content).refreshing)
    }

    @Test
    fun `swipe delete removes at once and deletes on the server once it cannot be undone`() {
        store("a", "b")
        open()
        send(CoachEvent.Delete("a"))
        assertEquals(listOf("b"), shown)
        assertEquals("a", state.undoable)
        assertEquals(emptyList<String>(), coach.deletes)
        send(CoachEvent.CommitDelete("a"))
        assertEquals(listOf("a"), coach.deletes)
        assertNull(state.undoable)
        // The stored list still has it: the refresh after the delete failed, say.
        assertEquals(listOf("b"), shown)
        assertNull(state.problem)
        send(CoachEvent.CommitDelete("a"))
        assertEquals(listOf("a"), coach.deletes)
    }

    @Test
    fun `Undo brings the conversation back and the server never hears of it`() {
        store("a", "b")
        open()
        send(CoachEvent.Delete("a"))
        send(CoachEvent.UndoDelete("a"))
        assertEquals(listOf("a", "b"), shown)
        send(CoachEvent.CommitDelete("a"))
        assertEquals(emptyList<String>(), coach.deletes)
    }

    @Test
    fun `a second delete settles the first, and Undo is for the second`() {
        store("a", "b", "c")
        open()
        send(CoachEvent.Delete("a"))
        send(CoachEvent.Delete("b"))
        assertEquals(listOf("a"), coach.deletes)
        // The first snackbar answering late is about a, which is settled.
        send(CoachEvent.UndoDelete("a"))
        send(CoachEvent.CommitDelete("a"))
        assertEquals(listOf("c"), shown)
        assertEquals(listOf("a"), coach.deletes)
        send(CoachEvent.UndoDelete("b"))
        assertEquals(listOf("b", "c"), shown)
        assertEquals(listOf("a"), coach.deletes)
    }

    @Test
    fun `a delete the server refuses puts the conversation back and says why`() {
        store("a", "b")
        open()
        coach.deletion = Outcome.Err(offline)
        send(CoachEvent.Delete("a"))
        send(CoachEvent.CommitDelete("a"))
        assertEquals(listOf("a", "b"), shown)
        assertEquals(offline, state.problem)
        send(CoachEvent.DismissProblem)
        assertNull(state.problem)
    }

    @Test
    fun `New and Reflect start a conversation and open it`() {
        store("a")
        open()
        val before = coach.refreshes
        send(CoachEvent.New(reflection = false))
        send(CoachEvent.New(reflection = true))
        assertEquals(listOf(ConversationKind.Chat, ConversationKind.Reflection), coach.starts)
        assertEquals(listOf<CoachEffect>(CoachEffect.Open("new1", null), CoachEffect.Open("new2", null)), effects)
        assertEquals(before + 2, coach.refreshes, "the new conversation is on the list on the way back")
    }

    @Test
    fun `two taps on New start one conversation`() {
        open()
        coach.startGate = CompletableDeferred()
        send(CoachEvent.New(reflection = false))
        send(CoachEvent.New(reflection = false))
        assertTrue(state.starting)
        coach.startGate?.complete(Unit)
        settle()
        assertFalse(state.starting)
        assertEquals(1, coach.starts.size)
        assertEquals(1, effects.size)
    }

    @Test
    fun `a row opened while a conversation starts is not replaced by it`() {
        store("a")
        open()
        coach.startGate = CompletableDeferred()
        send(CoachEvent.New(reflection = false))
        send(CoachEvent.Open("a"))
        coach.startGate?.complete(Unit)
        settle()
        assertEquals(listOf<CoachEffect>(CoachEffect.Open("a", null)), effects)
        assertFalse(state.starting)
    }

    @Test
    fun `an ask while a conversation starts gives it the draft`() {
        open()
        coach.startGate = CompletableDeferred()
        send(CoachEvent.New(reflection = false))
        send(CoachEvent.Ask("About today's post: "))
        send(CoachEvent.New(reflection = false))
        coach.startGate?.complete(Unit)
        settle()
        assertEquals(1, coach.starts.size)
        assertEquals(listOf<CoachEffect>(CoachEffect.Open("new1", "About today's post: ")), effects)
    }

    @Test
    fun `a conversation that does not start keeps the list and says why`() {
        store("a")
        open()
        coach.startFailure = offline
        send(CoachEvent.New(reflection = false))
        assertEquals(offline, state.problem)
        assertEquals(listOf("a"), shown)
        assertEquals(emptyList<CoachEffect>(), effects)
    }

    @Test
    fun `an ask opens a new conversation with its draft`() {
        open()
        send(CoachEvent.Ask("About today's post: "))
        assertEquals(listOf(ConversationKind.Chat), coach.starts)
        assertEquals(listOf<CoachEffect>(CoachEffect.Open("new1", "About today's post: ")), effects)
    }

    @Test
    fun `declined consent shows AI is off and nothing loads`() {
        sharing.declined.value = true
        store("a")
        open()
        send(CoachEvent.Reload)
        send(CoachEvent.Ask("Hello"))
        assertTrue(state.aiOff)
        assertEquals(0, coach.refreshes)
        assertEquals(emptyList<ConversationKind>(), coach.starts)
    }

    @Test
    fun `allowing it again loads the list`() {
        sharing.declined.value = true
        open()
        sharing.declined.value = false
        settle()
        assertFalse(state.aiOff)
        assertEquals(1, coach.refreshes)
    }
}

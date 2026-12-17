package com.fernandocorreia.khepri.feature.coach.ui.quick

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.OrbHint
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.tour.GuidedTour
import com.fernandocorreia.khepri.core.navigation.tour.TourFlagStore
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.TestDispatcherProvider
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.coach.domain.model.ApprovalCall
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import com.fernandocorreia.khepri.feature.coach.domain.model.ReplyRecovery
import com.fernandocorreia.khepri.feature.coach.domain.model.ToolApproval
import com.fernandocorreia.khepri.feature.coach.domain.usecase.StartConversation
import com.fernandocorreia.khepri.feature.coach.ui.FakeAiSharing
import com.fernandocorreia.khepri.feature.coach.ui.FakeCoachRepository
import com.fernandocorreia.khepri.feature.coach.ui.MovableClock
import com.fernandocorreia.khepri.feature.coach.ui.conversationStores
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadPhase
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/** The typed cases of iOS `QuickCoachTests`, and what Android adds. */
class QuickCoachViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val clock = MovableClock(Instant.parse("2026-12-13T10:00:00Z"))
    private val coach = FakeCoachRepository(clock)
    private val bus = FakeDataChangeBus()
    private val sharing = FakeAiSharing()
    private val account = MutableStateFlow<String?>("me")
    private val hint = FakeOrbHint()
    private val watching = CoroutineScope(SupervisorJob())
    private val accountWork by lazy { CoroutineScope(SupervisorJob() + main.dispatcher) }
    private lateinit var tour: GuidedTour
    private lateinit var model: QuickCoachViewModel

    private val offline = AppError.Network(interrupted = false)
    private val approval = ToolApproval("m9", listOf(ApprovalCall("log_meal", "Log your lunch")))

    private val state
        get() = main.dispatcher.scheduler.runCurrent().let { model.state.value }

    @AfterEach
    fun stopWatching() {
        watching.cancel()
        accountWork.cancel()
    }

    @BeforeEach
    fun build() {
        coach.reply = listOf(CoachEvent.Token("Rest two days."), CoachEvent.Done("stored"))
        val writes = immediateAccountWrites()
        tour = GuidedTour(FinishedTour, CoroutineScope(watching.coroutineContext + main.dispatcher))
        model = newModel()
        watching.launch(main.dispatcher) { model.state.collect {} }
        settle()
    }

    private fun newModel(): QuickCoachViewModel {
        // As in the app: writes run on the account's scope, which sign-out cancels.
        val writes = AccountWrites(accountWork)
        return QuickCoachViewModel(
            StartConversation(coach, writes),
            conversationStores(coach, clock, bus, writes),
            hint,
            sharing,
            tour,
            object : SignedInState {
                override val account = this@QuickCoachViewModelTest.account
            },
            accountWork,
            TestDispatcherProvider(main.dispatcher),
        )
    }

    private fun settle() = main.dispatcher.scheduler.advanceUntilIdle()

    private fun send(event: QuickCoachEvent) {
        model.onEvent(event)
        settle()
    }

    private fun ask(text: String) {
        send(QuickCoachEvent.DraftChanged(text))
        send(QuickCoachEvent.Send)
    }

    @Test
    fun `a follow-up stays in the same chat`() {
        send(QuickCoachEvent.Open)
        ask("First")
        assertEquals("new1", state.conversationId)
        assertEquals("", state.draft)
        // Held again with the overlay up: still the same visit.
        send(QuickCoachEvent.Open)
        ask("Second")
        assertEquals(1, coach.starts.size)
        assertEquals(listOf("First", "Second"), coach.sent)
        assertEquals(4, state.thread?.messages?.size)
    }

    @Test
    fun `closing without sending makes no chat`() {
        send(QuickCoachEvent.Open)
        assertTrue(state.open)
        send(QuickCoachEvent.DraftChanged("Never mind"))
        send(QuickCoachEvent.Close)
        assertFalse(state.open)
        assertEquals("", state.draft)
        assertEquals(0, coach.starts.size)
    }

    @Test
    fun `a new visit is a new chat`() {
        send(QuickCoachEvent.Open)
        ask("First")
        send(QuickCoachEvent.Close)
        assertNull(state.thread)
        send(QuickCoachEvent.Open)
        assertNull(state.conversationId)
        ask("Second")
        assertEquals("new2", state.conversationId)
        assertEquals(2, coach.starts.size)
    }

    @Test
    fun `a failed start keeps the words, and the next send goes`() {
        coach.startFailure = offline
        send(QuickCoachEvent.Open)
        ask("Keep me")
        assertEquals("Keep me", state.draft)
        assertEquals(offline, state.notice)
        assertNull(state.thread)
        assertFalse(state.submitting)
        coach.startFailure = null
        send(QuickCoachEvent.Send)
        assertEquals(listOf("Keep me"), coach.sent)
        assertNull(state.notice)
    }

    @Test
    fun `a chat that does not load keeps the words, and the next send loads it again`() {
        coach.details += Outcome.Err(offline)
        send(QuickCoachEvent.Open)
        ask("Keep me")
        assertEquals("Keep me", state.draft)
        assertEquals(offline, state.notice)
        assertTrue(state.canSend)
        coach.details.clear()
        send(QuickCoachEvent.Send)
        assertEquals(1, coach.starts.size)
        assertEquals(listOf("Keep me"), coach.sent)
        assertNull(state.notice)
    }

    @Test
    fun `a second send while the first is starting sends once`() {
        coach.startGate = CompletableDeferred()
        send(QuickCoachEvent.Open)
        ask("Once")
        assertTrue(state.submitting)
        assertFalse(state.canSend)
        send(QuickCoachEvent.Send)
        coach.startGate?.complete(Unit)
        settle()
        assertEquals(1, coach.starts.size)
        assertEquals(listOf("Once"), coach.sent)
    }

    @Test
    fun `closing during a start sends nothing, also into the next visit`() {
        coach.startGate = CompletableDeferred()
        send(QuickCoachEvent.Open)
        ask("Too late")
        send(QuickCoachEvent.Close)
        send(QuickCoachEvent.Open)
        coach.startGate?.complete(Unit)
        settle()
        assertEquals(emptyList<String>(), coach.sent)
        assertNull(state.conversationId)
        assertFalse(state.submitting)
    }

    @Test
    fun `Stop ends the reply and keeps what arrived`() {
        coach.reply = listOf(CoachEvent.Token("Rest"))
        coach.replyHangs = true
        send(QuickCoachEvent.Open)
        ask("How much rest")
        assertTrue(state.replying)
        send(QuickCoachEvent.Stop)
        assertFalse(state.replying)
        assertEquals("Rest", state.thread?.messages?.last()?.text)
    }

    @Test
    fun `an approval is answered from the overlay`() {
        coach.reply = listOf(CoachEvent.Approval(approval), CoachEvent.Done(null))
        coach.resume = listOf(CoachEvent.Token("Logged it."), CoachEvent.Done("s2"))
        send(QuickCoachEvent.Open)
        ask("Log my lunch")
        assertNotNull(state.thread?.pendingApproval)
        assertFalse(state.canSend)
        send(QuickCoachEvent.Decide(approve = true))
        assertEquals(listOf(true), coach.decisions)
        assertEquals("Logged it.", state.thread?.messages?.last()?.text)
        assertTrue(DataScope.Day in bus.emitted)
    }

    @Test
    fun `a decision goes on after Close, to the end of its reply`() {
        coach.reply = listOf(CoachEvent.Approval(approval), CoachEvent.Done(null))
        coach.resume = listOf(CoachEvent.Token("Logged it."), CoachEvent.Done("s2"))
        coach.decisionGate = CompletableDeferred()
        send(QuickCoachEvent.Open)
        ask("Log my lunch")
        send(QuickCoachEvent.Decide(approve = true))
        send(QuickCoachEvent.Close)
        assertFalse(state.open)
        coach.decisionGate?.complete(Unit)
        settle()
        assertEquals(1, coach.resumes)
        // After the tools ran, and again when the reply ended.
        assertEquals(2, bus.emitted.count { it == DataScope.Day })
        assertNull(state.thread)
    }

    @Test
    fun `a decision going on after Close stops at sign-out, and nothing reaches the next account`() {
        coach.reply = listOf(CoachEvent.Approval(approval), CoachEvent.Done(null))
        coach.resume = listOf(CoachEvent.Token("Logged it."), CoachEvent.Done("s2"))
        coach.decisionGate = CompletableDeferred()
        send(QuickCoachEvent.Open)
        ask("Log my lunch")
        send(QuickCoachEvent.Decide(approve = true))
        send(QuickCoachEvent.Close)
        account.value = null
        accountWork.coroutineContext.job.cancelChildren()
        coach.decisionGate?.complete(Unit)
        settle()
        assertEquals(0, coach.resumes)
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }

    @Test
    fun `a decision goes on when the tabs' owner is gone`() {
        coach.reply = listOf(CoachEvent.Approval(approval), CoachEvent.Done(null))
        coach.resume = listOf(CoachEvent.Token("Logged it."), CoachEvent.Done("s2"))
        coach.decisionGate = CompletableDeferred()
        val owner = ViewModelStore()
        model =
            ViewModelProvider.create(owner, viewModelFactory { initializer { newModel() } })[QuickCoachViewModel::class]
        send(QuickCoachEvent.Open)
        ask("Log my lunch")
        send(QuickCoachEvent.Decide(approve = true))
        // The activity finishes for good: the ViewModel is cleared with the overlay still open.
        owner.clear()
        coach.decisionGate?.complete(Unit)
        settle()
        assertEquals(1, coach.resumes)
    }

    @Test
    fun `moving elsewhere closes it, the same place again (a rotation) does not`() {
        send(QuickCoachEvent.Moved(Route.TabRoot(AppTab.Today)))
        send(QuickCoachEvent.Open)
        send(QuickCoachEvent.Moved(Route.TabRoot(AppTab.Today)))
        assertTrue(state.open)
        send(QuickCoachEvent.Moved(Route.TabRoot(AppTab.Training)))
        assertFalse(state.open)
    }

    @Test
    fun `the first place it hears of does not close it`() {
        send(QuickCoachEvent.Open)
        send(QuickCoachEvent.Moved(Route.TabRoot(AppTab.Today)))
        assertTrue(state.open)
    }

    @Test
    fun `words emptied while the chat is made send nothing, and the card asks again`() {
        coach.startGate = CompletableDeferred()
        send(QuickCoachEvent.Open)
        ask("Gone")
        send(QuickCoachEvent.DraftChanged(" "))
        coach.startGate?.complete(Unit)
        settle()
        assertEquals(emptyList<String>(), coach.sent)
        assertFalse(state.submitting)
        assertEquals(emptyList<Any>(), state.thread?.messages.orEmpty())
    }

    @Test
    fun `closing stops a reply being written, as iOS`() {
        var ended = false
        coach.replyEvents = flow<CoachEvent> { awaitCancellation() }.onCompletion { ended = true }
        send(QuickCoachEvent.Open)
        ask("How much rest")
        assertFalse(ended)
        send(QuickCoachEvent.Close)
        assertTrue(ended)
        assertNull(state.thread)
    }

    @Test
    fun `a closed visit's decision is not given up on after a short trip away`() {
        coach.reply = listOf(CoachEvent.Approval(approval), CoachEvent.Done(null))
        coach.resume = listOf(CoachEvent.Token("Logged it."), CoachEvent.Done("s2"))
        coach.decisionGate = CompletableDeferred()
        send(QuickCoachEvent.Open)
        ask("Log my lunch")
        send(QuickCoachEvent.Decide(approve = true))
        send(QuickCoachEvent.Close)
        clock.now = clock.now.plusMillis(ReplyRecovery.IDLE_AT_FOREGROUND_MS)
        val fetched = coach.fetches
        send(QuickCoachEvent.Background)
        clock.now = clock.now.plusSeconds(1)
        send(QuickCoachEvent.Foreground)
        assertEquals(fetched, coach.fetches, "the wait goes on: nothing asked of the server")

        coach.decisionGate?.complete(Unit)
        settle()
        assertEquals(1, coach.resumes)
    }

    @Test
    fun `the chat cannot open in full while an approval is being answered`() {
        coach.reply = listOf(CoachEvent.Approval(approval), CoachEvent.Done(null))
        coach.decisionGate = CompletableDeferred()
        send(QuickCoachEvent.Open)
        ask("Log my lunch")
        assertTrue(state.canOpenChat)
        send(QuickCoachEvent.Decide(approve = true))
        assertFalse(state.canOpenChat)
        coach.decisionGate?.complete(Unit)
        settle()
        assertTrue(state.canOpenChat)
    }

    @Test
    fun `another account finds it closed`() {
        send(QuickCoachEvent.Open)
        ask("Mine")
        account.value = null
        assertFalse(state.open)
        assertNull(state.thread)
    }

    @Test
    fun `the orb hides while AI is off or the tour runs`() {
        assertEquals(Orb.WithHint, state.orb)
        sharing.declined.value = true
        assertEquals(Orb.Hidden, state.orb)
        sharing.declined.value = false
        tour.restart()
        assertEquals(Orb.Hidden, state.orb)
        tour.skip()
        assertEquals(Orb.WithHint, state.orb)
    }

    @Test
    fun `the hint goes with the first hold`() {
        send(QuickCoachEvent.Open)
        assertEquals(Orb.Shown, state.orb)
    }

    @Test
    fun `it opens ready, with nothing from the chat on screen`() {
        send(QuickCoachEvent.Open)
        assertEquals(QuickCoachUiState(orb = Orb.Shown, open = true), state)
        ask("First")
        assertEquals(ThreadPhase.Ready, state.thread?.phase)
    }
}

internal class FakeOrbHint : OrbHint {
    override val shown = MutableStateFlow(true)

    override suspend fun held() {
        shown.value = false
    }
}

internal object FinishedTour : TourFlagStore {
    override suspend fun finished() = true

    override suspend fun setFinished(value: Boolean) = Unit
}

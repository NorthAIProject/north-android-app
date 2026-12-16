package com.fernandocorreia.khepri.feature.coach.ui.decisions

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionCalibration
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionDraft
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionHeld
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionLog
import com.fernandocorreia.khepri.feature.coach.domain.usecase.DeleteDecision
import com.fernandocorreia.khepri.feature.coach.domain.usecase.LoadDecision
import com.fernandocorreia.khepri.feature.coach.domain.usecase.LoadDecisions
import com.fernandocorreia.khepri.feature.coach.domain.usecase.SaveDecision
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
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
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class DecisionsViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeDecisionRepository()
    private val bus = FakeDataChangeBus()
    private val watching = CoroutineScope(SupervisorJob())
    private val offline = AppError.Network(interrupted = false)
    private val lisbon = ZoneId.of("Europe/Lisbon")
    private val pushed = mutableListOf<Route>()
    private val closed = mutableListOf<Route>()
    private var pops = 0
    private val navigator =
        object : Navigator {
            override fun open(destination: AppDestination) = Unit

            override fun open(link: String) = false

            override fun push(route: Route) {
                pushed += route
            }

            override fun pop() {
                pops++
            }

            override fun close(route: Route) {
                closed += route
            }

            override fun popToRoot() = Unit

            override fun select(tab: AppTab) = Unit
        }
    private var saved = SavedStateHandle()
    private lateinit var list: DecisionsViewModel

    private fun save() = SaveDecision(repository, immediateAccountWrites(), bus)

    private fun buildList() =
        DecisionsViewModel(
                LoadDecisions(repository),
                save(),
                DeleteDecision(repository, immediateAccountWrites(), bus),
                navigator,
                bus,
                Clock.fixed(Instant.parse("2026-12-16T10:00:00Z"), lisbon),
                saved,
            )
            .also { model -> watching.launch(main.dispatcher) { model.state.collect {} } }

    private fun buildOne(id: String, handle: SavedStateHandle = SavedStateHandle()) =
        DecisionViewModel(id, LoadDecision(repository), save(), navigator, handle).also { model ->
            watching.launch(main.dispatcher) { model.state.collect {} }
        }

    @BeforeEach
    fun start() {
        list = buildList()
    }

    @AfterEach fun stop() = watching.cancel()

    private fun idle() = main.dispatcher.scheduler.advanceUntilIdle()

    private val state
        get() = idle().let { list.state.value }

    private val log
        get() = (state.log as Loadable.Content).value

    private fun send(event: DecisionsEvent) {
        list.onEvent(event)
        idle()
    }

    @Test
    fun `the log loads with its calibration, in the app clock's zone`() {
        assertEquals(DecisionLog(repository.list, DecisionCalibration(4, 2, 1)), log)
        assertEquals(lisbon, state.zone)
    }

    @Test
    fun `a calibration that fails is left out, a list that fails says so`() {
        repository.calibration = Outcome.Err(offline)
        list = buildList()
        assertNull(log.calibration)
        repository.listFailure = offline
        list = buildList()
        assertEquals(Loadable.Failed(offline), state.log)
    }

    @Test
    fun `a failed refresh keeps the list and says why`() {
        state
        repository.listFailure = offline
        send(DecisionsEvent.Refresh)
        assertEquals(1, log.decisions.size)
        assertEquals(offline, state.problem)
    }

    @Test
    fun `a row opens its decision over the list`() {
        send(DecisionsEvent.Open("d1"))
        assertEquals(listOf<Route>(Route.Decision("d1")), pushed)
    }

    @Test
    fun `a decision saved anywhere reloads the list`() {
        state
        val before = repository.loads
        bus.changed(DataScope.Decisions)
        idle()
        assertEquals(before + 1, repository.loads)
        bus.changed(DataScope.Day)
        idle()
        assertEquals(before + 1, repository.loads)
    }

    @Test
    fun `Delete hides it, Undo brings it back, and the server hears only of one left alone`() {
        state
        send(DecisionsEvent.Delete("d1"))
        assertTrue(state.shown(log).isEmpty())
        send(DecisionsEvent.UndoDelete("d1"))
        assertEquals(1, state.shown(log).size)
        assertTrue(repository.deletes.isEmpty())
        send(DecisionsEvent.Delete("d1"))
        send(DecisionsEvent.CommitDelete("d1"))
        assertEquals(listOf("d1"), repository.deletes)
        assertEquals(listOf(DataScope.Decisions), bus.emitted)
    }

    @Test
    fun `a delete the server refuses comes back with the reason`() {
        state
        repository.deleteFailure = offline
        send(DecisionsEvent.Delete("d1"))
        send(DecisionsEvent.CommitDelete("d1"))
        assertEquals(1, state.shown(log).size)
        assertEquals(offline, state.problem)
    }

    @Test
    fun `a new decision needs a title, closes when saved, and the list shows it`() {
        state
        send(DecisionsEvent.New)
        assertFalse(state.creating?.canSave ?: true)
        send(DecisionsEvent.FormChanged(DecisionDraft(title = "   ")))
        send(DecisionsEvent.Save)
        assertTrue(repository.saves.isEmpty())
        send(DecisionsEvent.FormChanged(DecisionDraft(title = "Morning runs")))
        send(DecisionsEvent.Save)
        assertEquals(
            listOf<Pair<String?, DecisionDraft>>(null to DecisionDraft(title = "Morning runs")),
            repository.saves,
        )
        assertNull(state.creating)
        assertEquals("new", log.decisions.first().id)
    }

    @Test
    fun `a refused new decision stays open with the reason, and survives the process`() {
        state
        send(DecisionsEvent.New)
        send(DecisionsEvent.FormChanged(DecisionDraft(title = "Morning runs", rationale = "Cooler")))
        val refused = AppError.FieldValidation("invalid", mapOf("title" to "Keep this under 200 characters."))
        repository.saveFailure = refused
        send(DecisionsEvent.Save)
        assertEquals(
            DecisionForm(DecisionDraft(title = "Morning runs", rationale = "Cooler"), error = refused),
            state.creating,
        )
        list = buildList()
        assertEquals(DecisionForm(DecisionDraft(title = "Morning runs", rationale = "Cooler")), state.creating)
    }

    @Test
    fun `a new decision that lands after its sheet was closed leaves the next one alone`() {
        state
        send(DecisionsEvent.New)
        send(DecisionsEvent.FormChanged(DecisionDraft(title = "Morning runs")))
        repository.saveGate = CompletableDeferred()
        send(DecisionsEvent.Save)
        send(DecisionsEvent.CloseForm)
        send(DecisionsEvent.New)
        send(DecisionsEvent.FormChanged(DecisionDraft(title = "Half in March")))
        repository.saveGate?.complete(Unit)
        idle()
        assertEquals(DecisionForm(DecisionDraft(title = "Half in March")), state.creating)
    }

    @Test
    fun `Back leaves the section`() {
        send(DecisionsEvent.Back)
        assertEquals(1, pops)
    }

    @Test
    fun `one decision fills its form, and Save sends held back and closes it`() {
        repository.list = listOf(sampleDecision().copy(held = DecisionHeld.Partly))
        val one = buildOne("d1")
        idle()
        assertEquals(DecisionHeld.Partly, one.state.value.form?.draft?.held)
        one.onEvent(
            DecisionEvent.Changed(checkNotNull(one.state.value.form).draft.copy(outcome = "March. The knee held up."))
        )
        one.onEvent(DecisionEvent.Save)
        idle()
        val (id, draft) = repository.saves.single()
        assertEquals("d1", id)
        assertEquals(DecisionHeld.Partly, draft.held)
        assertEquals("March. The knee held up.", draft.outcome)
        assertEquals(listOf<Route>(Route.Decision("d1")), closed)
    }

    @Test
    fun `one that is gone says so, and a refused save stays with the reason`() {
        val gone = buildOne("nope")
        idle()
        assertTrue(gone.state.value.decision is Loadable.Failed)
        assertNull(gone.state.value.form)
        val one = buildOne("d1")
        idle()
        repository.saveFailure = offline
        one.onEvent(DecisionEvent.Save)
        idle()
        assertEquals(offline, one.state.value.form?.error)
        assertTrue(closed.isEmpty())
    }

    @Test
    fun `what is being written survives the process, and a reload does not overwrite it`() {
        val handle = SavedStateHandle()
        val one = buildOne("d1", handle)
        idle()
        one.onEvent(DecisionEvent.Changed(DecisionDraft(title = "Edited", held = DecisionHeld.No)))
        idle()
        val again = buildOne("d1", handle)
        idle()
        assertEquals(DecisionDraft(title = "Edited", held = DecisionHeld.No), again.state.value.form?.draft)
    }

    @Test
    fun `a save in flight takes no more words`() {
        val one = buildOne("d1")
        idle()
        repository.saveGate = CompletableDeferred()
        one.onEvent(DecisionEvent.Save)
        idle()
        one.onEvent(DecisionEvent.Changed(DecisionDraft(title = "Late")))
        idle()
        assertEquals("Run the half in December or March", one.state.value.form?.draft?.title)
        repository.saveGate?.complete(Unit)
        idle()
    }
}

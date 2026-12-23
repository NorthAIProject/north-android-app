package com.fernandocorreia.khepri.feature.progress.ui.stats

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.progress.domain.model.MonthSteps
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsRange
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadBodyStats
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadMonthlyChanges
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadPlanAdherence
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadStrengthStats
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadTrainingBalance
import com.fernandocorreia.khepri.feature.progress.domain.usecase.StepMonth
import com.fernandocorreia.khepri.feature.progress.ui.CLOCK
import com.fernandocorreia.khepri.feature.progress.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.progress.ui.FakeTrainingStatsRepository
import com.fernandocorreia.khepri.feature.progress.ui.NOVEMBER
import com.fernandocorreia.khepri.feature.progress.ui.OCTOBER
import com.fernandocorreia.khepri.feature.progress.ui.WEEKS
import com.fernandocorreia.khepri.feature.progress.ui.balance
import com.fernandocorreia.khepri.feature.progress.ui.body
import com.fernandocorreia.khepri.feature.progress.ui.changes
import com.fernandocorreia.khepri.feature.progress.ui.plan
import com.fernandocorreia.khepri.feature.progress.ui.strength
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

/** Plain tests on a hand-advanced Main: `stateIn` and `viewModelScope` launches only run when the scheduler runs. */
class TrainingStatsViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeTrainingStatsRepository()
    private val navigator = FakeNavigator()
    private val bus = FakeDataChangeBus()
    private val watching = CoroutineScope(SupervisorJob())
    private val saved = SavedStateHandle()

    private val model by lazy { model(saved) }

    private fun model(saved: SavedStateHandle) =
        TrainingStatsViewModel(
            LoadMonthlyChanges(repository),
            LoadPlanAdherence(repository),
            LoadStrengthStats(repository),
            LoadTrainingBalance(repository),
            LoadBodyStats(repository),
            StepMonth(CLOCK),
            navigator,
            bus,
            saved,
        )

    private val state
        get() = model.state.value

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun watch(watched: TrainingStatsViewModel = model) {
        watching.launch(main.dispatcher) { watched.state.collect {} }
        settle()
    }

    private fun send(event: TrainingStatsEvent) {
        model.onEvent(event)
        settle()
    }

    @AfterEach fun stopWatching() = watching.cancel()

    @Test
    fun `every part loads once, strength and body over three months`() {
        watch()
        assertEquals(changes(), state.changes.value)
        assertEquals(plan(), state.plan.value)
        assertEquals(strength(), state.strength.value)
        assertEquals(balance(), state.balance.value)
        assertEquals(body(), state.body.value)
        assertEquals(listOf(StatsRange.Quarter), repository.strengthRanges)
        assertEquals(listOf(StatsRange.Quarter), repository.bodyRanges)
        assertEquals(listOf(null), repository.monthsAsked)
        assertEquals(1, repository.planRequests)
        assertEquals(1, repository.balanceRequests)
    }

    @Test
    fun `a part still loading holds back no other`() {
        repository.balanceGate = CompletableDeferred()
        watch()
        assertEquals(Loadable.Loading, state.balance.shown)
        assertEquals(plan(), state.plan.value)
        repository.balanceGate?.complete(Unit)
        settle()
        assertEquals(balance(), state.balance.value)
    }

    @Test
    fun `a part that failed leaves the others standing, and its retry asks for it alone`() {
        repository.planResult = OFFLINE
        watch()
        assertEquals(Loadable.Failed(OFFLINE.error), state.plan.shown)
        assertEquals(strength(), state.strength.value)
        repository.planResult = Outcome.Ok(plan())
        model.onEvent(TrainingStatsEvent.Retry(StatsPart.Plan))
        assertEquals(1, repository.balanceRequests)
        settle()
        assertEquals(plan(), state.plan.value)
        assertEquals(2, repository.planRequests)
        assertEquals(1, repository.balanceRequests)
        assertEquals(1, repository.strengthRanges.size)
    }

    @Test
    fun `a retry shows that it is trying`() {
        repository.balanceResult = OFFLINE
        watch()
        repository.balanceGate = CompletableDeferred()
        send(TrainingStatsEvent.Retry(StatsPart.Balance))
        assertEquals(Loadable.Loading, state.balance.shown)
    }

    @Test
    fun `a failed refresh keeps what is shown and says so once`() {
        watch()
        repository.failAll(OFFLINE)
        send(TrainingStatsEvent.Refresh)
        assertEquals(changes(), state.changes.value)
        assertEquals(balance(), state.balance.value)
        assertEquals(OFFLINE.error, state.refreshError)
        assertFalse(state.pulling)
        repository.strengthResult = Outcome.Ok(strength())
        repository.bodyResult = Outcome.Ok(body())
        repository.balanceResult = Outcome.Ok(balance())
        repository.planResult = Outcome.Ok(plan())
        repository.changesResult = { Outcome.Ok(changes()) }
        send(TrainingStatsEvent.Refresh)
        assertNull(state.refreshError)
    }

    @Test
    fun `the pull shows until every part answered`() {
        watch()
        repository.balanceGate = CompletableDeferred()
        send(TrainingStatsEvent.Refresh)
        assertTrue(state.pulling)
        repository.balanceGate?.complete(Unit)
        settle()
        assertFalse(state.pulling)
    }

    @Test
    fun `a server without any of it is one calm state, and it clears by itself`() {
        repository.failAll(MISSING)
        watch()
        assertTrue(state.isUnavailable)
        repository.strengthResult = Outcome.Ok(strength())
        send(TrainingStatsEvent.Reload)
        assertFalse(state.isUnavailable)
        assertTrue(state.plan.isMissing)
        assertEquals(strength(), state.strength.value)
    }

    @Test
    fun `reloading behind the calm state does not flash five spinners`() {
        repository.failAll(MISSING)
        watch()
        repository.balanceGate = CompletableDeferred()
        send(TrainingStatsEvent.Reload)
        assertTrue(state.isUnavailable)
    }

    @Test
    fun `one part missing on the server is missing alone`() {
        repository.bodyResult = MISSING
        watch()
        assertTrue(state.body.isMissing)
        assertFalse(state.isUnavailable)
    }

    @Test
    fun `a part gone from the server keeps what is shown and says nothing`() {
        watch()
        repository.bodyResult = MISSING
        send(TrainingStatsEvent.Refresh)
        assertEquals(body(), state.body.value)
        assertNull(state.refreshError)
    }

    @Test
    fun `the months step back and on, never past this one`() {
        watch()
        assertEquals(NOVEMBER, state.month)
        assertEquals(MonthSteps(OCTOBER, next = null), state.steps)
        send(TrainingStatsEvent.NextMonth)
        assertEquals(NOVEMBER, state.month)
        send(TrainingStatsEvent.PreviousMonth)
        assertEquals(OCTOBER, state.month)
        assertEquals(changes(OCTOBER), state.changes.value)
        assertEquals(NOVEMBER, state.steps?.next)
        send(TrainingStatsEvent.NextMonth)
        assertEquals(listOf(null, OCTOBER, NOVEMBER), repository.monthsAsked)
        assertEquals(1, repository.planRequests)
    }

    @Test
    fun `a month on its way or failed never shows another month's changes, and still steps`() {
        watch()
        repository.changesResult = { if (it == OCTOBER) OFFLINE else Outcome.Ok(changes(it ?: NOVEMBER)) }
        repository.changesGate = CompletableDeferred()
        send(TrainingStatsEvent.PreviousMonth)
        assertEquals(OCTOBER, state.month)
        assertEquals(Loadable.Loading, state.changes.shown)
        repository.changesGate?.complete(Unit)
        settle()
        assertEquals(Loadable.Failed(OFFLINE.error), state.changes.shown)
        send(TrainingStatsEvent.Retry(StatsPart.Changes))
        assertEquals(OCTOBER, repository.monthsAsked.last())
        send(TrainingStatsEvent.PreviousMonth)
        assertEquals(OCTOBER.minusMonths(1), state.changes.value?.month)
    }

    @Test
    fun `a month stepped past while loading is dropped`() {
        watch()
        val slow = CompletableDeferred<Unit>()
        repository.changesGate = slow
        send(TrainingStatsEvent.PreviousMonth)
        repository.changesGate = null
        send(TrainingStatsEvent.PreviousMonth)
        slow.complete(Unit)
        settle()
        assertEquals(OCTOBER.minusMonths(1), state.changes.value?.month)
    }

    @Test
    fun `the month and week stepped to come back after process death`() {
        watch()
        send(TrainingStatsEvent.PreviousMonth)
        send(TrainingStatsEvent.ShowWeek(WEEKS[1]))
        val revived = model(SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) }))
        watch(revived)
        assertEquals(OCTOBER, revived.state.value.month)
        assertEquals(WEEKS[1], revived.state.value.pickedWeek)
    }

    @Test
    fun `sign-out shows no failure`() {
        repository.failAll(Outcome.Err(AppError.SignedOut))
        watch()
        assertEquals(TrainingStatsUiState(), state)
        repository.planResult = Outcome.Ok(plan())
        send(TrainingStatsEvent.Reload)
        repository.failAll(Outcome.Err(AppError.SignedOut))
        send(TrainingStatsEvent.Refresh)
        assertEquals(plan(), state.plan.value)
        assertNull(state.refreshError)
    }

    @Test
    fun `appearing joins the load that is running, and a write starts it over`() {
        repository.balanceGate = CompletableDeferred()
        watch()
        send(TrainingStatsEvent.Reload)
        assertEquals(1, repository.balanceRequests)
        bus.changed(DataScope.Training)
        settle()
        assertEquals(2, repository.balanceRequests)
        bus.changed(DataScope.Social)
        settle()
        assertEquals(2, repository.balanceRequests)
    }

    @Test
    fun `a lift opens its page`() {
        watch()
        send(TrainingStatsEvent.OpenLift("barbell-squat", "Barbell Squat"))
        assertEquals(listOf<Route>(Route.LiftStats("barbell-squat", "Barbell Squat")), navigator.pushed)
    }

    private companion object {
        val OFFLINE = Outcome.Err(AppError.Network(interrupted = false))
        val MISSING = Outcome.Err(AppError.NotFound(null))
    }
}

package com.fernandocorreia.khepri.feature.progress.ui.insights

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadHealthMetrics
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadInsightsSummary
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadRecovery
import com.fernandocorreia.khepri.feature.progress.ui.FakeInsightsRepository
import com.fernandocorreia.khepri.feature.progress.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.progress.ui.WINDOWS
import com.fernandocorreia.khepri.feature.progress.ui.health
import com.fernandocorreia.khepri.feature.progress.ui.recovery
import com.fernandocorreia.khepri.feature.progress.ui.stats.failed
import com.fernandocorreia.khepri.feature.progress.ui.summary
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
class InsightsViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeInsightsRepository()
    private val navigator = FakeNavigator()
    private val bus = FakeDataChangeBus()
    private val watching = CoroutineScope(SupervisorJob())
    private val saved = SavedStateHandle()
    private val model by lazy { model(saved) }

    private fun model(saved: SavedStateHandle) =
        InsightsViewModel(
            LoadInsightsSummary(repository),
            LoadHealthMetrics(repository),
            LoadRecovery(repository),
            navigator,
            bus,
            saved,
        )

    private val state
        get() = model.state.value

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun watch(watched: InsightsViewModel = model) {
        watching.launch(main.dispatcher) { watched.state.collect {} }
        settle()
    }

    private fun send(event: InsightsEvent) {
        model.onEvent(event)
        settle()
    }

    @AfterEach fun stopWatching() = watching.cancel()

    @Test
    fun `it opens on the last seven days`() {
        watch()
        assertEquals(listOf("week"), repository.rangesAsked)
        assertEquals(summary(), state.summary.value)
        assertEquals(health(), state.health.value)
        assertEquals(recovery(), state.recovery)
        assertEquals(WINDOWS, state.windows)
        assertFalse(state.isSwitching)
    }

    @Test
    fun `another window keeps the last one on screen until it answers`() {
        watch()
        repository.summaryGates["month"] = CompletableDeferred()
        send(InsightsEvent.Choose(open = true))
        send(InsightsEvent.PickRange("month"))
        assertFalse(state.isChoosing)
        assertEquals("week", state.summary.value?.range?.key)
        assertTrue(state.isSwitching)
        repository.summaryGates.getValue("month").complete(Unit)
        settle()
        assertEquals("month", state.summary.value?.range?.key)
        assertFalse(state.isSwitching)
        assertEquals(1, repository.healthRequests)
    }

    @Test
    fun `a late answer for an old window is dropped`() {
        repository.summaryGates["month"] = CompletableDeferred()
        watch()
        send(InsightsEvent.PickRange("month"))
        send(InsightsEvent.PickRange("year"))
        repository.summaryGates.getValue("month").complete(Unit)
        settle()
        assertEquals("year", state.summary.value?.range?.key)
        assertEquals("year", state.range)
    }

    @Test
    fun `a window that fails says so, and another can still be picked`() {
        watch()
        repository.summaryResult = { if (it == "month") OFFLINE else Outcome.Ok(summary(it)) }
        send(InsightsEvent.PickRange("month"))
        assertEquals(Loadable.Failed(OFFLINE.error), state.summary.shown)
        assertEquals(WINDOWS, state.windows)
        send(InsightsEvent.PickRange("year"))
        assertEquals("year", state.summary.value?.range?.key)
    }

    @Test
    fun `picking the same window asks for nothing`() {
        watch()
        send(InsightsEvent.Choose(open = true))
        send(InsightsEvent.PickRange("week"))
        assertFalse(state.isChoosing)
        assertEquals(1, repository.rangesAsked.size)
    }

    @Test
    fun `a health failure leaves the rest of the screen, and its retry asks for it alone`() {
        repository.healthResult = OFFLINE
        watch()
        assertEquals(summary(), state.summary.value)
        assertEquals(Loadable.Failed(OFFLINE.error), state.health.shown)
        repository.healthResult = Outcome.Ok(health())
        send(InsightsEvent.RetryHealth)
        assertEquals(health(), state.health.value)
        assertEquals(1, repository.rangesAsked.size)
    }

    @Test
    fun `no fresh readings means no recovery section`() {
        repository.recoveryResult = Outcome.Ok(null)
        watch()
        assertNull(state.recovery)
    }

    @Test
    fun `a recovery that fails keeps the last one, and one that went stale clears it`() {
        watch()
        repository.recoveryResult = OFFLINE
        send(InsightsEvent.Refresh)
        assertEquals(recovery(), state.recovery)
        repository.recoveryResult = Outcome.Ok(null)
        send(InsightsEvent.Refresh)
        assertNull(state.recovery)
    }

    @Test
    fun `a failed refresh keeps the summary and says so`() {
        watch()
        repository.summaryResult = { OFFLINE }
        send(InsightsEvent.Refresh)
        assertEquals(summary(), state.summary.value)
        assertEquals(OFFLINE.error, state.summary.refreshError)
        assertFalse(state.pulling)
    }

    @Test
    fun `the window survives process death`() {
        watch()
        send(InsightsEvent.PickRange("quarter"))
        val restored = model(SavedStateHandle(mapOf("insights-range" to saved.get<String>("insights-range"))))
        watch(restored)
        assertEquals("quarter", restored.state.value.range)
        assertEquals("quarter", repository.rangesAsked.last())
    }

    @Test
    fun `signed out shows nothing`() {
        repository.summaryResult = { Outcome.Err(AppError.SignedOut) }
        repository.healthResult = Outcome.Err(AppError.SignedOut)
        watch()
        assertEquals(Loadable.Loading, state.summary.shown)
        assertEquals(Loadable.Loading, state.health.shown)
        repository.summaryResult = { Outcome.Ok(summary(it)) }
        send(InsightsEvent.Reload)
        repository.summaryResult = { Outcome.Err(AppError.SignedOut) }
        send(InsightsEvent.PickRange("month"))
        assertEquals(summary(), state.summary.value)
    }

    @Test
    fun `a write anywhere that is scored reloads every part`() {
        watch()
        bus.changed(DataScope.Nutrition)
        settle()
        assertEquals(2, repository.rangesAsked.size)
        assertEquals(2, repository.healthRequests)
        assertEquals(2, repository.recoveryRequests)
        bus.changed(DataScope.Social)
        settle()
        assertEquals(2, repository.rangesAsked.size)
    }

    @Test
    fun `a row opens its page over the window shown`() {
        watch()
        send(InsightsEvent.Open(Route.InsightMetric("steps", "week")))
        assertEquals(listOf<Route>(Route.InsightMetric("steps", "week")), navigator.pushed)
    }

    private companion object {
        val OFFLINE = Outcome.Err(AppError.Network(interrupted = false))
    }

    @Test
    fun `a write during a window's load does not pass the old one off as it when it fails`() {
        watch()
        val offline = AppError.Network(interrupted = false)
        repository.summaryGates["month"] = CompletableDeferred()
        send(InsightsEvent.PickRange("month"))
        repository.summaryResult = { Outcome.Err(offline) }
        repository.summaryGates.clear()
        bus.changed(DataScope.Day)
        main.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(failed(offline), state.summary)
        assertFalse(state.isSwitching)
    }
}

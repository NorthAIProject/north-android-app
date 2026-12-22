package com.fernandocorreia.khepri.feature.progress.ui.lift

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsRange
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadRepRecords
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadStrengthStats
import com.fernandocorreia.khepri.feature.progress.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.progress.ui.FakeTrainingStatsRepository
import com.fernandocorreia.khepri.feature.progress.ui.bench
import com.fernandocorreia.khepri.feature.progress.ui.repRecords
import com.fernandocorreia.khepri.feature.progress.ui.squat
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

class LiftStatsViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeTrainingStatsRepository()
    private val navigator = FakeNavigator()
    private val watching = CoroutineScope(SupervisorJob())
    private val route = Route.LiftStats("barbell-squat", "Barbell Squat")
    private val saved = SavedStateHandle()
    private val model by lazy { model(saved) }

    private fun model(saved: SavedStateHandle) =
        LiftStatsViewModel(
            route,
            LoadStrengthStats(repository),
            LoadRepRecords(repository),
            navigator,
            FakeDataChangeBus(),
            saved,
        )

    private val state
        get() = model.state.value

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun watch(watched: LiftStatsViewModel = model) {
        watching.launch(main.dispatcher) { watched.state.collect {} }
        settle()
    }

    private fun send(event: LiftStatsEvent) {
        model.onEvent(event)
        settle()
    }

    @AfterEach fun stopWatching() = watching.cancel()

    @Test
    fun `the page opens on three months of its lift`() {
        watch()
        assertEquals(squat, state.lift)
        assertEquals("Barbell Squat", state.name)
        assertEquals(listOf(StatsRange.Quarter), repository.strengthRanges)
    }

    @Test
    fun `a lift the server does not follow is none`() {
        repository.strengthResult = Outcome.Ok(strength(listOf(bench)))
        watch()
        assertNull(state.lift)
        assertTrue(state.strength.shown is Loadable.Content)
    }

    @Test
    fun `records are asked for when first opened and only then`() {
        watch()
        send(LiftStatsEvent.Refresh)
        assertEquals(emptyList<String>(), repository.recordsAsked)
        send(LiftStatsEvent.ToggleRecords)
        assertEquals(listOf("barbell-squat"), repository.recordsAsked)
        assertEquals(repRecords(), state.records.value)
        send(LiftStatsEvent.ToggleRecords)
        assertFalse(state.recordsOpen)
        send(LiftStatsEvent.ToggleRecords)
        assertEquals(1, repository.recordsAsked.size)
        send(LiftStatsEvent.Refresh)
        assertEquals(2, repository.recordsAsked.size)
    }

    @Test
    fun `records that failed leave the line standing and are retried alone`() {
        repository.recordsResult = OFFLINE
        watch()
        send(LiftStatsEvent.ToggleRecords)
        assertEquals(Loadable.Failed(OFFLINE.error), state.records.shown)
        assertEquals(squat, state.lift)
        repository.recordsResult = Outcome.Ok(repRecords())
        send(LiftStatsEvent.RetryRecords)
        assertEquals(repRecords(), state.records.value)
        assertEquals(1, repository.strengthRanges.size)
    }

    @Test
    fun `another window never falls back to the last one's line`() {
        watch()
        repository.strengthResult = OFFLINE
        send(LiftStatsEvent.PickRange(StatsRange.Year))
        assertEquals(Loadable.Failed(OFFLINE.error), state.strength.shown)
        assertEquals(StatsRange.Year, state.range)
        repository.strengthResult = Outcome.Ok(strength(range = StatsRange.Year))
        send(LiftStatsEvent.RetryStrength)
        assertEquals(squat, state.lift)
        assertEquals(listOf(StatsRange.Quarter, StatsRange.Year, StatsRange.Year), repository.strengthRanges)
    }

    @Test
    fun `the last window picked wins`() {
        watch()
        val slow = CompletableDeferred<Unit>()
        repository.strengthGate = slow
        repository.strengthResult = Outcome.Ok(strength(range = StatsRange.Year))
        send(LiftStatsEvent.PickRange(StatsRange.Year))
        repository.strengthGate = null
        repository.strengthResult = Outcome.Ok(strength(range = StatsRange.Month))
        send(LiftStatsEvent.PickRange(StatsRange.Month))
        slow.complete(Unit)
        settle()
        assertEquals(StatsRange.Month, state.strength.value?.range)
    }

    @Test
    fun `a failed refresh of the same window keeps the line`() {
        watch()
        repository.strengthResult = OFFLINE
        send(LiftStatsEvent.Refresh)
        assertEquals(squat, state.lift)
        assertEquals(OFFLINE.error, state.refreshError)
    }

    @Test
    fun `a server without it is calm, and sign-out shows no failure`() {
        repository.failAll(Outcome.Err(AppError.NotFound(null)))
        watch()
        assertTrue(state.isUnavailable)
        repository.failAll(Outcome.Err(AppError.SignedOut))
        send(LiftStatsEvent.PickRange(StatsRange.Year))
        assertEquals(Loadable.Loading, state.strength.shown)
    }

    @Test
    fun `the window and open records come back after process death`() {
        watch()
        send(LiftStatsEvent.PickRange(StatsRange.Year))
        send(LiftStatsEvent.ToggleRecords)
        val revived = model(SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) }))
        watch(revived)
        assertEquals(StatsRange.Year, revived.state.value.range)
        assertEquals(repRecords(), revived.state.value.records.value)
    }

    @Test
    fun `back closes this page only`() {
        watch()
        send(LiftStatsEvent.Back)
        assertEquals(listOf<Route>(route), navigator.closed)
    }

    private companion object {
        val OFFLINE = Outcome.Err(AppError.Network(interrupted = false))
    }
}

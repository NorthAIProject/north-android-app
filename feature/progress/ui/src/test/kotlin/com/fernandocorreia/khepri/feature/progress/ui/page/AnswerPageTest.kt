package com.fernandocorreia.khepri.feature.progress.ui.page

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadAreasByWeek
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadConsistency
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadMetric
import com.fernandocorreia.khepri.feature.progress.ui.FakeInsightsRepository
import com.fernandocorreia.khepri.feature.progress.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.progress.ui.areas
import com.fernandocorreia.khepri.feature.progress.ui.areas.AreasByWeekViewModel
import com.fernandocorreia.khepri.feature.progress.ui.consistency
import com.fernandocorreia.khepri.feature.progress.ui.consistency.ConsistencyViewModel
import com.fernandocorreia.khepri.feature.progress.ui.metric
import com.fernandocorreia.khepri.feature.progress.ui.metric.MetricViewModel
import com.fernandocorreia.khepri.feature.progress.ui.stats.failed
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/** The pages that are one answer, each through its own ViewModel; what they share is tested on Consistency. */
class AnswerPageTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeInsightsRepository()
    private val navigator = FakeNavigator()
    private val bus = FakeDataChangeBus()
    private val watching = CoroutineScope(SupervisorJob())
    private val offline = AppError.Network(interrupted = false)
    private val page by lazy { ConsistencyViewModel(LoadConsistency(repository), navigator, bus) }

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun <T> watch(state: StateFlow<T>) {
        watching.launch(main.dispatcher) { state.collect {} }
        settle()
    }

    private fun send(event: PageEvent) {
        page.onEvent(event)
        settle()
    }

    @AfterEach fun stopWatching() = watching.cancel()

    @Test
    fun `a metric is asked for over the window its row was in`() {
        val route = Route.InsightMetric("sleep", "month")
        val model = MetricViewModel(route, LoadMetric(repository), navigator, bus)
        watch(model.state)
        assertEquals(metric(), model.state.value.answer.value)
        assertEquals(listOf("sleep" to "month"), repository.metricsAsked)
        model.onEvent(PageEvent.Back)
        assertEquals(listOf<Route>(route), navigator.closed)
    }

    @Test
    fun `the areas by week load and close`() {
        val model = AreasByWeekViewModel(LoadAreasByWeek(repository), navigator, bus)
        watch(model.state)
        assertEquals(areas(), model.state.value.answer.value)
        model.onEvent(PageEvent.Back)
        assertEquals(listOf<Route>(Route.InsightsAreas), navigator.closed)
    }

    @Test
    fun `the page loads once on appear, joining a load already running`() {
        val gate = CompletableDeferred<Unit>().also { repository.consistencyGate = it }
        watch(page.state)
        send(PageEvent.Reload)
        gate.complete(Unit)
        settle()
        assertEquals(consistency(), page.state.value.answer.value)
        assertEquals(1, repository.consistencyRequests)
    }

    @Test
    fun `a write anywhere makes the answer old`() {
        watch(page.state)
        bus.changed(DataScope.Training)
        main.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, repository.consistencyRequests)
    }

    @Test
    fun `a failed pull keeps the page and says so`() {
        watch(page.state)
        repository.consistencyResult = Outcome.Err(offline)
        send(PageEvent.Refresh)
        assertEquals(consistency(), page.state.value.answer.value)
        assertEquals(offline, page.state.value.answer.refreshError)
        assertFalse(page.state.value.pulling)
    }

    @Test
    fun `Try Again brings a failed page back`() {
        repository.consistencyResult = Outcome.Err(offline)
        watch(page.state)
        assertEquals(failed(offline), page.state.value.answer)
        repository.consistencyResult = Outcome.Ok(consistency())
        send(PageEvent.Retry)
        assertEquals(consistency(), page.state.value.answer.value)
        assertNull(page.state.value.answer.refreshError)
    }

    @Test
    fun `signing out shows nothing`() {
        repository.consistencyResult = Outcome.Err(AppError.SignedOut)
        watch(page.state)
        assertEquals(PageUiState<Nothing>(), page.state.value)
    }

    @Test
    fun `a page opens another`() {
        watch(page.state)
        send(PageEvent.Open(Route.TrainingStats))
        assertEquals(listOf<Route>(Route.TrainingStats), navigator.pushed)
    }
}

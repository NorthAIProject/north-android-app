package com.fernandocorreia.khepri.feature.progress.ui.area

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.InsightsArea
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsRange
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadAreaPage
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadBodyStats
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadEatingHabits
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadLifting
import com.fernandocorreia.khepri.feature.progress.ui.CLOCK
import com.fernandocorreia.khepri.feature.progress.ui.FakeAccountUnits
import com.fernandocorreia.khepri.feature.progress.ui.FakeAreaPageRepository
import com.fernandocorreia.khepri.feature.progress.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.progress.ui.FakeTrainingStatsRepository
import com.fernandocorreia.khepri.feature.progress.ui.areaPage
import com.fernandocorreia.khepri.feature.progress.ui.body
import com.fernandocorreia.khepri.feature.progress.ui.eating
import com.fernandocorreia.khepri.feature.progress.ui.lifting
import com.fernandocorreia.khepri.feature.progress.ui.stats.failed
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
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

class AreaViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeAreaPageRepository()
    private val stats = FakeTrainingStatsRepository()
    private val units = FakeAccountUnits()
    private val navigator = FakeNavigator()
    private val bus = FakeDataChangeBus()
    private val watching = CoroutineScope(SupervisorJob())
    private val offline = AppError.Network(interrupted = false)

    private fun open(area: InsightsArea, range: String = "week"): AreaViewModel {
        val model =
            AreaViewModel(
                Route.InsightsPage(area, range),
                LoadAreaPage(repository),
                LoadBodyStats(stats),
                LoadLifting(repository),
                LoadEatingHabits(repository),
                units,
                navigator,
                bus,
                CLOCK,
            )
        watching.launch(main.dispatcher) { model.state.collect {} }
        settle()
        return model
    }

    private fun settle() = main.dispatcher.scheduler.advanceUntilIdle()

    @AfterEach fun stopWatching() = watching.cancel()

    @ParameterizedTest
    @EnumSource(InsightsArea::class)
    fun `every area shows its own page over the window`(area: InsightsArea) {
        val state = open(area, "month").state.value
        assertEquals(areaPage(area), state.page.value)
        assertEquals(1, repository.asked.count { it == "${area.key} month" })
    }

    @Test
    fun `body loads the weight trend beside it, over the same window`() {
        assertEquals(body(), open(InsightsArea.Body, "year").state.value.trend.value)
        assertEquals(listOf(StatsRange.Year), stats.bodyRanges)
        assertEquals(listOf("body year"), repository.asked)
    }

    @Test
    fun `a day has no trend, so three months of it are shown`() {
        open(InsightsArea.Body, "today")
        assertEquals(listOf(StatsRange.Quarter), stats.bodyRanges)
        assertNull(trendRange("today"))
    }

    @Test
    fun `training loads lifting beside it, in the account's units`() {
        units.next = true
        val state = open(InsightsArea.Training).state.value
        assertEquals(lifting(), state.lifting.value)
        assertEquals(StatsUnits.Imperial, state.units)
        assertEquals(1, units.refreshes)
        assertEquals(emptyList<StatsRange>(), stats.bodyRanges)
    }

    @Test
    fun `nutrition stands without its eating habits`() {
        repository.eatingResult = Outcome.Err(offline)
        val state = open(InsightsArea.Nutrition).state.value
        assertEquals(areaPage(InsightsArea.Nutrition), state.page.value)
        assertNull(state.eating.value)
        repository.eatingResult = Outcome.Ok(eating())
        bus.changed(DataScope.Nutrition)
        settle()
        assertEquals(2, repository.asked.count { it == "eating week" })
    }

    @Test
    fun `lifting that failed is asked for again on its own`() {
        repository.liftingResult = Outcome.Err(offline)
        val model = open(InsightsArea.Training)
        assertEquals(failed(offline), model.state.value.lifting)
        repository.liftingResult = Outcome.Ok(lifting())
        model.onEvent(AreaEvent.RetryPart)
        settle()
        assertEquals(lifting(), model.state.value.lifting.value)
        assertEquals(1, repository.asked.count { it == "training week" })
    }

    @Test
    fun `Try Again brings a failed page back`() {
        repository.pageResult = { Outcome.Err(offline) }
        val model = open(InsightsArea.Mind)
        assertEquals(failed(offline), model.state.value.page)
        repository.pageResult = { Outcome.Ok(areaPage(it)) }
        model.onEvent(AreaEvent.Retry)
        settle()
        assertEquals(areaPage(InsightsArea.Mind), model.state.value.page.value)
    }

    @Test
    fun `a failed pull keeps the page`() {
        val model = open(InsightsArea.Sleep)
        repository.pageResult = { Outcome.Err(offline) }
        model.onEvent(AreaEvent.Refresh)
        settle()
        assertEquals(areaPage(InsightsArea.Sleep), model.state.value.page.value)
        assertEquals(offline, model.state.value.page.refreshError)
    }

    @Test
    fun `it opens the pages over it and closes`() {
        val model = open(InsightsArea.Cardio)
        model.onEvent(AreaEvent.Open(Route.ActivityYear("Running")))
        model.onEvent(AreaEvent.Back)
        assertEquals(listOf<Route>(Route.ActivityYear("Running")), navigator.pushed)
        assertEquals(listOf<Route>(Route.InsightsPage(InsightsArea.Cardio, "week")), navigator.closed)
    }

    @Test
    fun `units somebody already asked for are not asked again`() {
        units.imperial.value = false
        open(InsightsArea.Training)
        assertEquals(0, units.refreshes)
    }

    @Test
    fun `a failed trend leaves the page`() {
        stats.bodyResult = Outcome.Err(offline)
        val state = open(InsightsArea.Body).state.value
        assertEquals(areaPage(InsightsArea.Body), state.page.value)
        assertEquals(failed(offline), state.trend)
    }
}

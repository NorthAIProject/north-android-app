package com.fernandocorreia.khepri.feature.progress.ui.navigation

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.InsightsArea
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.NavigationRegistry
import com.fernandocorreia.khepri.core.navigation.NavigationState
import com.fernandocorreia.khepri.core.navigation.PendingLinks
import com.fernandocorreia.khepri.core.navigation.QueuedNavigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.TabHost
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadActivityYear
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadAreaPage
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadAreasByWeek
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadBodyStats
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadConsistency
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadEatingHabits
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadHealthMetrics
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadInsightsSummary
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadLifting
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadMetric
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadMonthlyChanges
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadPlanAdherence
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadRecovery
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadRepRecords
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadStrengthStats
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadTimeline
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadTrainingBalance
import com.fernandocorreia.khepri.feature.progress.domain.usecase.StepMonth
import com.fernandocorreia.khepri.feature.progress.ui.CLOCK
import com.fernandocorreia.khepri.feature.progress.ui.FakeAccountUnits
import com.fernandocorreia.khepri.feature.progress.ui.FakeAreaPageRepository
import com.fernandocorreia.khepri.feature.progress.ui.FakeInsightsRepository
import com.fernandocorreia.khepri.feature.progress.ui.FakeTrainingStatsRepository
import com.fernandocorreia.khepri.feature.progress.ui.activity.ActivityYearViewModel
import com.fernandocorreia.khepri.feature.progress.ui.area.AreaViewModel
import com.fernandocorreia.khepri.feature.progress.ui.areas.AreasByWeekViewModel
import com.fernandocorreia.khepri.feature.progress.ui.consistency.ConsistencyViewModel
import com.fernandocorreia.khepri.feature.progress.ui.insights.InsightsViewModel
import com.fernandocorreia.khepri.feature.progress.ui.lift.LiftStatsViewModel
import com.fernandocorreia.khepri.feature.progress.ui.lifted.LiftedExerciseViewModel
import com.fernandocorreia.khepri.feature.progress.ui.metric.MetricViewModel
import com.fernandocorreia.khepri.feature.progress.ui.plan
import com.fernandocorreia.khepri.feature.progress.ui.stats.TrainingStatsViewModel
import com.fernandocorreia.khepri.feature.progress.ui.timeline.TimelineViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The Progress tab and the pages over it through the real `TabHost`, planner and ViewModels. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class ProgressTabTest {
    @get:Rule val compose = createComposeRule()

    private val repository = FakeTrainingStatsRepository()
    private val insightsRepository = FakeInsightsRepository()
    private val bus = FakeDataChangeBus()
    private val navigator =
        QueuedNavigator(
            object : PendingLinks {
                override suspend fun put(destination: AppDestination) = Unit

                override suspend fun waiting(): List<AppDestination> = emptyList()

                override suspend fun remove(destination: AppDestination) = Unit
            },
            CoroutineScope(Dispatchers.Unconfined),
        )
    private val host =
        NavigationState(
            SavedStateHandle(),
            navigator,
            object : SignedInState {
                override val account = MutableStateFlow<String?>("u1")
            },
            NavigationRegistry(),
        )
    private val insights by lazy {
        InsightsViewModel(
            LoadInsightsSummary(insightsRepository),
            LoadHealthMetrics(insightsRepository),
            LoadRecovery(insightsRepository),
            navigator,
            bus,
            SavedStateHandle(),
        )
    }
    private val stats by lazy {
        TrainingStatsViewModel(
            LoadMonthlyChanges(repository),
            LoadPlanAdherence(repository),
            LoadStrengthStats(repository),
            LoadTrainingBalance(repository),
            StepMonth(CLOCK),
            navigator,
            bus,
            SavedStateHandle(),
        )
    }
    private val lifts = mutableMapOf<Route.LiftStats, LiftStatsViewModel>()

    private fun lift(route: Route.LiftStats) =
        lifts.getOrPut(route) {
            LiftStatsViewModel(
                route,
                LoadStrengthStats(repository),
                LoadRepRecords(repository),
                navigator,
                bus,
                SavedStateHandle(),
            )
        }

    private val metrics = mutableMapOf<Route.InsightMetric, MetricViewModel>()
    private val areas by lazy { AreasByWeekViewModel(LoadAreasByWeek(insightsRepository), navigator, bus) }
    private val consistency by lazy { ConsistencyViewModel(LoadConsistency(insightsRepository), navigator, bus) }
    private val timelines = mutableMapOf<Route.InsightsTimeline, TimelineViewModel>()
    private val areaPages = FakeAreaPageRepository()
    private val units = FakeAccountUnits()
    private val areaModels = mutableMapOf<Route.InsightsPage, AreaViewModel>()
    private val years = mutableMapOf<Route.ActivityYear, ActivityYearViewModel>()
    private val exercises = mutableMapOf<Route.LiftedExercise, LiftedExerciseViewModel>()

    private fun area(route: Route.InsightsPage) =
        AreaViewModel(
            route,
            LoadAreaPage(areaPages),
            LoadBodyStats(repository),
            LoadLifting(areaPages),
            LoadEatingHabits(areaPages),
            units,
            navigator,
            bus,
            CLOCK,
        )

    private fun year(route: Route.ActivityYear) =
        ActivityYearViewModel(route, LoadActivityYear(areaPages), navigator, bus)

    private fun exercise(route: Route.LiftedExercise) =
        LiftedExerciseViewModel(route, LoadLifting(areaPages), units, navigator, bus)

    private val pages =
        InsightsPages(
            area = { areaModels.getOrPut(it) { area(it) } },
            activity = { years.getOrPut(it) { year(it) } },
            exercise = { exercises.getOrPut(it) { exercise(it) } },
            metric = { metrics.getOrPut(it) { MetricViewModel(it, LoadMetric(insightsRepository), navigator, bus) } },
            areas = { areas },
            consistency = { consistency },
            timeline = { timelines.getOrPut(it) { timeline(it) } },
        )

    private fun timeline(route: Route.InsightsTimeline) =
        TimelineViewModel(route, LoadTimeline(insightsRepository), navigator, bus, CLOCK, SavedStateHandle())

    private fun show(vararg others: EntryInstaller) {
        val entries = ProgressEntries(insights = { insights }, stats = { stats }, lift = { lift(it) }, pages = pages)
        compose.runOnIdle { host.select(AppTab.Progress) }
        ScreenshotHarness(compose).show { TabHost(host, setOf(entries, *others)) }
        compose.waitForIdle()
    }

    private fun showStats() {
        show()
        compose.onNodeWithTag("insights-training-stats").performScrollTo().performClick()
        compose.waitForIdle()
    }

    private val top: Route
        get() = compose.runOnIdle { host.stack(AppTab.Progress).last() }

    @Test
    fun `another feature's header is above the first row, once there are rows`() {
        val header =
            object : EntryInstaller {
                override val headers: Map<AppTab, @Composable () -> Unit> = mapOf(AppTab.Progress to { Text("card") })
            }
        show(header)
        val card = compose.onNodeWithText("card").assertIsDisplayed().fetchSemanticsNode().positionInRoot.y
        val rows = compose.onNodeWithTag("insights-scroll").fetchSemanticsNode().children.map { it.positionInRoot.y }
        assertEquals(rows.min(), card)
    }

    @Test
    fun `a lift opens its page, records load when opened, and Back returns`() {
        showStats()
        compose.onNodeWithTag("stats-lift-barbell-squat").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(Route.LiftStats("barbell-squat", "Barbell Squat"), top)
        compose.onNodeWithTag("lift-range-quarter").assertIsSelected()
        assertEquals(emptyList<String>(), repository.recordsAsked)
        compose.onNodeWithTag("rep-records").performScrollTo().performClick()
        compose.onNodeWithText("132.5 kg").performScrollTo().assertIsDisplayed()
        assertEquals(listOf("barbell-squat"), repository.recordsAsked)
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()
        assertEquals(Route.TrainingStats, top)
        compose.onNodeWithTag("training-stats-screen").assertIsDisplayed()
        compose.onNodeWithTag("section-back").performClick()
        compose.waitForIdle()
        assertEquals(Route.TabRoot(AppTab.Progress), top)
        compose.onNodeWithTag("insights-screen").assertIsDisplayed()
    }

    @Test
    fun `the months step on screen, and this one is the last`() {
        showStats()
        compose.onNodeWithTag("stats-month-next").assertIsNotEnabled()
        compose.onNodeWithTag("stats-month-previous").performClick()
        compose.onNodeWithText("October 2026").assertIsDisplayed()
        compose.onNodeWithTag("stats-month-next").performClick()
        compose.onNodeWithText("November 2026").assertIsDisplayed()
    }

    @Test
    fun `the weeks step on screen`() {
        showStats()
        compose.onNodeWithTag("stats-week-next").performScrollTo().performClick()
        compose.onNodeWithTag("stats-week-next").assertIsNotEnabled()
        repeat(2) { compose.onNodeWithTag("stats-week-previous").performClick() }
        compose.onNodeWithText("Week of Nov 2").assertIsDisplayed()
    }

    @Test
    fun `one part's Try Again brings it back`() {
        repository.planResult = Outcome.Err(AppError.Network(interrupted = false))
        showStats()
        repository.planResult = Outcome.Ok(plan())
        compose.onNodeWithTag("stats-plan-retry").performScrollTo().performClick()
        compose.onNodeWithText(plan().read).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `picking the tab again returns to the top and reloads`() {
        show()
        compose.onNodeWithTag("insights-spend").performScrollTo()
        val before = insightsRepository.rangesAsked.size
        compose.runOnIdle { host.select(AppTab.Progress) }
        compose.waitForIdle()
        compose.onNodeWithTag("insights-on-track").assertIsDisplayed()
        assertTrue(insightsRepository.rangesAsked.size > before)
    }

    @Test
    fun `the window is picked from the menu`() {
        show()
        compose.onNodeWithTag("insights-range").performClick()
        compose.onNodeWithText("Last 30 days").performClick()
        compose.waitForIdle()
        assertEquals("month", insightsRepository.rangesAsked.last())
        compose.onNodeWithTag("insights-health-steps").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(Route.InsightMetric("steps", "month"), top)
    }

    /** Opens the row [tag] of Insights, finds the page [screen], and comes back. */
    private fun visit(tag: String, screen: String) {
        compose.onNodeWithTag(tag).performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(screen).assertIsDisplayed()
        compose.onNodeWithTag("section-back").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("insights-screen").assertIsDisplayed()
    }

    @Test
    fun `each page with no window of its own opens and closes`() {
        show()
        visit("insights-by-week", "areas-screen")
        visit("insights-consistency", "consistency-screen")
        visit("insights-pinned-sleep", "metric-screen")
        assertEquals(setOf("sleep" to "week"), insightsRepository.metricsAsked.toSet())
    }

    @Test
    fun `the timeline is narrowed from its menu`() {
        show()
        compose.onNodeWithTag("insights-timeline").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("timeline-kind").performClick()
        compose.onNodeWithText("Meals (2)").performClick()
        compose.waitForIdle()
        assertEquals("week" to "meal", insightsRepository.timelinesAsked.last())
        compose.onNodeWithText("Meals (2)").assertIsDisplayed()
    }

    private fun open(tag: String) {
        compose.onNodeWithTag(tag).performScrollTo().performClick()
        compose.waitForIdle()
    }

    @Test
    fun `an area opens over the window, and an activity over it`() {
        show()
        open("insights-cardio")
        compose.onNodeWithTag("area-screen").assertIsDisplayed()
        open("area-kind-0")
        compose.onNodeWithTag("activity-screen").assertIsDisplayed()
        assertEquals(Route.ActivityYear("Running"), top)
        compose.onNodeWithTag("section-back").performClick()
        compose.waitForIdle()
        assertEquals(Route.InsightsPage(InsightsArea.Cardio, "week"), top)
    }

    @Test
    fun `training opens an exercise over its window, and Training Stats`() {
        show()
        open("insights-area-training")
        open("area-exercise-barbell-squat")
        compose.onNodeWithTag("exercise-window-screen").assertIsDisplayed()
        assertEquals(Route.LiftedExercise("barbell-squat", "Barbell Squat", "week"), top)
        compose.onNodeWithTag("section-back").performClick()
        compose.waitForIdle()
        open("area-training-stats")
        assertEquals(Route.TrainingStats, top)
    }
}

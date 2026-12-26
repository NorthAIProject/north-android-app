package com.fernandocorreia.khepri.feature.progress.ui.horizon

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.SharedPictures
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.NavigationRegistry
import com.fernandocorreia.khepri.core.navigation.NavigationState
import com.fernandocorreia.khepri.core.navigation.PendingLinks
import com.fernandocorreia.khepri.core.navigation.QueuedNavigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.ui.TabHost
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadHorizon
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadLiftForecast
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadRepRecords
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadStrengthStats
import com.fernandocorreia.khepri.feature.progress.ui.CLOCK
import com.fernandocorreia.khepri.feature.progress.ui.FakeTrainingStatsRepository
import com.fernandocorreia.khepri.feature.progress.ui.horizon.lift.HorizonLiftViewModel
import com.fernandocorreia.khepri.feature.progress.ui.lift.LiftStatsViewModel
import com.fernandocorreia.khepri.feature.progress.ui.navigation.HorizonPages
import com.fernandocorreia.khepri.feature.progress.ui.navigation.InsightsPages
import com.fernandocorreia.khepri.feature.progress.ui.navigation.ProgressEntries
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Horizon in the real `TabHost`: the sheet, the lift's page over it and that lift's Training Stats page. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1000dp-xhdpi")
class HorizonNavigationTest {
    @get:Rule val compose = createComposeRule()

    private val repository = FakeHorizon()
    private val stats = FakeTrainingStatsRepository()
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
    private val pictures = SharedPictures { "content://shares/${it.size}" }
    private val sheet by lazy {
        HorizonViewModel(LoadHorizon(repository), navigator, pictures, bus, SavedStateHandle())
    }
    private val lifts = mutableMapOf<Route.HorizonLift, HorizonLiftViewModel>()
    private val history = mutableMapOf<Route.LiftStats, LiftStatsViewModel>()

    private fun history(route: Route.LiftStats) =
        LiftStatsViewModel(
            route,
            LoadStrengthStats(stats),
            LoadRepRecords(stats),
            navigator,
            bus,
            SavedStateHandle(),
        )

    private fun show() {
        val entries =
            ProgressEntries(
                insights = { error("not here") },
                stats = { error("not here") },
                lift = { route -> history.getOrPut(route) { history(route) } },
                pages = InsightsPages(),
                horizon =
                    HorizonPages(
                        sheet = { sheet },
                        lift = { route ->
                            lifts.getOrPut(route) {
                                HorizonLiftViewModel(route, LoadLiftForecast(repository), navigator, bus, CLOCK)
                            }
                        },
                    ),
            )
        ScreenshotHarness(compose).show { TabHost(host, setOf(entries)) }
        compose.runOnIdle { navigator.open(AppDestination.Horizon) }
        compose.waitForIdle()
    }

    private fun tap(tag: String) {
        compose.onNodeWithTag(tag).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private val stack
        get() = host.stack(AppTab.Today).drop(1)

    @Test
    fun `a lift opens over the sheet, its history does not lead back to it, and the sheet keeps its day`() {
        show()
        compose.onNodeWithTag("horizon-day").performSemanticsAction(SemanticsActions.SetProgress) { it(5f) }
        tap("horizon-off-2")
        compose.onNodeWithTag("horizon-off-2").assertIsSelected()
        tap("horizon-forecast-barbell-squat")
        compose.onNodeWithTag("horizon-lift-chart").assertIsDisplayed()
        tap("horizon-lift-stats")
        assertEquals(listOf(Sheet.Horizon, previewLiftRoute, historyRoute), stack)
        compose.onNodeWithTag("lift-horizon").assertDoesNotExist()
        repeat(2) {
            compose.runOnIdle { navigator.pop() }
            compose.waitForIdle()
        }
        assertEquals(listOf<Route>(Sheet.Horizon), stack)
        compose.onNodeWithTag("horizon-off-2").assertIsSelected()
        val day = compose.onNodeWithTag("horizon-day").fetchSemanticsNode().config
        assertEquals("In 5 days, November 23", day.getOrNull(SemanticsProperties.StateDescription))
        tap("horizon-today")
        assertEquals(0, sheet.state.value.dayIndex)
        compose.onNodeWithTag("horizon-done").performClick()
        compose.waitForIdle()
        assertEquals(emptyList<Route>(), stack)
    }

    @Test
    fun `a lift's Training Stats page leads to its forecast, which does not lead back`() {
        show()
        compose.runOnIdle { navigator.push(Route.LiftStats("barbell-squat", "Barbell Squat")) }
        compose.waitForIdle()
        tap("lift-horizon")
        assertEquals(previewLiftRoute.copy(linksToStats = false), stack.last())
        compose.onNodeWithTag("horizon-lift-chart").assertIsDisplayed()
        compose.onNodeWithTag("horizon-lift-stats").assertDoesNotExist()
    }

    private companion object {
        val historyRoute = Route.LiftStats("barbell-squat", "Barbell Squat", linksToHorizon = false)
    }
}

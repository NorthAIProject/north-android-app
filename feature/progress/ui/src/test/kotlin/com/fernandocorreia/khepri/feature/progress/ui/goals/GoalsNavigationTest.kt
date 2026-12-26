package com.fernandocorreia.khepri.feature.progress.ui.goals

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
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
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.progress.domain.usecase.ChangeGoal
import com.fernandocorreia.khepri.feature.progress.domain.usecase.DeleteGoal
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadGoal
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadGoals
import com.fernandocorreia.khepri.feature.progress.domain.usecase.SaveGoal
import com.fernandocorreia.khepri.feature.progress.ui.CLOCK
import com.fernandocorreia.khepri.feature.progress.ui.goals.detail.GoalViewModel
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.GoalFormViewModel
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.GoalNoteViewModel
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.MilestoneViewModel
import com.fernandocorreia.khepri.feature.progress.ui.navigation.GoalPages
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

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1000dp-xhdpi")
class GoalsNavigationTest {
    @get:Rule val compose = createComposeRule()

    private val repository = FakeGoals()
    private val bus = FakeDataChangeBus()
    private val writes = immediateAccountWrites()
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
    private val changeGoal = ChangeGoal(repository, bus, writes)
    private val list by lazy { GoalsViewModel(LoadGoals(repository), navigator, CLOCK, bus) }
    private val goals = mutableMapOf<Route.Goal, GoalViewModel>()
    private val forms = mutableMapOf<Route, Any>()

    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> form(route: Route, make: () -> T): T = forms.getOrPut(route, make) as T

    private fun goal(route: Route.Goal) =
        GoalViewModel(
            route,
            LoadGoal(repository),
            changeGoal,
            DeleteGoal(repository, bus, writes),
            navigator,
            CLOCK,
            bus,
            SavedStateHandle(),
        )

    private val pages =
        GoalPages(
            list = { list },
            goal = { route -> goals.getOrPut(route) { goal(route) } },
            form = { route ->
                form(route) {
                    GoalFormViewModel(route, SaveGoal(repository, bus, writes), navigator, CLOCK, SavedStateHandle())
                }
            },
            note = { route -> form(route) { GoalNoteViewModel(route, changeGoal, navigator, SavedStateHandle()) } },
            milestone = { route ->
                form(route) { MilestoneViewModel(route, changeGoal, navigator, CLOCK, SavedStateHandle()) }
            },
        )

    private fun show(destination: AppDestination) {
        val entries =
            ProgressEntries(
                insights = { error("not here") },
                stats = { error("not here") },
                lift = { error("not here") },
                pages = InsightsPages(),
                goals = pages,
            )
        ScreenshotHarness(compose).show { TabHost(host, setOf(entries)) }
        compose.runOnIdle { navigator.open(destination) }
        compose.waitForIdle()
    }

    private fun tap(tag: String) {
        compose.onNodeWithTag(tag).performClick()
        compose.waitForIdle()
    }

    private val top: Route
        get() = compose.runOnIdle { host.stack(AppTab.More).last() }

    @Test
    fun `More's Goals opens a goal, and Back returns to the list`() {
        show(AppDestination.Section("goals"))
        compose.onNodeWithTag("goals").assertIsDisplayed()
        compose.onNodeWithTag("goal-half").performScrollTo()
        tap("goal-half")
        assertEquals(Route.Goal("half"), top)
        compose.onNodeWithTag("goal").assertIsDisplayed()
        tap("section-back")
        assertEquals(Route.Section("goals"), top)
        tap("goals-new")
        compose.onNodeWithTag("goal-form").assertIsDisplayed()
        tap("sheet-cancel")
        assertEquals(Route.Section("goals"), top)
    }

    @Test
    fun `a link opens its goal over the list, and its forms open over it`() {
        show(AppDestination.Goal("half"))
        compose.onNodeWithTag("goal").assertIsDisplayed()
        tap("goal-options")
        tap("goal-edit")
        compose.onNodeWithTag("goal-form").assertIsDisplayed()
        tap("sheet-cancel")
        tap("goal-add-note")
        assertEquals(Sheet.GoalNote("half"), top)
        tap("sheet-cancel")
        tap("milestone-sixteen-options")
        tap("milestone-edit")
        compose.onNodeWithTag("milestone-sheet").assertIsDisplayed()
        tap("sheet-cancel")
        tap("goal-options")
        tap("goal-delete")
        tap("goal-delete-confirm")
        assertEquals(Route.Section("goals"), top)
        assertEquals(listOf<Any>("delete half"), repository.sent)
    }
}

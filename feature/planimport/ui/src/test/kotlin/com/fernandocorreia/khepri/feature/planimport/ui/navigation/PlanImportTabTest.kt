package com.fernandocorreia.khepri.feature.planimport.ui.navigation

import android.view.View
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.Outcome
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
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanDrafts
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanSource
import com.fernandocorreia.khepri.feature.planimport.ui.PlanImportHarness
import com.fernandocorreia.khepri.feature.planimport.ui.root.PlanRootViewModel
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.PlanImportEvent
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.PlanImportViewModel
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.previewMeal
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.previewWorkout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The two stand-in screens and the sheet over them, through the real `TabHost`, planner and ViewModels. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class PlanImportTabTest {
    @get:Rule val compose = createComposeRule()

    private val harness = PlanImportHarness(FakeDataChangeBus())
    private val repository = harness.repository
    private val navigator =
        QueuedNavigator(
            object : PendingLinks {
                override suspend fun put(destination: AppDestination) = Unit

                override suspend fun take(): List<AppDestination> = emptyList()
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
    private val root by lazy { PlanRootViewModel(harness.savedPlans, navigator) }
    private var sheet: PlanImportViewModel? = null
    private var sheetView: View? = null

    private fun show(tab: AppTab = AppTab.Training) {
        val entries =
            PlanImportEntries(
                sheet = { route ->
                    sheetView = LocalView.current
                    sheet
                        ?: PlanImportViewModel(route, harness.actions, navigator, SavedStateHandle()).also {
                            sheet = it
                        }
                },
                root = { root },
            )
        compose.runOnIdle { host.select(tab) }
        ScreenshotHarness(compose).show { TabHost(host, setOf(entries)) }
        compose.waitForIdle()
    }

    private fun openAndPick() {
        compose.onNodeWithTag("import-a-plan").performClick()
        compose.waitForIdle()
        val source = PlanSource("content://plan", PlanSource.Kind.File)
        compose.runOnIdle { checkNotNull(sheet).onEvent(PlanImportEvent.Picked(source)) }
        compose.waitForIdle()
    }

    private fun pressBack() {
        compose.runOnUiThread {
            checkNotNull(sheetView?.rootView?.findViewTreeOnBackPressedDispatcherOwner())
                .onBackPressedDispatcher
                .onBackPressed()
        }
        compose.waitForIdle()
    }

    private fun scrollTo(tag: String) = compose.onNodeWithTag("import-list").performScrollToNode(hasTestTag(tag))

    private val top: Route
        get() = compose.runOnIdle { host.stack(host.selected).last() }

    @Test
    fun `a workout imported from Training is confirmed there by name`() {
        repository.parseResult = Outcome.Ok(PlanDrafts(workout = previewWorkout))
        show()
        compose.onNodeWithTag("training-root").assertIsDisplayed()
        openAndPick()
        compose.onNodeWithTag("import-save").assertIsNotEnabled()
        scrollTo("import-weekday-1")
        compose.onNodeWithTag("import-weekday-1").performClick()
        compose.onNodeWithTag("import-weekday-1-friday").performClick()
        scrollTo("import-plan-name")
        compose.onNodeWithTag("import-plan-name").performTextReplacement("Autumn block")
        compose.onNodeWithTag("import-save").performClick()
        compose.waitForIdle()
        assertEquals(listOf("Monday", "Friday"), repository.workouts.single().days.map { it.weekday })
        assertEquals(Route.TabRoot(AppTab.Training), top)
        compose.onNodeWithText("Workout plan “Autumn block” is saved.").assertIsDisplayed()
    }

    @Test
    fun `Back closes the start, and asks over a draft`() {
        show()
        compose.onNodeWithTag("import-a-plan").performClick()
        compose.waitForIdle()
        assertEquals("workout", (top as Sheet.PlanImport).expecting.name.lowercase())
        pressBack()
        assertEquals(Route.TabRoot(AppTab.Training), top)
        openAndPick()
        pressBack()
        compose.onNodeWithTag("import-keep").performClick()
        compose.onNodeWithTag("import-plan-name").assertIsDisplayed()
        pressBack()
        compose.onNodeWithTag("import-discard").performClick()
        compose.waitForIdle()
        assertEquals(Route.TabRoot(AppTab.Training), top)
    }

    @Test
    fun `grams show what is typed, then what the server makes of them`() {
        val food = previewMeal.days[0].meals[0].foods[0]
        val day = MealDraft.Day("Day 1", listOf(MealDraft.Meal("Lunch", listOf(food))), weekday = 1)
        repository.parseResult = Outcome.Ok(PlanDrafts(meal = previewMeal.copy(days = listOf(day))))
        repository.previewResult = { Outcome.Ok(it.copy(days = listOf(day))) }
        show()
        openAndPick()
        scrollTo("import-grams")
        val grams = compose.onNodeWithTag("import-grams")
        grams.performTextReplacement("")
        grams.performTextInput("12.")
        grams.assertTextContains("12.")
        grams.performTextReplacement("")
        grams.assertTextContains("")
        assertEquals("nothing is asked while it is blank", 0, repository.previews.size)
        // The cursor goes elsewhere: the server works it out again from the file's amount.
        scrollTo("import-meal-name")
        compose.onNodeWithTag("import-meal-name").performTextReplacement("Almoço")
        compose.waitForIdle()
        scrollTo("import-grams")
        compose.onNodeWithTag("import-grams").assertTextContains("150")
    }

    @Test
    fun `Nutrition opens from its link with Back, and expects a meal plan`() {
        show(AppTab.More)
        compose.runOnIdle { navigator.open(AppDestination.Section("nutrition")) }
        compose.waitForIdle()
        compose.onNodeWithTag("nutrition-root").assertIsDisplayed()
        compose.onNodeWithTag("import-a-plan").performClick()
        compose.waitForIdle()
        assertEquals("meal", (top as Sheet.PlanImport).expecting.name.lowercase())
        pressBack()
        compose.onNodeWithTag("section-back").performClick()
        compose.waitForIdle()
        assertEquals(Route.TabRoot(AppTab.More), top)
    }
}

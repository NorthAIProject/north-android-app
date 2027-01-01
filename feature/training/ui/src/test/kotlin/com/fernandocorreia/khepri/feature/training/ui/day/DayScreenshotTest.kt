package com.fernandocorreia.khepri.feature.training.ui.day

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.training.domain.model.PlanDay
import com.fernandocorreia.khepri.feature.training.domain.model.PlanExercise
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingNotice
import com.fernandocorreia.khepri.feature.training.ui.artwork
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h1200dp-xhdpi")
class DayScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val events = mutableListOf<DayEvent>()
    private val day =
        PlanDay(
            "Monday",
            "Lower body",
            listOf(
                PlanExercise(
                    "Goblet squat",
                    sets = 3,
                    reps = "8-12",
                    restSeconds = 90,
                    load = "20 kg",
                    formCues =
                        "Elbows inside the knees at the bottom, chest tall, and push the floor away as you stand.",
                    catalogSlug = "goblet-squat",
                    hasArt = true,
                ),
                PlanExercise("Hip thrust", sets = 3, reps = "", restSeconds = 0, catalogSlug = "hip-thrust"),
                PlanExercise("Farmer's walk from a file", sets = 0, reps = "", restSeconds = 60),
            ),
            startTime = LocalTime.of(7, 30),
        )
    private val page =
        DayPage.Content(
            "plan-1",
            "Strength, 3 days",
            "Monday",
            day,
            isFollowed = true,
            usualStart = LocalTime.of(18, 0),
            week = InWeek.Open(LocalDate.of(2026, 12, 21)),
        )
    private var state by mutableStateOf(DayUiState(page, art = mapOf("goblet-squat" to artwork), reminderLead = 15))

    private fun show() = shots.show { DayContent(state, { events += it }) }

    @Test
    fun `a day of the plan`() {
        show()
        shots.capture("day_content")
        shots.appearance = Appearance.Dark
        shots.capture("day_content_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.fontScale = 2f
        shots.capture("day_content_2x_pt_pt")
    }

    @Test
    fun `another plan's day, a day being edited, and an empty one`() {
        state = state.copy(page = page.copy(isFollowed = false, week = InWeek.Completed))
        show()
        shots.capture("day_other_plan")
        state = state.copy(page = page, isEditing = true, notice = TrainingNotice.ChangedElsewhere)
        compose.onNodeWithTag("day-saving").assertExists()
        compose.onNodeWithTag("add-exercise").assertIsNotEnabled()
        compose.onNodeWithTag("start-time").assertIsNotEnabled()
        state = DayUiState(page.copy(day = day.copy(exercises = emptyList(), startTime = null), week = null))
        shots.capture("day_empty")
        compose.onNodeWithTag("start-workout").assertIsNotEnabled()
    }

    @Test
    fun `loading, failed and gone`() {
        state = DayUiState()
        show()
        shots.capture("day_loading")
        state = DayUiState(DayPage.Failed(AppError.Network(interrupted = false)))
        shots.capture("day_failed")
        state = DayUiState(DayPage.Gone)
        shots.capture("day_gone")
    }

    @Test
    fun `the menu, its order, and what each item asks for`() {
        show()
        // Not a tap: its ripple would still be fading in the picture.
        compose.onNodeWithTag("exercise-options-1").performSemanticsAction(SemanticsActions.OnClick)
        shots.captureScreen("day_menu")
        compose.onNodeWithTag("exercise-up").performClick()
        compose.onNodeWithTag("exercise-options-0").performClick()
        compose.onNodeWithTag("exercise-up").assertDoesNotExist()
        compose.onNodeWithTag("exercise-prescribe").performClick()
        compose.onNodeWithTag("exercise-options-2").performClick()
        compose.onNodeWithTag("exercise-down").assertDoesNotExist()
        compose.onNodeWithTag("exercise-remove").performClick()
        compose.onNodeWithText("Hip thrust").performClick()
        val wanted = listOf(DayEvent.Move(1, up = true), DayEvent.Prescribe(0), DayEvent.Remove(2))
        assertEquals(
            listOf(DayEvent.WantArt("goblet-squat")) + wanted + DayEvent.Open("hip-thrust"),
            events,
        )
    }

    @Test
    fun `a swipe swaps or removes, and the row settles again`() {
        show()
        events.clear()
        compose.onNodeWithTag("exercise-1").performTouchInput { swipeRight() }
        compose.waitForIdle()
        compose.onNodeWithTag("exercise-1").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(listOf(DayEvent.Swap(1), DayEvent.Remove(1)), events)
        compose.onNodeWithText("Hip thrust").performClick()
        assertEquals(DayEvent.Open("hip-thrust"), events.last())
    }

    @Test
    fun `under the start time, what the phone will do about it`() {
        show()
        compose.onNodeWithText("15 minutes before", substring = true).assertExists()
        state = state.copy(reminderLead = 0)
        compose.onNodeWithText("You'll get a reminder at the start time", substring = true).assertExists()
        state = state.copy(page = page.copy(day = day.copy(startTime = null)))
        compose.onNodeWithText("your phone reminds you", substring = true).assertExists()
        state = state.copy(reminderLead = null)
        compose.onNodeWithText("remind", substring = true).assertDoesNotExist()
    }

    @Test
    fun `a new start time begins at the usual one`() {
        state = DayUiState(page.copy(day = day.copy(startTime = null)))
        show()
        compose.onNodeWithTag("start-time").performClick()
        state = DayUiState(page)
        compose.onNodeWithTag("start-time").performClick()
        compose.onNodeWithTag("starts-at").performClick()
        compose.onNodeWithTag("time-dialog-ok").performClick()
        val starts = events.filterIsInstance<DayEvent.StartAt>()
        // OK on the time it already has changes nothing.
        assertEquals(listOf(DayEvent.StartAt(LocalTime.of(18, 0)), DayEvent.StartAt(null)), starts)
    }
}

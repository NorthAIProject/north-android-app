package com.fernandocorreia.khepri.feature.progress.ui.goals

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.progress.ui.goals.detail.GoalContent
import com.fernandocorreia.khepri.feature.progress.ui.goals.detail.GoalOverlay
import com.fernandocorreia.khepri.feature.progress.ui.goals.detail.GoalPart
import com.fernandocorreia.khepri.feature.progress.ui.goals.detail.GoalRefusal
import com.fernandocorreia.khepri.feature.progress.ui.goals.detail.GoalUiState
import com.fernandocorreia.khepri.feature.progress.ui.goals.detail.previewGoal
import com.fernandocorreia.khepri.feature.progress.ui.goals.detail.previewGoalNow
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.DayChoice
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.GoalFormContent
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.GoalFormUiState
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.GoalNoteContent
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.GoalNoteUiState
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.MilestoneContent
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.MilestoneUiState
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.previewGoalForm
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GoalsScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val offline = AppError.Network(interrupted = false)

    /** Light, dark, then large Portuguese text. */
    private fun everyVariant(name: String) {
        shots.capture(name)
        shots.appearance = Appearance.Dark
        shots.capture("${name}_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.fontScale = 2f
        shots.capture("${name}_2x_pt_pt")
        shots.language = "en"
        shots.fontScale = 1f
    }

    private fun sheet(content: @Composable () -> Unit) = shots.show {
        Surface(color = KhepriTheme.colors.card, contentColor = KhepriTheme.colors.cardForeground, content = content)
    }

    @Test
    @Config(qualifiers = "w360dp-h1000dp-xhdpi")
    fun `the list, empty, waiting and failed`() {
        var state by mutableStateOf(GoalsUiState(PageState(Loadable.Content(previewGoals))))
        shots.show { GoalsContent(state, onEvent = {}) }
        everyVariant("goals")
        state = GoalsUiState(PageState(Loadable.Content(emptyList())))
        everyVariant("goals_empty")
        state = GoalsUiState()
        shots.capture("goals_loading")
        state = GoalsUiState(PageState(Loadable.Failed(offline)))
        shots.capture("goals_failed")
    }

    @Test
    @Config(qualifiers = "w360dp-h1300dp-xhdpi")
    fun `one goal, bare, waiting, failed and refused`() {
        val full = GoalUiState(PageState(Loadable.Content(previewGoal)), now = previewGoalNow)
        var state by mutableStateOf(full)
        shots.show { GoalContent(state, onEvent = {}) }
        everyVariant("goal")
        compose.onNodeWithTag("goal-add-note").performScrollTo()
        state =
            GoalUiState(
                PageState(
                    Loadable.Content(
                        previewGoal.copy(
                            goal = previewGoals.last(),
                            motivation = "",
                            success = "",
                            milestones = emptyList(),
                            notes = emptyList(),
                        )
                    )
                )
            )
        shots.capture("goal_bare")
        state = GoalUiState()
        shots.capture("goal_loading")
        state = GoalUiState(PageState(Loadable.Failed(offline)))
        shots.capture("goal_failed")
        state =
            full.copy(
                milestone = "Run 21 km",
                pending = setOf("sixteen"),
                refusal = GoalRefusal(GoalPart.Milestones, offline),
            )
        shots.capture("goal_refused")
    }

    @Test
    @Config(qualifiers = "w360dp-h900dp-xhdpi")
    fun `what stands open over a goal`() {
        val full = GoalUiState(PageState(Loadable.Content(previewGoal)), now = previewGoalNow)
        var state by mutableStateOf(full.copy(overlay = GoalOverlay.Options))
        shots.show { GoalContent(state, onEvent = {}) }
        shots.captureScreen("goal_options")
        state = full.copy(overlay = GoalOverlay.Status)
        shots.captureScreen("goal_status")
        state = full.copy(overlay = GoalOverlay.Delete)
        shots.captureScreen("goal_delete")
    }

    @Test
    @Config(qualifiers = "w360dp-h900dp-xhdpi")
    fun `the goal form, new and refused`() {
        var state by mutableStateOf(previewGoalForm.copy(isNew = false, success = "Finish under 2:10."))
        sheet { GoalFormContent(state, onEvent = {}) }
        everyVariant("goal_form")
        state =
            GoalFormUiState(
                deadline = DayChoice(on = false, previewGoalForm.earliest),
                earliest = previewGoalForm.earliest,
            )
        shots.capture("goal_form_new")
        state = previewGoalForm.copy(error = AppError.FieldValidation("That date has already passed.", emptyMap()))
        shots.capture("goal_form_refused")
    }

    @Test
    @Config(qualifiers = "w360dp-h700dp-xhdpi")
    fun `the note form`() {
        var state by mutableStateOf(GoalNoteUiState("Ran 12 km, felt easy.", saysProgress = true, progress = 40))
        sheet { GoalNoteContent(state, onEvent = {}) }
        everyVariant("goal_note")
        state = GoalNoteUiState()
        shots.capture("goal_note_new")
    }

    @Test
    @Config(qualifiers = "w360dp-h500dp-xhdpi")
    fun `the milestone form`() {
        sheet {
            MilestoneContent(
                MilestoneUiState("Run 16 km", DayChoice(on = true, LocalDate.of(2026, 11, 1))),
                onEvent = {},
            )
        }
        everyVariant("milestone_form")
    }
}

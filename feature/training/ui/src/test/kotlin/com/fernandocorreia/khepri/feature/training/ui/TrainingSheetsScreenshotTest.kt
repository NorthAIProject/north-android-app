package com.fernandocorreia.khepri.feature.training.ui

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.training.domain.model.PlanSummary
import com.fernandocorreia.khepri.feature.training.domain.model.PlanSummaryDay
import com.fernandocorreia.khepri.feature.training.domain.model.SessionChoice
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingIntake
import com.fernandocorreia.khepri.feature.training.domain.model.Week
import com.fernandocorreia.khepri.feature.training.ui.intake.IntakeContent
import com.fernandocorreia.khepri.feature.training.ui.intake.IntakeUiState
import com.fernandocorreia.khepri.feature.training.ui.markdone.MarkDoneContent
import com.fernandocorreia.khepri.feature.training.ui.markdone.MarkDoneUiState
import com.fernandocorreia.khepri.feature.training.ui.picker.PickerContent
import com.fernandocorreia.khepri.feature.training.ui.picker.PickerUiState
import com.fernandocorreia.khepri.feature.training.ui.prescription.PrescriptionContent
import com.fernandocorreia.khepri.feature.training.ui.prescription.PrescriptionUiState
import com.fernandocorreia.khepri.feature.training.ui.week.WeekEditorContent
import com.fernandocorreia.khepri.feature.training.ui.week.WeekEditorEvent
import com.fernandocorreia.khepri.feature.training.ui.week.WeekEditorUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class TrainingSheetsScreenshotTest {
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

    @Test
    fun `the exercise picker`() {
        val rows =
            listOf(listing("push-up", "Push-Up", hasArt = true), listing("row", "Bent-Over Row, chest supported"))
        var state by mutableStateOf(PickerUiState(suggested = rows, art = mapOf("push-up" to artwork)))
        shots.show { OnBackground { PickerContent(state, onEvent = {}) } }
        everyVariant("picker")
        state = PickerUiState(isSwap = true, query = "zzz", found = emptyList())
        shots.capture("picker_nothing")
        state = PickerUiState(error = offline)
        shots.capture("picker_failed")
    }

    @Test
    fun `sets, reps and rest`() {
        var state by mutableStateOf(PrescriptionUiState("Goblet squat", 3, "8-12", 90, isLoaded = true))
        shots.show { OnBackground { PrescriptionContent(state, onEvent = {}) } }
        everyVariant("prescription")
        state = state.copy(reps = " ")
        compose.onNodeWithTag("sheet-save").assertIsNotEnabled()
    }

    @Test
    @Config(qualifiers = "w360dp-h1000dp-xhdpi")
    fun `the week editor`() {
        val running = PlanSummary("plan-2", "Running base", listOf(PlanSummaryDay("Monday", "Easy run and core")))
        val strong =
            PlanSummary("plan-1", "Strength, 3 days", strength.days.map { PlanSummaryDay(it.weekday, it.focus) })
        val events = mutableListOf<WeekEditorEvent>()
        val editor =
            WeekEditorUiState(
                plans = listOf(strong, running),
                sourceId = "plan-1",
                weekdays = setOf("Monday", "Thursday", "Saturday"),
                count = 3,
                pinned = mapOf("Saturday" to SessionChoice("plan-2", 0)),
                week = thisWeek,
                matching = listOf(PlanSummary("plan-3", "Swim", running.days)),
                asking = false,
            )
        var state by mutableStateOf(editor)
        shots.show { OnBackground { WeekEditorContent(state, onEvent = { events += it }) } }
        everyVariant("week")
        compose.onNodeWithTag("weekday-monday").assertIsNotEnabled()
        // Not taps: a ripple would still be fading in the pictures.
        compose.onNodeWithTag("weekday-sunday").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("session-thursday").performSemanticsAction(SemanticsActions.OnClick)
        shots.captureScreen("week_menu")
        compose.onNodeWithTag("session-thursday-4").performSemanticsAction(SemanticsActions.OnClick)
        val wanted =
            listOf(WeekEditorEvent.Toggle("Sunday"), WeekEditorEvent.Pin("Thursday", SessionChoice("plan-2", 0)))
        assertEquals(wanted, events)
        state = editor.copy(weekdays = emptySet(), count = 0, week = Week(custom = true, emptyList()), error = offline)
        shots.capture("week_rest")
        state = WeekEditorUiState(next = true)
        shots.capture("week_loading")
        state = WeekEditorUiState(asking = false, error = offline)
        shots.capture("week_failed")
        compose.onNodeWithTag("sheet-save").assertIsNotEnabled()
    }

    @Test
    @Config(qualifiers = "w360dp-h1700dp-xhdpi")
    fun `a new plan`() {
        val form =
            TrainingIntake(
                goal = "Run a 10k without stopping, and feel strong doing it.",
                experience = "returning",
                daysPerWeek = 3,
                sessionMinutes = 45,
                equipment = setOf("dumbbell", "bench"),
            )
        var state by mutableStateOf(IntakeUiState(form))
        shots.show { OnBackground { IntakeContent(state, onEvent = {}) } }
        everyVariant("intake")
        state = IntakeUiState(form.copy(weekdays = setOf("Monday", "Friday")), error = offline)
        shots.capture("intake_days_failed")
        compose.onNodeWithTag("intake-days").assertIsNotEnabled()
        state = IntakeUiState(form.copy(goal = " "))
        compose.onNodeWithTag("sheet-save").assertIsNotEnabled()
        state = IntakeUiState(form, creating = true)
        shots.capture("intake_building")
    }

    @Test
    fun `mark as done`() {
        var state by mutableStateOf(MarkDoneUiState())
        shots.show { OnBackground { MarkDoneContent(state, onEvent = {}) } }
        everyVariant("mark_done")
        state = MarkDoneUiState(45, error = offline)
        shots.capture("mark_done_failed")
    }
}

@Composable
internal fun OnBackground(content: @Composable () -> Unit) {
    Surface(
        color = KhepriTheme.colors.card,
        contentColor = KhepriTheme.colors.cardForeground,
        content = content,
    )
}

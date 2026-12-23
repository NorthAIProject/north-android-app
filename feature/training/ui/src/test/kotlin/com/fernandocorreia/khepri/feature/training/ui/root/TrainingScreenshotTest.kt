package com.fernandocorreia.khepri.feature.training.ui.root

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.Staleness
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingNotice
import com.fernandocorreia.khepri.feature.training.domain.model.Week
import com.fernandocorreia.khepri.feature.training.ui.training
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h1400dp-xhdpi")
class TrainingScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private var state by mutableStateOf(TrainingUiState())
    private val events = mutableListOf<TrainingEvent>()

    private fun show() = shots.show { TrainingContent(state, { events += it }) }

    @Test
    fun `a plan with its week`() {
        state = TrainingUiState(Loadable.Content(training))
        show()
        shots.capture("training_content")
        shots.appearance = Appearance.Dark
        shots.capture("training_content_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.capture("training_content_pt_pt")
        shots.fontScale = 2f
        shots.capture("training_content_2x_pt_pt")
    }

    @Test
    fun `a stale plan after an edit elsewhere, with a rest week or none`() {
        val today = LocalDate.of(2026, 12, 23)
        val stale = Staleness(offline = true, Instant.parse("2026-12-23T08:15:00Z"), today, ZoneOffset.UTC)
        val rest = training.copy(week = Week(custom = false, emptyList()), notice = TrainingNotice.ChangedElsewhere)
        state = TrainingUiState(Loadable.Content(rest), stale)
        show()
        shots.capture("training_rest_week")
        // An imported plan has no number of weeks.
        state =
            TrainingUiState(Loadable.Content(training.copy(plan = training.plan?.copy(weeksTotal = 0), week = null)))
        shots.capture("training_no_week")
    }

    @Test
    fun `empty, failed and loading`() {
        state = TrainingUiState(Loadable.Content(Training(plan = null)))
        show()
        shots.capture("training_empty")
        shots.fontScale = 2f
        shots.language = "pt-PT"
        shots.capture("training_empty_2x_pt_pt")
        shots.fontScale = 1f
        shots.language = "en"
        state = TrainingUiState(Loadable.Failed(AppError.Network(interrupted = false)))
        shots.capture("training_failed")
        state = TrainingUiState()
        shots.capture("training_loading")
    }

    @Test
    fun `Follow Another Plan opens the plans in the menu, and is there only with one to follow`() {
        state = TrainingUiState(Loadable.Content(training))
        show()
        // Not a tap: its ripple would still be fading in the picture.
        compose.onNodeWithTag("training-options").performSemanticsAction(SemanticsActions.OnClick)
        shots.captureScreen("training_menu")
        compose.onNodeWithTag("menu-follow").performClick()
        compose.onNodeWithTag("follow-plan-0").performClick()
        assertEquals(listOf<TrainingEvent>(TrainingEvent.Follow("plan-2")), events)
        state = TrainingUiState(Loadable.Content(training.copy(otherPlans = emptyList())))
        compose.onNodeWithTag("training-options").performClick()
        compose.onNodeWithTag("menu-follow").assertDoesNotExist()
        compose.onNodeWithTag("menu-new-plan").performClick()
        assertEquals(TrainingEvent.NewPlan, events.last())
    }

    @Test
    fun `each session and day opens its own`() {
        state = TrainingUiState(Loadable.Content(training))
        show()
        compose.onNodeWithTag("week-session-2").performClick()
        compose.onNodeWithTag("plan-day-1").performClick()
        compose.onNodeWithTag("change-week").performClick()
        val session = checkNotNull(training.week).sessions[2]
        assertEquals(
            listOf(TrainingEvent.OpenSession(session), TrainingEvent.OpenDay(1), TrainingEvent.EditWeek),
            events,
        )
    }
}

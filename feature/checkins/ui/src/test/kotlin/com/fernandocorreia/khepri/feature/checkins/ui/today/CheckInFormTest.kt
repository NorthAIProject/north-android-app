package com.fernandocorreia.khepri.feature.checkins.ui.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.checkins.ui.created
import com.fernandocorreia.khepri.feature.checkins.ui.filed
import com.fernandocorreia.khepri.feature.checkins.ui.goals
import com.fernandocorreia.khepri.feature.checkins.ui.note
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The form's controls: selectable groups with the iOS tags, 48 dp targets, and the events they send. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class CheckInFormTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val sent = mutableListOf<CheckInEvent>()

    private fun show(state: CheckInUiState) = shots.show { CheckInContent(state, onEvent = { sent += it }) }

    private val form =
        CheckInUiState(page = Loadable.Content(CheckInPage(null, goals)), draft = CheckInDraft(mood = 4, stress = 2))

    @Test
    fun `the scales are selectable groups with 48 dp numbers`() {
        show(form)
        compose.onNodeWithTag("check-in-mood-4").assertIsSelected()
        compose.onNodeWithTag("check-in-mood-3").assertIsNotSelected().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("check-in-sleep-quality-1").assertIsNotSelected()
        compose
            .onNodeWithTag("check-in-energy-3")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Energy, 3")))
        compose.onNodeWithTag("check-in-mood-5").performClick()
        compose.onNodeWithTag("check-in-energy-1").performClick()
        compose.onNodeWithTag("check-in-stress-clear").performClick()
        assertEquals(
            listOf(CheckInEvent.MoodChanged(5), CheckInEvent.EnergyChanged(1), CheckInEvent.StressChanged(null)),
            sent,
        )
        compose.onNodeWithTag("check-in-sleep-quality-clear").assertDoesNotExist()
    }

    @Test
    fun `the goal picker offers None and each goal, and Save saves`() {
        show(form)
        compose.onNodeWithTag("check-ins-scroll").performScrollToNode(hasTestTag("check-in-save"))
        compose.onNodeWithTag("check-in-goal").performClick()
        compose.onNodeWithTag("check-in-goal-g2").performClick()
        compose.onNodeWithTag("check-in-goal").performClick()
        compose.onNodeWithTag("check-in-goal-none").performClick()
        compose.onNodeWithTag("check-in-save").performClick()
        assertEquals(
            listOf(CheckInEvent.GoalChanged("g2"), CheckInEvent.GoalChanged(null), CheckInEvent.Save),
            sent,
        )
    }

    @Test
    fun `today's check-in offers Edit, and only a written note opens the coach`() {
        var state by
            mutableStateOf(
                CheckInUiState(
                    page = Loadable.Content(CheckInPage(filed, goals)),
                    celebration = created.celebration,
                    reply = ReplyState.Pending,
                )
            )
        shots.show { CheckInContent(state, onEvent = { sent += it }) }
        compose.onNodeWithTag("check-in-mood-1").assertDoesNotExist()
        compose.onNodeWithTag("check-in-celebration").assertExists()
        compose.onNodeWithTag("check-in-reply").performClick()
        state = state.copy(reply = ReplyState.Shown(note))
        compose.onNodeWithTag("check-in-reply").performClick()
        compose.onNodeWithTag("check-in-edit").performClick()
        assertEquals(listOf(CheckInEvent.OpenCoach, CheckInEvent.Edit), sent)
    }
}

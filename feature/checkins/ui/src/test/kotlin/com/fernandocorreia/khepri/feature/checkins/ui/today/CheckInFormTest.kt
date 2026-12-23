package com.fernandocorreia.khepri.feature.checkins.ui.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInStreak
import com.fernandocorreia.khepri.feature.checkins.ui.created
import com.fernandocorreia.khepri.feature.checkins.ui.filed
import com.fernandocorreia.khepri.feature.checkins.ui.goals
import com.fernandocorreia.khepri.feature.checkins.ui.note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The form's controls: selectable groups with the iOS tags, 48 dp targets, what TalkBack reads, and their events. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class CheckInFormTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val sent = mutableListOf<CheckInEvent>()

    private fun show(state: CheckInUiState) = shots.show { CheckInContent(state, onEvent = { sent += it }) }

    private fun described(text: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(text))

    /** Enough earlier days that the page still scrolls once the form is gone. */
    private val manyEarlier = List(size = 14) { filed.copy(id = "earlier-$it") }

    private val form =
        CheckInUiState(page = Loadable.Content(CheckInPage(null, goals)), draft = CheckInDraft(mood = 4, stress = 2))

    @Test
    fun `the scales are selectable groups with 48 dp numbers, each read with its place on the scale`() {
        show(form)
        compose.onNodeWithTag("check-in-mood-4").assertIsSelected().assert(described("Mood, 4 of 5"))
        compose.onNodeWithTag("check-in-mood-3").assertIsNotSelected().assertHeightIsAtLeast(48.dp)
        compose
            .onNodeWithTag("check-in-sleep-quality-1")
            .assertIsNotSelected()
            .assert(described("Sleep quality, 1 of 5"))
        compose.onNodeWithTag("check-in-energy-3").assert(described("Energy, 3 of 5"))
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription)).assertCountEquals(0)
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
        var state by mutableStateOf(form)
        shots.show {
            CheckInContent(
                state,
                onEvent = { event ->
                    sent += event
                    if (event is CheckInEvent.GoalMenu) state = state.copy(goalMenuOpen = event.open)
                    if (event is CheckInEvent.GoalChanged) state = state.copy(goalMenuOpen = false)
                },
            )
        }
        compose.onNodeWithTag("check-ins-scroll").performScrollToNode(hasTestTag("check-in-save"))
        compose.onNodeWithTag("check-in-goal").performClick()
        compose.onNodeWithTag("check-in-goal-g2").performClick()
        compose.onNodeWithTag("check-in-goal").performClick()
        compose.onNodeWithTag("check-in-goal-none").performClick()
        compose.onNodeWithTag("check-in-save").performClick()
        assertEquals(
            listOf(
                CheckInEvent.GoalMenu(true),
                CheckInEvent.GoalChanged("g2"),
                CheckInEvent.GoalMenu(true),
                CheckInEvent.GoalChanged(null),
                CheckInEvent.Save,
            ),
            sent,
        )
        compose.onAllNodesWithTag("check-in-goal-g1").assertCountEquals(0)
    }

    @Test
    fun `a failed save scrolls its error into view under the button`() {
        var state by mutableStateOf(form)
        shots.show { CheckInContent(state, onEvent = { sent += it }) }
        compose.onNodeWithTag("check-ins-scroll").performScrollToNode(hasTestTag("check-in-save"))
        state = state.copy(save = ActionState.Failed(AppError.Network(interrupted = false)))
        compose.waitForIdle()
        val error = compose.onNodeWithTag("check-in-save-error").getUnclippedBoundsInRoot()
        val page = compose.onNodeWithTag("check-ins-scroll").getUnclippedBoundsInRoot()
        assertTrue("$error in $page", error.bottom <= page.bottom)
    }

    @Test
    fun `the tags field is the last, and Done puts the keyboard away`() {
        show(form)
        compose.onNodeWithTag("check-ins-scroll").performScrollToNode(hasTestTag("check-in-tags"))
        val tags = compose.onNodeWithTag("check-in-tags")
        tags.assert(SemanticsMatcher.expectValue(SemanticsProperties.ImeAction, ImeAction.Done))
        tags.performClick().assertIsFocused()
        tags.performImeAction()
        tags.assertIsNotFocused()
    }

    @Test
    fun `today's check-in offers Edit, and only a written note opens the coach`() {
        var state by
            mutableStateOf(
                CheckInUiState(
                    page = Loadable.Content(CheckInPage(filed, goals, CheckInStreak(days = 1, best = 1))),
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

    @Test
    fun `saving from the bottom of the form brings what it earned into view, over the earlier days`() {
        val before = CheckInPage(null, goals, CheckInStreak(days = 6, best = 6), earlier = manyEarlier)
        var state by mutableStateOf(CheckInUiState(page = Loadable.Content(before)))
        shots.show { CheckInContent(state, onEvent = { sent += it }) }
        compose.onNodeWithTag("check-ins-scroll").performScrollToNode(hasTestTag("check-in-save"))
        state =
            state.copy(
                page = Loadable.Content(before.copy(today = filed, streak = CheckInStreak(days = 7, best = 7))),
                celebration = created.celebration,
                reply = ReplyState.Pending,
            )
        compose.waitForIdle()
        compose.onNodeWithTag("check-in-celebration").assertIsDisplayed()
        val top = compose.onNodeWithTag("check-in-streak").getUnclippedBoundsInRoot().top
        val page = compose.onNodeWithTag("check-ins-scroll").getUnclippedBoundsInRoot().top
        assertTrue("$top under $page", top >= page)
    }
}

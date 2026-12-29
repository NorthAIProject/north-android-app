package com.fernandocorreia.khepri.feature.onboarding.ui.wizard

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.feature.onboarding.domain.model.CoachingStyle
import com.fernandocorreia.khepri.feature.onboarding.domain.model.FocusArea
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

private const val SLIDE_PEEK_MS = 60L

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class WizardScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var screen by mutableStateOf(WizardUiState(loaded = true, displayName = "Alex"))
    private val events = mutableListOf<WizardEvent>()
    private var signOuts = 0
    private var covered by mutableStateOf(false)

    private fun show() {
        compose.setContent {
            KhepriTheme { WizardContent(screen, { events += it }, onSignOut = { signOuts++ }, covered = covered) }
        }
    }

    private fun at(step: WizardStep, draft: WizardDraft = WizardDraft()) {
        screen = screen.copy(draft = draft.copy(step = step))
        compose.waitForIdle()
    }

    private fun pressBack() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun `the six steps in order`() {
        show()
        compose.onNodeWithText("Welcome, Alex").assertExists()
        at(WizardStep.FocusAreas)
        compose.onNodeWithText("What should your coach keep in view?").assertExists()
        at(WizardStep.CoachingStyle)
        compose.onNodeWithText("How should your coach talk to you?").assertExists()
        at(WizardStep.FirstGoal)
        compose.onNodeWithText("Name one goal to start with.").assertExists()
        at(WizardStep.Health, WizardDraft(submitted = true))
        compose.onNodeWithText("Bring in Health Connect").assertExists()
        at(WizardStep.Notifications, WizardDraft(submitted = true))
        compose.onNodeWithText("A nudge before it matters").assertExists()
    }

    @Test
    fun `a blank name is welcomed without it`() {
        screen = screen.copy(displayName = null)
        show()
        compose.onNodeWithText("Welcome to Rumosol").assertExists()
    }

    @Test
    fun `continue waits for the step's answer`() {
        show()
        at(WizardStep.FocusAreas)
        compose.onNodeWithTag("wizard-continue").assertIsNotEnabled()
        compose.onNodeWithTag("focus-fitness").performClick()
        assertEquals(listOf<WizardEvent>(WizardEvent.Toggle(FocusArea.Fitness)), events)
        at(WizardStep.FocusAreas, WizardDraft(focusAreas = listOf(FocusArea.Fitness)))
        compose.onNodeWithTag("wizard-continue").assertIsEnabled().performClick()
        assertEquals(WizardEvent.Continue(WizardStep.FocusAreas), events.last())
    }

    @Test
    fun `custom gets its own field, and an idea fills the goal`() {
        show()
        at(WizardStep.CoachingStyle)
        compose.onNodeWithTag("style-custom-text").assertDoesNotExist()
        compose.onNodeWithTag("style-custom").performClick()
        assertEquals(WizardEvent.Choose(CoachingStyle.Custom), events.last())
        at(WizardStep.CoachingStyle, WizardDraft(coachingStyle = CoachingStyle.Custom))
        compose.onNodeWithTag("style-custom-text").assertExists()

        at(WizardStep.FirstGoal, WizardDraft(focusAreas = listOf(FocusArea.Learning)))
        compose.onNodeWithTag("goal-idea-fitness").assertDoesNotExist()
        compose.onNodeWithTag("goal-idea-learning").performClick()
        assertEquals(WizardEvent.Goal("Read twelve books this year"), events.last())
    }

    @Test
    fun `errors show under their field, and a failed submit under the goal`() {
        show()
        screen = screen.copy(fieldErrors = mapOf("focus_areas" to "Pick at least one focus area."))
        at(WizardStep.FocusAreas)
        compose.onNodeWithText("Pick at least one focus area.").assertExists()
        screen = screen.copy(fieldErrors = emptyMap(), submitError = AppError.Server(500, "Could not save", null))
        at(WizardStep.FirstGoal, WizardDraft(goal = "Ship"))
        compose.onNodeWithText("Could not save").assertExists()
    }

    @Test
    fun `back steps inside the wizard only while it can`() {
        show()
        at(WizardStep.CoachingStyle)
        compose.onNodeWithTag("wizard-back").performClick()
        pressBack()
        assertEquals(listOf<WizardEvent>(WizardEvent.Back, WizardEvent.Back), events)

        events.clear()
        at(WizardStep.Health, WizardDraft(submitted = true))
        compose.onNodeWithTag("wizard-back").assertHasNoClickAction()
        pressBack()
        assertEquals(emptyList<WizardEvent>(), events)
        assertTrue("Back leaves the app", compose.activity.isFinishing)
    }

    @Test
    fun `while the answers are sent, Back and Continue wait`() {
        screen = screen.copy(working = true)
        show()
        at(WizardStep.FirstGoal, WizardDraft(goal = "Ship"))
        compose.onNodeWithTag("wizard-continue").assertIsNotEnabled()
        pressBack()
        assertEquals(emptyList<WizardEvent>(), events)
        assertFalse(compose.activity.isFinishing)
    }

    @Test
    fun `back is hidden from TalkBack on the first step`() {
        show()
        compose.onNodeWithTag("wizard-back").assertHasNoClickAction()
    }

    @Test
    fun `covered by the consent question, Back is not the wizard's`() {
        show()
        at(WizardStep.CoachingStyle)
        covered = true
        compose.waitForIdle()
        pressBack()
        assertEquals(emptyList<WizardEvent>(), events)
    }

    @Test
    fun `a tap while a step slides in does nothing`() {
        screen = screen.copy(draft = WizardDraft(step = WizardStep.FocusAreas, focusAreas = listOf(FocusArea.Fitness)))
        show()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle {
            screen =
                screen.copy(
                    draft = screen.draft.copy(step = WizardStep.CoachingStyle, coachingStyle = CoachingStyle.Direct)
                )
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(SLIDE_PEEK_MS)
        val buttons = compose.onAllNodesWithTag("wizard-continue")
        buttons.assertCountEquals(2)
        buttons[0].performClick()
        buttons[1].performClick()
        assertEquals("nothing takes a tap mid-slide", emptyList<WizardEvent>(), events)

        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithTag("wizard-continue").performClick()
        assertEquals(listOf<WizardEvent>(WizardEvent.Continue(WizardStep.CoachingStyle)), events)
    }

    @Test
    fun `sign out is in the menu`() {
        show()
        compose.onNodeWithTag("wizard-more").performClick()
        compose.onNodeWithTag("wizard-sign-out").performClick()
        assertEquals(1, signOuts)
    }

    @Test
    fun `nothing but the background before the draft is read`() {
        screen = WizardUiState(displayName = "Alex")
        show()
        compose.onNodeWithTag("wizard-screen").assertExists()
        compose.onNodeWithTag("wizard-continue").assertDoesNotExist()
        compose.onNodeWithTag("wizard-more").assertDoesNotExist()
    }
}

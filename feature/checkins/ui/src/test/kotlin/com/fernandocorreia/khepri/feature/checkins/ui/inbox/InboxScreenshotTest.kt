package com.fernandocorreia.khepri.feature.checkins.ui.inbox

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.checkins.domain.model.Inbox
import com.fernandocorreia.khepri.feature.checkins.domain.model.InboxFiling
import com.fernandocorreia.khepri.feature.checkins.ui.goals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class InboxScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val offline = AppError.Network(interrupted = false)
    private val events = mutableListOf<InboxEvent>()
    private val full = InboxUiState(PageState(Loadable.Content(previewInbox)), goals)
    private var state by mutableStateOf(full)

    private fun show() = shots.show { InboxContent(state, onEvent = { events += it }) }

    @Test
    fun `what waits, each with its place`() {
        show()
        shots.capture("inbox")
        shots.appearance = Appearance.Dark
        shots.capture("inbox_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.language = "pt-PT"
        shots.capture("inbox_2x_pt_pt")
    }

    @Test
    fun `waiting for the coach, nothing waiting, not loaded, and a refusal`() {
        show()
        state = full.copy(page = PageState(Loadable.Content(Inbox(previewInbox.items.takeLast(1), 1))), text = "A link")
        shots.capture("inbox_waiting")
        state = InboxUiState(PageState(Loadable.Content(Inbox(emptyList(), 0))))
        shots.capture("inbox_empty")
        state = InboxUiState(PageState(Loadable.Failed(offline)))
        shots.capture("inbox_failed")
        state = full.copy(leaving = setOf("ran"), error = offline)
        shots.capture("inbox_refused")
    }

    @Test
    fun `saving puts the keyboard away, however fast it is`() {
        state = full.copy(text = "A link")
        show()
        compose.onNodeWithTag("inbox-text").performSemanticsAction(SemanticsActions.RequestFocus)
        compose.onNodeWithTag("inbox-text").assertIsFocused()
        compose.onNodeWithTag("inbox-save").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("inbox-text").assertIsNotFocused()
        assertEquals(listOf<InboxEvent>(InboxEvent.Save), events)
    }

    @Test
    fun `a swipe files as suggested or dismisses, and the menu has every place`() {
        show()
        val row = compose.onNodeWithTag("inbox-item-ran", useUnmergedTree = true)
        row.performTouchInput { swipeRight() }
        row.performTouchInput { swipeLeft() }
        compose.waitForIdle()
        val suggested = InboxFiling.Goal("g1", "Run a half marathon")
        assertEquals(listOf(InboxEvent.File("ran", suggested), InboxEvent.Dismiss("ran")), events)
        compose.onNodeWithTag("inbox-item-ran-options", useUnmergedTree = true).click()
        shots.captureScreen("inbox_menu")
        compose.onNodeWithTag("inbox-file-goal", useUnmergedTree = true).click()
        assertEquals(InboxEvent.AskGoal("ran"), events.last())
        state = full.copy(choosingGoalFor = "ran")
        shots.captureScreen("inbox_goals")
        compose.onNodeWithTag("inbox-goal-g2", useUnmergedTree = true).click()
        assertEquals(InboxEvent.File("ran", InboxFiling.Goal("g2")), events.last())
    }

    private fun SemanticsNodeInteraction.click() = performSemanticsAction(SemanticsActions.OnClick)
}

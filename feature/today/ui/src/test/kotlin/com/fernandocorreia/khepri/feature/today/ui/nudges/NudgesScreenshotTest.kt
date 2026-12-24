package com.fernandocorreia.khepri.feature.today.ui.nudges

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.today.domain.model.Nudges
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class NudgesScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val events = mutableListOf<NudgesEvent>()
    private val offline = AppError.Network(interrupted = false)
    private val some = NudgesUiState(previewNow, PageState(Loadable.Content(previewNudges)))
    private var state by mutableStateOf(some)

    private fun show() = shots.show {
        Surface(color = KhepriTheme.colors.background) { NudgesContent(state, onEvent = { events += it }) }
    }

    private fun tap(tag: String) =
        compose.onNodeWithTag(tag, useUnmergedTree = true).performSemanticsAction(SemanticsActions.OnClick)

    @Test
    fun `the list, dark, and large in Portuguese`() {
        show()
        shots.capture("nudges")
        shots.appearance = Appearance.Dark
        shots.capture("nudges_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.language = "pt-PT"
        shots.capture("nudges_2x_pt_pt")
    }

    @Test
    fun `nothing, waiting, failed, and a refused change`() {
        state = some.copy(page = PageState(Loadable.Content(Nudges(emptyList(), unread = 0))))
        show()
        shots.capture("nudges_empty")
        state = some.copy(page = PageState(Loadable.Loading))
        shots.capture("nudges_loading")
        state = some.copy(page = PageState(Loadable.Failed(offline)))
        shots.capture("nudges_failed")
        state = some.copy(changing = setOf("n2"), error = offline)
        shots.capture("nudges_refused")
    }

    @Test
    fun `an unread row says so`() {
        show()
        compose.onNodeWithTag("nudge-n1").assert(hasStateDescription("Unread"))
        compose.onNodeWithTag("nudge-n2").assert(hasStateDescription("Unread").not())
    }

    @Test
    fun `a row opens, and its menu marks read and dismisses`() {
        show()
        tap("nudge-n1")
        tap("nudge-n1-options")
        compose.onNodeWithTag("nudge-read").performClick()
        tap("nudge-n2-options")
        compose.onNodeWithTag("nudge-read").assertDoesNotExist()
        compose.onNodeWithTag("nudge-dismiss").performClick()
        tap("nudges-done")
        assertEquals(
            listOf(
                NudgesEvent.Open("n1"),
                NudgesEvent.MarkRead("n1"),
                NudgesEvent.Dismiss("n2"),
                NudgesEvent.Done,
            ),
            events,
        )
    }
}

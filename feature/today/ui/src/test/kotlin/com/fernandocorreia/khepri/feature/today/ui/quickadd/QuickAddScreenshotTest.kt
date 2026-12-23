package com.fernandocorreia.khepri.feature.today.ui.quickadd

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.today.domain.model.DayEntry
import com.fernandocorreia.khepri.feature.today.domain.model.DayMilestone
import com.fernandocorreia.khepri.feature.today.ui.TODAY
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class QuickAddScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val events = mutableListOf<QuickAddEvent>()
    private val fresh =
        QuickAddUiState(
            TODAY,
            trackers = listOf(DayMilestone("t1", "Dentist", monthsSince = 7, fraction = 1.0, due = true)),
            screenSoFar = 137,
        )
    private val used =
        fresh.copy(
            form =
                QuickAddForm(water = "400", caffeine = "180", drink = "Cold brew", supplement = "creatine", count = 2),
            notes =
                mapOf(
                    AddSection.Water to AddNote.Refused(AppError.Network(interrupted = false)),
                    AddSection.Caffeine to AddNote.Logged(DayEntry.Caffeine("espresso")),
                    AddSection.Supplements to AddNote.Logged(DayEntry.Supplement("creatine", 2)),
                    AddSection.ScreenTime to AddNote.Logged(DayEntry.ScreenTime(150)),
                    AddSection.Trackers to AddNote.Logged(DayEntry.TrackerDone("t1"), "Dentist"),
                ),
        )
    private var state by mutableStateOf(fresh)

    private fun show() = shots.show { QuickAddContent(state, onEvent = { events += it }) }

    private fun scrollTo(tag: String) {
        compose.onNodeWithTag("quick-add-scroll").performScrollToNode(hasTestTag(tag))
    }

    private fun captureAll(name: String) {
        listOf("capture-text", "supplement-log", "open-workout").forEachIndexed { part, tag ->
            scrollTo(tag)
            shots.capture("${name}_${part + 1}")
        }
    }

    @Test
    fun `everything it can add`() {
        show()
        captureAll("quick_add")
    }

    @Test
    fun `what went in and what did not, dark, large and in Portuguese`() {
        show()
        state = used
        captureAll("quick_add_used")
        shots.appearance = Appearance.Dark
        captureAll("quick_add_used_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.language = "pt-PT"
        captureAll("quick_add_used_2x_pt_pt")
    }

    @Test
    fun `odd minutes step to the fives beside them`() {
        show()
        fun tap(row: String, action: Int) {
            val node = compose.onNodeWithTag(row).performScrollTo().fetchSemanticsNode()
            compose.runOnIdle { node.config[SemanticsActions.CustomActions][action].action() }
        }
        tap("screen-minutes", 0)
        tap("screen-minutes", 1)
        state = fresh.copy(screenSoFar = 23 * 60 + 57)
        tap("screen-minutes", 0)
        tap("screen-minutes", 1)
        tap("screen-hours", 0)
        assertEquals(listOf(140, 135, 23 * 60 + 55, 24 * 60).map(QuickAddEvent::ScreenTimeSet), events)
    }

    @Test
    fun `a tap adds a preset, and what is typed waits for its Add`() {
        show()
        compose.onNodeWithTag("water-330").performScrollTo().performClick()
        compose.onNodeWithTag("water-add").performClick()
        state = used
        compose.onNodeWithTag("water-add").performScrollTo().performClick()
        compose.onNodeWithTag("caffeine-tea").performScrollTo().performClick()
        compose.onNodeWithTag("tracker-done-t1").performScrollTo().performClick()
        assertEquals(
            listOf(
                QuickAddEvent.Add(DayEntry.Water(330)),
                QuickAddEvent.AddTyped(AddSection.Water),
                QuickAddEvent.Add(DayEntry.Caffeine("tea")),
                QuickAddEvent.Add(DayEntry.TrackerDone("t1")),
            ),
            events,
        )
    }
}

package com.fernandocorreia.khepri.feature.coach.ui.header

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadPhase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class CoachHeaderScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private var activity by mutableStateOf(CoachActivity.Ready)
    private val asked = mutableListOf<Boolean>()
    private var backs = 0
    private var menu by mutableStateOf(false)

    private fun show() {
        shots.show {
            CoachHeader(
                activity,
                HeaderLeading.Back,
                onLeading = { backs++ },
                onNew = { asked += it },
                newMenu = menu,
                onNewMenu = { menu = it },
            )
        }
    }

    @Test
    fun `working and needing an OK, in both appearances, large text and Portuguese`() {
        // The arc turns forever; a still frame needs the clock held.
        compose.mainClock.autoAdvance = false
        activity = CoachActivity.resolve(ThreadPhase.Replying)
        show()
        compose.mainClock.advanceTimeBy(500)
        shots.capture("header_working")
        activity = CoachActivity.resolve(ThreadPhase.Ready, awaitingApproval = true)
        compose.mainClock.autoAdvance = true
        shots.capture("header_needs_ok")
        shots.appearance = Appearance.Dark
        shots.capture("header_needs_ok_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("header_needs_ok_2x")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        shots.capture("header_needs_ok_pt_pt")
    }

    @Test
    fun `the header reads as one heading with the coach's name and status`() {
        activity = CoachActivity.resolve(ThreadPhase.Ready, done = true)
        show()
        compose.onNodeWithTag("coach-header").assertContentDescriptionEquals("Rumosol, is done")
    }

    @Test
    fun `back goes back, a tap starts a conversation and the menu or the action a reflection`() {
        show()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithTag("new-conversation").performClick()
        compose.onNodeWithTag("new-conversation").performTouchInput { longClick() }
        compose.onNodeWithText("New Reflection").performClick()
        val actions =
            compose.onNodeWithTag("new-conversation").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnUiThread { actions.single().action() }
        assertEquals(1, backs)
        assertEquals(listOf(false, true, true), asked)
    }
}

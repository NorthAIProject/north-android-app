package com.fernandocorreia.khepri.feature.coach.ui.memories

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.RippleConfiguration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalMaterial3Api::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class MemoriesScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private var state by mutableStateOf(MemoriesUiState(memories = Loadable.Content(sampleMemories())))

    private var ripples by mutableStateOf(true)

    private fun showScreen() = shots.show {
        // A press ripple fades on its own clock, so a frame with one in it differs run to run.
        CompositionLocalProvider(LocalRippleConfiguration provides if (ripples) RippleConfiguration() else null) {
            MemoriesContent(state, onEvent = {})
        }
    }

    private fun captureAll(name: String) {
        shots.capture(name)
        shots.appearance = Appearance.Dark
        shots.capture("${name}_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("${name}_2x")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        shots.capture("${name}_pt_pt")
        shots.language = "en"
    }

    @Test
    fun `a proposal waiting, and memories used always, when relevant and never`() {
        showScreen()
        captureAll("memories_content")
        state = state.copy(problem = AppError.Network(interrupted = false), busy = setOf("p1"))
        shots.capture("memories_problem_busy")
    }

    @Test
    fun `nothing remembered yet`() {
        showScreen()
        state =
            MemoriesUiState(
                memories = Loadable.Content(sampleMemories().copy(pending = emptyList(), remembered = emptyList()))
            )
        captureAll("memories_empty")
    }

    @Test
    fun `loading, then a list that did not load`() {
        showScreen()
        compose.mainClock.autoAdvance = false
        state = MemoriesUiState()
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(500)
        shots.capture("memories_loading")
        compose.mainClock.autoAdvance = true
        state = MemoriesUiState(memories = Loadable.Failed(AppError.Network(interrupted = false)))
        captureAll("memories_failed")
    }

    @Test
    fun `the row's menu`() {
        showScreen()
        ripples = false
        compose.onAllNodesWithTag("remembered-memory")[0].performTouchInput { longClick() }
        compose.waitForIdle()
        shots.captureScreen("memories_menu")
    }

    @Test
    fun `the form, empty, then refused`() {
        showScreen()
        state = state.copy(editor = MemoryEditor(id = null, category = "general", content = ""))
        compose.waitForIdle()
        shots.captureScreen("memories_add")
        state =
            state.copy(
                editor =
                    MemoryEditor(
                        id = "m1",
                        category = "injury",
                        content = "Knee",
                        error =
                            AppError.FieldValidation(
                                "invalid",
                                mapOf("content" to "Make it specific: a few more words help."),
                            ),
                    )
            )
        compose.waitForIdle()
        shots.captureScreen("memories_edit_refused")
        shots.appearance = Appearance.Dark
        shots.captureScreen("memories_edit_refused_dark")
    }
}

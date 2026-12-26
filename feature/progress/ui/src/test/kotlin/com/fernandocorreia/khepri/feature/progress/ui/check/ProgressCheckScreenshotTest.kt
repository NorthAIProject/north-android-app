package com.fernandocorreia.khepri.feature.progress.ui.check

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckReminder
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProgressCheckScreenshotTest {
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

    private fun content(checks: ProgressChecks) = PageState(Loadable.Content(checks))

    @Test
    @Config(qualifiers = "w360dp-h1500dp-xhdpi")
    fun `the checks, none yet, waiting and failed`() {
        var state by mutableStateOf(previewCheckState)
        shots.show { ProgressCheckContent(state, onEvent = {}) }
        everyVariant("progress_check")
        shots.language = "pt-PT"
        shots.fontScale = 2f
        compose.onNodeWithTag("progress-check-scroll").performScrollToIndex(2)
        shots.capture("progress_check_history_2x_pt_pt")
        shots.language = "en"
        shots.fontScale = 1f
        state =
            ProgressCheckUiState(
                content(ProgressChecks(emptyList(), CheckReminder(due = true))),
                previewCheckState.reader,
            )
        everyVariant("progress_check_empty")
        state = ProgressCheckUiState()
        shots.capture("progress_check_loading")
        state = ProgressCheckUiState(PageState(Loadable.Failed(offline)))
        shots.capture("progress_check_failed")
    }

    @Test
    @Config(qualifiers = "w360dp-h1500dp-xhdpi")
    fun `a comparison to ask for, on its way, out of date and refused`() {
        val first = previewCheckState.copy(page = content(previewChecks.copy(comparison = null)))
        var state by mutableStateOf(first)
        shots.show { ProgressCheckContent(state, onEvent = {}) }
        shots.capture("progress_check_not_compared")
        state = first.copy(pending = setOf(CheckPart.Comparison))
        shots.capture("progress_check_comparing")
        state =
            previewCheckState.copy(
                page = content(previewChecks.copy(comparison = previewChecks.comparison?.copy(stale = true))),
                refusal = CheckRefusal(CheckPart.Comparison, offline),
            )
        shots.capture("progress_check_stale")
        state = previewCheckState.copy(refusal = CheckRefusal(CheckPart.Check("october"), offline))
        shots.capture("progress_check_not_deleted")
    }

    @Test
    @Config(qualifiers = "w360dp-h900dp-xhdpi")
    fun `what stands open over the page`() {
        var state by mutableStateOf(previewCheckState.copy(overlay = CheckOverlay.Reminder))
        shots.show { ProgressCheckContent(state, onEvent = {}) }
        shots.captureScreen("progress_check_reminder")
        state = previewCheckState.copy(overlay = CheckOverlay.Delete("november"))
        shots.captureScreen("progress_check_delete")
    }
}

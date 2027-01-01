package com.fernandocorreia.khepri.feature.progress.ui.check.trends

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.progress.domain.model.NumberProblem
import com.fernandocorreia.khepri.feature.progress.domain.model.PoseState
import com.fernandocorreia.khepri.feature.progress.domain.model.TrendMetric
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TrendsScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private var state by mutableStateOf(previewTrends)

    private fun show() = shots.show { TrendsContent(state, onEvent = {}) }

    /** Light, dark, then large Portuguese text. */
    private fun everyVariant(name: String) {
        shots.capture(name)
        shots.appearance = Appearance.Dark
        shots.capture("${name}_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.fontScale = 2f
        shots.capture("${name}_2x_pt_pt")
    }

    private fun of(page: TrendsPage) = previewTrends.copy(page = PageState(Loadable.Content(page)))

    @Test
    @Config(qualifiers = "w360dp-h1700dp-xhdpi")
    fun `body fat in parts, each worked out one way, and a scan`() {
        show()
        everyVariant("trends")
        compose.onNodeWithTag("scan-add").performScrollTo()
        shots.capture("trends_scans_2x_pt_pt")
    }

    @Test
    @Config(qualifiers = "w360dp-h1300dp-xhdpi")
    fun `the other numbers, flexed photos, and nothing yet`() {
        state = previewTrends.copy(metric = TrendMetric.Waist)
        show()
        shots.capture("trends_waist")
        state = previewTrends.copy(metric = TrendMetric.LeanMass, pose = PoseState.Flexed)
        shots.capture("trends_lean_flexed")
        state = of(TrendsPage(emptyList(), emptyList()))
        shots.capture("trends_empty")
        state =
            previewTrends.copy(
                draft = ScanDraft(text = "90", problem = NumberProblem.OutOfBounds),
                error = AppError.Network(interrupted = false),
            )
        shots.capture("trends_scan_wrong")
    }
}

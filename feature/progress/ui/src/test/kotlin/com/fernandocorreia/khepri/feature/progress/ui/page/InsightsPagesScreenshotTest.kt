package com.fernandocorreia.khepri.feature.progress.ui.page

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.progress.ui.CLOCK
import com.fernandocorreia.khepri.feature.progress.ui.KINDS
import com.fernandocorreia.khepri.feature.progress.ui.areas
import com.fernandocorreia.khepri.feature.progress.ui.areas.AreasByWeekContent
import com.fernandocorreia.khepri.feature.progress.ui.consistency
import com.fernandocorreia.khepri.feature.progress.ui.consistency.ConsistencyContent
import com.fernandocorreia.khepri.feature.progress.ui.emptyMetric
import com.fernandocorreia.khepri.feature.progress.ui.emptyTimeline
import com.fernandocorreia.khepri.feature.progress.ui.firstWeek
import com.fernandocorreia.khepri.feature.progress.ui.metric
import com.fernandocorreia.khepri.feature.progress.ui.metric.MetricContent
import com.fernandocorreia.khepri.feature.progress.ui.stats.failed
import com.fernandocorreia.khepri.feature.progress.ui.stats.loaded
import com.fernandocorreia.khepri.feature.progress.ui.timeline
import com.fernandocorreia.khepri.feature.progress.ui.timeline.TimelineContent
import com.fernandocorreia.khepri.feature.progress.ui.timeline.TimelineUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The four pages Insights opens that are not an area's own. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InsightsPagesScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val offline = AppError.Network(interrupted = false)
    private var page by mutableStateOf<@Composable () -> Unit>({})

    private fun show(first: @Composable () -> Unit) {
        page = first
        shots.show { page() }
    }

    /** Light, dark and Portuguese, then the same at twice the text. */
    private fun everyLook(name: String) {
        shots.capture("${name}_light")
        shots.appearance = Appearance.Dark
        shots.capture("${name}_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.capture("${name}_pt_pt")
        shots.language = "en"
        shots.fontScale = 2f
        shots.capture("${name}_2x")
    }

    @Test
    @Config(qualifiers = TALL)
    fun `one metric`() {
        show { MetricContent(PageUiState(loaded(metric())), onEvent = {}) }
        everyLook("metric_content")
    }

    @Test
    @Config(qualifiers = TALL)
    fun `areas by week`() {
        show { AreasByWeekContent(PageUiState(loaded(areas())), onEvent = {}) }
        everyLook("areas_content")
    }

    @Test
    @Config(qualifiers = TALL)
    fun `twelve weeks of days`() {
        show { ConsistencyContent(PageUiState(loaded(consistency())), onEvent = {}) }
        everyLook("consistency_content")
    }

    @Test
    @Config(qualifiers = TALL)
    fun `what was logged`() {
        val state = TimelineUiState(loaded(timeline(isCut = true)), KINDS, zone = CLOCK.zone)
        show { TimelineContent(state, onEvent = {}) }
        everyLook("timeline_content")
    }

    @Test
    @Config(qualifiers = SHORT)
    fun `loading, empty and failed`() {
        show { MetricContent(PageUiState(), onEvent = {}) }
        shots.capture("metric_loading")
        page = { MetricContent(PageUiState(loaded(emptyMetric())), onEvent = {}) }
        shots.capture("metric_empty")
        page = { MetricContent(PageUiState(failed(offline)), onEvent = {}) }
        shots.capture("metric_failed")
        page = { AreasByWeekContent(PageUiState(failed(offline)), onEvent = {}) }
        shots.capture("areas_failed")
        page = { ConsistencyContent(PageUiState(loaded(firstWeek())), onEvent = {}) }
        shots.capture("consistency_empty")
        page = {
            ConsistencyContent(PageUiState(loaded(consistency()).copy(refreshError = offline)), onEvent = {})
        }
        shots.capture("consistency_refresh_failed")
        page = { TimelineContent(TimelineUiState(loaded(emptyTimeline())), onEvent = {}) }
        shots.capture("timeline_empty")
        page = { TimelineContent(TimelineUiState(failed(offline), KINDS, "meal"), onEvent = {}) }
        shots.capture("timeline_failed")
    }

    private companion object {
        const val SHORT = "w360dp-h720dp-xhdpi"
        const val TALL = "w360dp-h1100dp-xhdpi"
    }
}

package com.fernandocorreia.khepri.feature.reviews.ui.reports

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportStatus
import com.fernandocorreia.khepri.feature.reviews.ui.everyVariant
import com.fernandocorreia.khepri.feature.reviews.ui.reports.detail.ReportContent
import com.fernandocorreia.khepri.feature.reviews.ui.reports.detail.ReportUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReportsScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val offline = AppError.Network(interrupted = false)

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun `the list, empty, waiting and failed`() {
        var state by mutableStateOf(previewReports)
        shots.show { ReportsContent(state, onEvent = {}) }
        shots.everyVariant("reports")
        state = ReportsUiState(PageState(Loadable.Content(emptyList())), archived = true)
        shots.everyVariant("reports_empty")
        state = ReportsUiState()
        shots.capture("reports_loading")
        state = ReportsUiState(PageState(Loadable.Failed(offline)))
        shots.capture("reports_failed")
    }

    @Test
    @Config(qualifiers = "w360dp-h1200dp-xhdpi")
    fun `a weekly report, a briefing, one that failed and one that did not load`() {
        var state by mutableStateOf(previewReport)
        shots.show { ReportContent(state, onEvent = {}) }
        shots.everyVariant("report")
        state = previewBriefing.shown().copy(error = offline)
        shots.capture("report_briefing")
        state =
            previewWeeklyReport
                .copy(summary = previewWeeklyReport.summary.copy(status = ReportStatus.Failed), body = "")
                .shown()
        shots.capture("report_not_written")
        state = ReportUiState()
        shots.capture("report_loading")
        state = ReportUiState(PageState(Loadable.Failed(offline)))
        shots.capture("report_failed")
    }
}

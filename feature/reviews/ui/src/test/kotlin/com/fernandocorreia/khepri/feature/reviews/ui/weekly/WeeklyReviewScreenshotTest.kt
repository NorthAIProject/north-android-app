package com.fernandocorreia.khepri.feature.reviews.ui.weekly

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.reviews.ui.everyVariant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h720dp-xhdpi")
class WeeklyReviewScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val offline = AppError.Network(interrupted = false)
    private var state by mutableStateOf(previewWeek)

    private fun show() = shots.show {
        Surface(color = KhepriTheme.colors.background, contentColor = KhepriTheme.colors.foreground) {
            WeeklyReviewContent(state, onEvent = {})
        }
    }

    @Test
    fun `the four steps`() {
        show()
        shots.everyVariant("weekly_week")
        val draft = requireNotNull(previewWeek.draft).copy(priorities = listOf("Three runs", "Finish the deck", ""))
        state = previewWeek.copy(step = WeekStep.Priorities, draft = draft)
        shots.everyVariant("weekly_priorities")
        state = previewWeek.copy(step = WeekStep.Goals)
        shots.everyVariant("weekly_goals")
        state = previewWeek.copy(step = WeekStep.Training)
        shots.everyVariant("weekly_training")
    }

    @Test
    fun `saved, refused, with nothing yet, waiting and failed`() {
        show()
        val bare = previewWeeklyReview.copy(report = null, last = null, goals = emptyList(), lighterWeekReason = null)
        state = previewWeek.copy(step = WeekStep.Training, saved = true)
        shots.capture("weekly_saved")
        state = previewWeek.copy(step = WeekStep.Training, error = offline)
        shots.capture("weekly_refused")
        state = previewWeek.copy(page = PageState(Loadable.Content(bare)))
        shots.capture("weekly_being_written")
        state = state.copy(step = WeekStep.Goals)
        shots.capture("weekly_no_goals")
        state = WeeklyReviewUiState()
        shots.capture("weekly_loading")
        state = WeeklyReviewUiState(PageState(Loadable.Failed(offline)))
        shots.capture("weekly_failed")
    }
}

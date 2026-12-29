package com.fernandocorreia.khepri.feature.today.ui.firstweek

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.today.ui.OFFLINE
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class FirstWeekReviewScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private var state by mutableStateOf<Loadable<FirstWeekReviewed>>(Loadable.Content(previewReview))
    private val events = mutableListOf<FirstWeekReviewEvent>()

    private fun show() = shots.show { FirstWeekReviewContent(state, { events += it }) }

    @Test
    fun `the review, waiting and failed`() {
        show()
        shots.capture("first_week_review_light")
        shots.appearance = Appearance.Dark
        shots.capture("first_week_review_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.capture("first_week_review_pt_pt")
        shots.language = "en"
        state = Loadable.Loading
        shots.capture("first_week_review_loading")
        state = Loadable.Failed(OFFLINE.error)
        shots.capture("first_week_review_failed")
        compose.onNodeWithText("Try Again").performClick()
        assertEquals(listOf<FirstWeekReviewEvent>(FirstWeekReviewEvent.Retry), events)
    }

    @Test
    @Config(qualifiers = "w360dp-h1300dp-xhdpi")
    fun `the review, with large text`() {
        shots.fontScale = 2f
        show()
        shots.capture("first_week_review_2x")
    }

    @Test
    fun `each row and Done say what was asked`() {
        show()
        listOf("next-habit", "next-training", "next-crew", "first-week-review-done").forEach {
            compose.onNodeWithTag(it).performClick()
        }
        assertEquals(NextStep.entries.map(FirstWeekReviewEvent::Open) + FirstWeekReviewEvent.Done, events)
    }
}

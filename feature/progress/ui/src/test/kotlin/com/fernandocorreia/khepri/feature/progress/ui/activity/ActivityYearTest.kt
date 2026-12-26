package com.fernandocorreia.khepri.feature.progress.ui.activity

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.progress.domain.model.ActivityHabit
import com.fernandocorreia.khepri.feature.progress.domain.model.ActivityYear
import com.fernandocorreia.khepri.feature.progress.domain.model.Rate
import com.fernandocorreia.khepri.feature.progress.ui.activityYear
import com.fernandocorreia.khepri.feature.progress.ui.page.PageUiState
import com.fernandocorreia.khepri.feature.progress.ui.stats.loaded
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class ActivityYearTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)

    private fun show(year: ActivityYear) = shots.show {
        ActivityYearContent(year.name, PageUiState(loaded(year)), onEvent = {})
    }

    @Test
    fun `the habit line drops the hour it does not have`() {
        show(activityYear().copy(habit = ActivityHabit("Tuesday", null)))
        compose.onNodeWithText("Usually Tuesdays.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `the habit's day is in the reader's language`() {
        shots.language = "es"
        show(activityYear())
        compose.onNodeWithText("martes", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a ride is read as a speed`() {
        show(activityYear().copy(name = "Cycling", rate = Rate.Speed(24.3), isBySpeed = true))
        compose.onNodeWithText("24.3 km/h").assertIsDisplayed()
        compose.onNodeWithTag("activity-rate").performScrollTo()
        compose.onNodeWithText("Higher is faster.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `the habit's hour is read on the phone's own clock`() {
        show(activityYear())
        compose.onNodeWithText("Usually Tuesdays, around 7:00", substring = true).performScrollTo().assertIsDisplayed()
    }
}

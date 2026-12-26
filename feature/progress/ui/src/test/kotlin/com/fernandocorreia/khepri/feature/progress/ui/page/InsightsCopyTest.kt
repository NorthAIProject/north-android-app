package com.fernandocorreia.khepri.feature.progress.ui.page

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.model.InsightsArea
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.progress.domain.model.AreaPage
import com.fernandocorreia.khepri.feature.progress.ui.R
import com.fernandocorreia.khepri.feature.progress.ui.area.AreaContent
import com.fernandocorreia.khepri.feature.progress.ui.area.AreaUiState
import com.fernandocorreia.khepri.feature.progress.ui.components.daysText
import com.fernandocorreia.khepri.feature.progress.ui.components.healthIcon
import com.fernandocorreia.khepri.feature.progress.ui.consistency
import com.fernandocorreia.khepri.feature.progress.ui.consistency.ConsistencyContent
import com.fernandocorreia.khepri.feature.progress.ui.emptyMetric
import com.fernandocorreia.khepri.feature.progress.ui.lifted
import com.fernandocorreia.khepri.feature.progress.ui.lifted.LiftedExerciseContent
import com.fernandocorreia.khepri.feature.progress.ui.lifted.LiftedExerciseUiState
import com.fernandocorreia.khepri.feature.progress.ui.metric.MetricContent
import com.fernandocorreia.khepri.feature.progress.ui.patternsPage
import com.fernandocorreia.khepri.feature.progress.ui.stats.loaded
import com.fernandocorreia.khepri.feature.progress.ui.trainingPage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The words of the Insights pages: iOS `InsightsTests` and `ConsistencyPageTests`, and what a value reads as. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1600dp-xhdpi")
class InsightsCopyTest {
    @get:Rule val compose = createComposeRule()

    private fun show(content: @Composable () -> Unit) = ScreenshotHarness(compose).show(content)

    private fun show(area: InsightsArea, page: AreaPage) = show {
        AreaContent(AreaUiState(area, "week", loaded(page)), onEvent = {})
    }

    @Test
    fun `an unknown key still gets an icon`() {
        assertEquals(R.drawable.ic_health, healthIcon("grip-strength"))
        assertEquals(R.drawable.ic_steps, healthIcon("steps"))
    }

    @Test
    fun `day counts read naturally`() {
        val read = mutableListOf<String>()
        show {
            read.clear()
            listOf(0, 1, 9).forEach { read += daysText(it) }
        }
        assertEquals(listOf("0 days", "1 day", "9 days"), read)
    }

    @Test
    fun `the week line names the usual once there is one`() {
        show { ConsistencyContent(PageUiState(loaded(consistency().copy(usualPerWeek = 4.5))), onEvent = {}) }
        compose.onNodeWithText("Active days so far. Usually 4.5 a week.").assertIsDisplayed()
    }

    @Test
    fun `the week line stands alone before there is a usual`() {
        show { ConsistencyContent(PageUiState(loaded(consistency().copy(usualPerWeek = null))), onEvent = {}) }
        compose.onNodeWithText("Active days so far this week.").assertIsDisplayed()
    }

    @Test
    fun `an estimate of zero is a dash`() {
        val dip = lifted().copy(bestE1rmKg = 0.0, trend = emptyList())
        show { LiftedExerciseContent(LiftedExerciseUiState("Dip", PageUiState(loaded(dip))), onEvent = {}) }
        compose.onAllNodesWithText("–", substring = true).onFirst().assertIsDisplayed()
    }

    @Test
    fun `a pattern in minutes reads as hours`() {
        show(InsightsArea.Patterns, patternsPage())
        compose.onNodeWithText("6h 42m", substring = true).assertIsDisplayed()
        compose.onNodeWithText("4.1 / 5", substring = true).assertIsDisplayed()
    }

    @Test
    fun `a health metric with no data points to Settings`() {
        show { MetricContent(PageUiState(loaded(emptyMetric())), onEvent = {}) }
        compose.onNodeWithText("Settings", substring = true).assertIsDisplayed()
    }

    @Test
    fun `each day of the plan reads on its own`() {
        show(InsightsArea.Training, trainingPage())
        compose.onNodeWithContentDescription("Monday, Push, completed").assertIsDisplayed()
        compose.onNodeWithContentDescription("Friday, Legs and core, not done").assertIsDisplayed()
    }
}

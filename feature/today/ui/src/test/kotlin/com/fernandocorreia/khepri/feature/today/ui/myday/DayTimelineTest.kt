package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.today.domain.model.DayTrends
import com.fernandocorreia.khepri.feature.today.ui.today.TodayEvent
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class DayTimelineTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val events = mutableListOf<TodayEvent>()

    private fun show(trends: Loadable<DayTrends>) = shots.show {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            MyDaySection(
                Loadable.Content(timelineDay()),
                DaySheet(zone = ZoneOffset.UTC),
                onEvent = { events += it },
                trends = trends,
            )
        }
    }

    private val clickable = SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)

    @Test
    fun `a row with a link opens it, and a row without one or with the app root is not a button`() {
        show(Loadable.Loading)
        compose.onNodeWithTag("timeline-row-e3").performScrollTo().assert(clickable).performClick()
        assertEquals(listOf<TodayEvent>(TodayEvent.OpenLink("/app/nutrition/log")), events)
        compose.onNodeWithTag("timeline-row-e4").performScrollTo().assert(!clickable)
        compose.onNodeWithTag("timeline-row-e2").assert(!clickable)
        compose.onNodeWithTag("timeline-row-m0").assert(!clickable)
    }

    @Test
    fun `a trend's chart reads its range in the app's language`() {
        show(Loadable.Content(previewTrends()))
        compose.onNodeWithTag("trend-weight").performScrollTo().assert(hasContentDescription("Range 71.4 to 72.9 kg"))
        compose.onNodeWithTag("trend-systolic").assert(hasContentDescription("Range 118 to 124 mmHg"))
    }

    @Test
    fun `loaded trends show under the timeline with their cards and fasts`() {
        show(Loadable.Content(previewTrends()))
        compose.onNodeWithTag("trends").performScrollTo()
        compose.onNodeWithTag("trend-weight").performScrollTo().assertExists()
        compose.onNodeWithTag("recent-fasts").performScrollTo()
    }

    @Test
    fun `failed trends leave the section out`() {
        show(Loadable.Failed(AppError.Network(interrupted = false)))
        compose.onNodeWithTag("day-timeline").performScrollTo()
        compose.onNodeWithTag("trends").assertDoesNotExist()
    }

    @Test
    fun `trends with nothing in them leave the section out`() {
        show(Loadable.Content(DayTrends(emptyList(), emptyList())))
        compose.onNodeWithTag("trends").assertDoesNotExist()
    }
}

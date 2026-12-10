package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.domain.model.DayTrends
import com.fernandocorreia.khepri.feature.today.ui.TODAY
import com.fernandocorreia.khepri.feature.today.ui.day
import com.fernandocorreia.khepri.feature.today.ui.fullDay
import java.time.ZoneOffset
import java.util.TimeZone
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The timeline and the trends on their own, below My Day's cards: a full day, then the trends in each shape. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class DayTimelineScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val zone = TimeZone.getDefault()
    private var shown by mutableStateOf<Day>(timelineDay())
    private var trends by mutableStateOf(previewTrends())

    @Before fun fixZone() = TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))

    @After fun restoreZone() = TimeZone.setDefault(zone)

    private fun show(content: @Composable () -> Unit) = shots.show {
        Surface(color = KhepriTheme.colors.background, contentColor = KhepriTheme.colors.foreground) {
            Column(
                Modifier.fillMaxSize().testTag("scroll").verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                content()
                Spacer(Modifier.height(1.dp).testTag("end"))
            }
        }
    }

    private fun scrollTo(tag: String) = compose.onNodeWithTag("scroll").performScrollToNode(hasTestTag(tag))

    @Test
    fun `a timeline with five kinds, sleep, a running fast and the day's rules`() {
        show { DayTimeline(shown, ZoneOffset.UTC, onOpen = {}) }
        shots.capture("day_timeline_light")
        shots.appearance = Appearance.Dark
        shots.capture("day_timeline_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("day_timeline_2x")
        scrollTo("end")
        shots.capture("day_timeline_2x_end")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        shots.capture("day_timeline_pt_pt")
    }

    @Test
    fun `a past day with nothing logged says so`() {
        show { DayTimeline(shown, ZoneOffset.UTC, onOpen = {}) }
        shown = day(TODAY.minusDays(3))
        shots.capture("day_timeline_empty")
    }

    @Test
    fun `trends with every series and fasts, then with one series`() {
        show { TrendsSection(trends, ZoneOffset.UTC) }
        shots.capture("trends_all_light")
        shots.appearance = Appearance.Dark
        shots.capture("trends_all_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("trends_all_2x")
        scrollTo("end")
        shots.capture("trends_all_2x_end")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        shots.capture("trends_all_pt_pt")
        shots.language = "en"
        trends = DayTrends(previewTrends().series.filter { it.unit == "mmHg" }, emptyList())
        shots.capture("trends_one")
    }
}

/** [fullDay] with the five kinds of moment and the two rules the previews draw. */
internal fun timelineDay(): Day = fullDay().copy(timeline = previewTimeline(), markers = previewDay().markers)

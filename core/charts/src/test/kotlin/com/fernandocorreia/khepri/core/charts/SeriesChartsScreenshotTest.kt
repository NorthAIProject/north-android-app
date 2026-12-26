package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class SeriesChartsScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private var direction by mutableStateOf(LayoutDirection.Ltr)
    private val chart = Modifier.fillMaxWidth().height(170.dp)

    /** Light, dark, font scale 2.0 and right to left, as `<name>_light`, `_dark`, `_2x` and `_rtl`. */
    private fun captureAll(name: String, content: @Composable () -> Unit) {
        shots.show { CompositionLocalProvider(LocalLayoutDirection provides direction) { ChartCard(content) } }
        shots.capture("${name}_light")
        shots.appearance = Appearance.Dark
        shots.capture("${name}_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("${name}_2x")
        shots.fontScale = 1f
        direction = LayoutDirection.Rtl
        shots.capture("${name}_rtl")
    }

    @Test
    fun `bars with the usual band, two series, and nights against a target`() =
        captureAll("series_bars") {
            SeriesBars(
                sampleWeekdays,
                sampleSteps,
                "Steps by day",
                sampleValueLabel,
                chart,
                band = ValueBand(7900.0, 10_100.0),
            )
            SeriesBars(sampleWeekdays, sampleMessages, "Messages by day", sampleValueLabel, chart)
            val (days, hours) = sampleMonth()
            SeriesBars(days, hours, "Hours by night", sampleValueLabel, chart, target = 8.0, faded = setOf(0, 1, 5))
        }

    @Test
    fun `lines with gaps on a fixed scale, and a pace that climbs as it gets faster`() =
        captureAll("series_lines") {
            SeriesLines(
                sampleWeekdays,
                sampleMood,
                "Mood and energy by day",
                sampleValueLabel,
                chart,
                scale = 1.0..5.0,
                dots = true,
            )
            SeriesLines(sampleWeekdays, samplePace, "Pace by month", sampleValueLabel, chart, reversed = true)
        }

    @Test
    fun `a donut, and small lines with a gap, one value and a level run`() =
        captureAll("donut_and_sparklines") {
            val colors = KhepriTheme.colors
            DonutChart(
                listOf(DonutSlice(6.0, colors.signal), DonutSlice(3.0, colors.dayWater), DonutSlice(1.0, colors.ember)),
                "Activities",
                chart,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val small = Modifier.size(72.dp, 36.dp)
                Sparkline(listOf(7.2, 6.8, 7.9, 7.0), small)
                Sparkline(listOf(40.0, 55.0, null, 72.0, null, 80.0), small, scale = 0.0..100.0, dots = true)
                Sparkline(listOf(5.0), small)
                Sparkline(listOf(5.0, 5.0, 5.0), small)
            }
        }

    @Test
    fun `one bar, all zeros and one point`() {
        shots.show {
            ChartCard {
                SeriesBars(listOf("Today"), listOf(ChartSeries("Water", listOf(2.0))), "One", sampleValueLabel, chart)
                SeriesBars(
                    sampleWeekdays,
                    listOf(ChartSeries("Water", List(7) { 0.0 })),
                    "Zeros",
                    sampleValueLabel,
                    chart,
                )
                SeriesLines(listOf("Today"), listOf(ChartSeries("Mood", listOf(4.0))), "One", sampleValueLabel, chart)
            }
        }
        shots.capture("series_edges")
    }
}

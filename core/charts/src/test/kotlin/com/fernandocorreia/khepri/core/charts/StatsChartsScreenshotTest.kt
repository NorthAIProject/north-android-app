package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import com.fernandocorreia.khepri.core.model.AreaDay
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class StatsChartsScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private var direction by mutableStateOf(LayoutDirection.Ltr)
    private val weekChart = Modifier.fillMaxWidth().height(140.dp)
    private val loadChart = Modifier.fillMaxWidth().height(160.dp)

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

    private val push = samplePush()
    private val pull = samplePull()

    @Composable
    private fun Plan(weeks: List<WeekColumn>, rules: List<Float> = emptyList()) {
        WeekColumns(weeks, "Planned and done sessions by week", weekChart, rules)
    }

    @Composable
    private fun Load(weeks: List<WeekLoad>) {
        LoadBars(weeks, "Working sets by week", sampleValueLabel, loadChart)
    }

    private fun areaDays(count: Int) =
        List(count) {
            AreaDay(LocalDate.of(2026, 10, 1).plusDays(it.toLong()), it % 2 == 0, it % 5 == 4, it % 3 == 0)
        }

    @Test
    fun `the parts of each day of a week, and of a month`() =
        captureAll("area_bars") {
            AreaBars(areaDays(count = 7), "Active on 6 of 7 days", 120.dp, label = { it.dayOfWeek.name.take(1) })
            AreaBars(areaDays(count = 30), "Active on 22 of 30 days", 26.dp, Modifier.padding(vertical = 12.dp))
            AreaLegend("Training", "Food", "Check-in")
        }

    private fun planWeeks(count: Int) =
        List(count) {
            val planned = if (it in 1..2) 0 else 2 + it % 3
            WeekColumn(sampleWeekLabel(it, count), planned, done = if (it % 4 == 3) planned - 1 else planned)
        }

    private fun loadWeeks(count: Int) =
        List(count) {
            WeekLoad(
                sampleWeekLabel(it, count),
                6.0 + (it * 5) % 11,
                usual = (7.0 + it * 0.3).takeIf { _ -> it in 1..count - 2 },
            )
        }

    @Test
    fun `sets per muscle over the plan band, and the two pairs`() =
        captureAll("band_bars") {
            BandBarChart(sampleBandRows())
            PairedBars(push, pull, "Push 24 sets, pull 19 sets")
        }

    @Test
    fun `bars with no band, all zeros, a scale kept from outside and a pair with an empty side`() {
        val unplanned = sampleBandRows().map { it.copy(band = null) }.take(3)
        val zeros = sampleBandRows().take(2).map { it.copy(value = 0.0, band = null, previous = null, valueText = "0") }
        shots.show {
            ChartCard {
                BandBarChart(unplanned)
                BandBarChart(zeros)
                BandBarChart(sampleBandRows().take(2), scaleMax = 12.0)
                PairedBars(push, pull.copy(value = 0.0, valueText = "0 sets"), "Push 24 sets, pull 0 sets")
                PairedBars(
                    push.copy(value = 0.0, valueText = "0 sets"),
                    pull.copy(value = 0.0, valueText = "0 sets"),
                    "None",
                )
            }
        }
        shots.capture("band_bars_edges")
    }

    @Test
    fun `planned and done sessions by week, with the plan's changes ruled off`() =
        captureAll("week_columns") { Plan(samplePlanWeeks(), rules = samplePlanRules()) }

    @Test
    fun `one week, twenty-six weeks, nothing planned at all and a long running week`() {
        shots.show {
            ChartCard {
                Plan(planWeeks(1))
                Plan(planWeeks(26), rules = listOf(2.1f, 30f))
                Plan(List(8) { WeekColumn(sampleWeekLabel(it, 8), planned = 0, done = 0) })
                Plan(samplePlanWeeks().dropLast(1) + WeekColumn("This week, so far", planned = 6, done = 7))
            }
        }
        shots.capture("week_columns_edges")
    }

    @Test fun `working sets by week against the usual week`() = captureAll("load_bars") { Load(sampleLoadWeeks()) }

    @Test
    fun `one week, twenty-six weeks, all zeros and no usual week`() {
        shots.show {
            ChartCard {
                Load(loadWeeks(1))
                Load(loadWeeks(26))
                Load(List(8) { WeekLoad(sampleWeekLabel(it, 8), 0.0) })
                Load(sampleLoadWeeks().take(3).map { it.copy(usual = null) } + WeekLoad("This week", 5.0))
            }
        }
        shots.capture("load_bars_edges")
    }

    @Test fun `a week by day`() = captureAll("day_bars") { DayBars(sampleDays(), "Water by day", weekChart) }
}

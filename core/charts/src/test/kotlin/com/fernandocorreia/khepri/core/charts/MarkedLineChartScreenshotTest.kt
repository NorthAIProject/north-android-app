package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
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
class MarkedLineChartScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private var direction by mutableStateOf(LayoutDirection.Ltr)

    @Composable
    private fun Line(
        points: List<MarkedPoint>,
        raw: List<DatedValue> = emptyList(),
        rules: List<DateRule> = emptyList(),
    ) {
        MarkedLineChart(
            points = points,
            description = "Estimated max by day",
            dateLabel = sampleDateLabel,
            valueLabel = sampleValueLabel,
            modifier = Modifier.fillMaxWidth().height(180.dp),
            rawPoints = raw,
            rules = rules,
        )
    }

    @Test
    fun `a lift with records and plan changes, and weight under its trend`() {
        shots.show {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                ChartCard {
                    Line(sampleLift(), rules = sampleRules())
                    Line(sampleWeightTrend(), raw = sampleWeighIns())
                }
            }
        }
        shots.capture("marked_line_chart_light")
        shots.appearance = Appearance.Dark
        shots.capture("marked_line_chart_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("marked_line_chart_2x")
        shots.fontScale = 1f
        direction = LayoutDirection.Rtl
        shots.capture("marked_line_chart_rtl")
    }

    @Test
    fun `one point, two points, a flat line, a year and raw readings alone`() {
        val flat = List(9) { MarkedPoint(SAMPLE_START.plusDays(3L * it), 90.0) }
        val year =
            List(52) { MarkedPoint(SAMPLE_START.minusWeeks(52L - it), 100.0 + it * 0.4 + (it % 5) * 0.8, it % 13 == 0) }
        shots.show {
            ChartCard {
                val small = Modifier.fillMaxWidth().height(120.dp)
                listOf(sampleLift().take(1), sampleLift().take(2), flat, year).forEach {
                    MarkedLineChart(it, "Estimated max by day", sampleDateLabel, sampleValueLabel, small)
                }
                MarkedLineChart(
                    emptyList(),
                    "Weight",
                    sampleDateLabel,
                    sampleValueLabel,
                    small,
                    sampleWeighIns().take(3),
                )
            }
        }
        shots.capture("marked_line_chart_edges")
    }
}

/** A card on the page background, as a chart sits on a screen. */
@Composable
internal fun ChartCard(content: @Composable () -> Unit) {
    Surface(color = KhepriTheme.colors.background) {
        Column(Modifier.padding(16.dp)) {
            Surface(color = KhepriTheme.colors.card) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { content() }
            }
        }
    }
}

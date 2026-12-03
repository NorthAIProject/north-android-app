package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import java.time.Duration
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class TrendLineChartScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val at = Instant.parse("2026-11-26T07:00:00Z")
    private val label = { low: String, high: String -> "Range $low to $high" }

    @Test
    fun `wandering, falling, time-spaced, flat and single-point lines, in light and dark`() {
        shots.show {
            Surface(color = KhepriTheme.colors.background) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Surface(color = KhepriTheme.colors.card) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            val chart = Modifier.fillMaxWidth().height(36.dp)
                            TrendLineChart(
                                sampleTrend(),
                                label,
                                chart,
                                unit = "kg",
                                color = KhepriTheme.colors.dayStand,
                            )
                            TrendLineChart(
                                fallingTrend(),
                                label,
                                chart,
                                unit = "kg",
                                color = KhepriTheme.colors.dayStand,
                            )
                            TrendLineChart(
                                listOf(
                                    TrendPoint(at, 72.0),
                                    TrendPoint(at.plus(Duration.ofHours(10)), 73.0),
                                    TrendPoint(at.plus(Duration.ofDays(7)), 71.0),
                                ),
                                label,
                                chart,
                                color = KhepriTheme.colors.dayMove,
                            )
                            TrendLineChart(
                                listOf(TrendPoint(at.minus(Duration.ofDays(2)), 2.0), TrendPoint(at, 2.0)),
                                label,
                                chart,
                                color = KhepriTheme.colors.daySleep,
                            )
                            TrendLineChart(
                                listOf(TrendPoint(at, 118.0)),
                                label,
                                chart,
                                color = KhepriTheme.colors.dayMove,
                            )
                            TrendLineChart(fallingTrend(), label, Modifier.fillMaxWidth().height(120.dp))
                        }
                    }
                }
            }
        }
        shots.capture("trend_line_chart_light")
        shots.appearance = Appearance.Dark
        shots.capture("trend_line_chart_dark")
    }
}

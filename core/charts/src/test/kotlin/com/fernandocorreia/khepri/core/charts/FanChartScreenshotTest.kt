package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class FanChartScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val today = SAMPLE_START.plusDays(60)
    private val logged = List(12) { DatedValue(SAMPLE_START.plusDays(5L * it), 120.0 + it * 1.5 + (it % 3)) }
    private val ahead =
        List(9) {
            val mid = 138.0 + it * 0.6
            DatedRange(today.plusWeeks(it.toLong()), mid - it * 0.7, mid, mid + it * 0.9)
        }

    @Composable
    private fun Fan(logged: List<DatedValue>, ahead: List<DatedRange>) {
        FanChart(
            logged,
            ahead,
            DateRule(today, "Today"),
            "Barbell Squat",
            sampleDateLabel,
            sampleValueLabel,
            Modifier.fillMaxWidth().height(180.dp),
        )
    }

    @Test
    fun `a lift and its range ahead, one day logged, and no forecast`() {
        shots.show {
            ChartCard {
                Fan(logged, ahead)
                Fan(logged.takeLast(1), ahead)
                Fan(logged, emptyList())
            }
        }
        shots.capture("fan_chart_light")
        shots.appearance = Appearance.Dark
        shots.capture("fan_chart_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("fan_chart_2x")
    }
}

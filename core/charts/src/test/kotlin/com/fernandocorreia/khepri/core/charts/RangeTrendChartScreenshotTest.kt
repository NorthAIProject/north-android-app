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
class RangeTrendChartScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)

    @Composable
    private fun Trend(stretches: List<List<DatedRange>>, readings: List<DatedValue> = emptyList()) {
        RangeTrendChart(
            stretches,
            readings,
            "Body fat",
            sampleDateLabel,
            sampleValueLabel,
            Modifier.fillMaxWidth().height(180.dp),
        )
    }

    @Test
    fun `a method that changed with two scans, plain numbers, and one day alone`() {
        val plain = sampleStretches.flatten().map { it.copy(low = it.mid, high = it.mid) }
        shots.show {
            ChartCard {
                Trend(sampleStretches, sampleReadings)
                Trend(listOf(plain))
                Trend(listOf(sampleStretches.first().take(1)))
            }
        }
        shots.capture("range_trend_light")
        shots.appearance = Appearance.Dark
        shots.capture("range_trend_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("range_trend_2x")
    }
}

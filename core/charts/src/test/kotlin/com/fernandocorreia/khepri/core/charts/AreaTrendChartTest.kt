package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class AreaTrendChartTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private var direction by mutableStateOf(LayoutDirection.Ltr)
    private val chart = Modifier.fillMaxWidth().height(120.dp)

    @Test
    fun `from zero, around the values, one value and none`() {
        val steps = sampleSteps()
        val breaths = steps.mapIndexed { day, step -> step.copy(value = 41.0 + day * 0.1) }
        shots.show {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                ChartCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AreaTrendChart(steps, "Steps", chart)
                        AreaTrendChart(breaths, "VO2 max", chart, fromZero = false)
                        AreaTrendChart(steps.take(1), "One day", chart)
                        AreaTrendChart(emptyList(), "Nothing", chart)
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("Steps").assertExists()
        compose.onNodeWithContentDescription("Nothing").assertDoesNotExist()
        shots.capture("area_trend_light")
        shots.appearance = Appearance.Dark
        shots.capture("area_trend_dark")
        shots.appearance = Appearance.Light
        direction = LayoutDirection.Rtl
        shots.capture("area_trend_rtl")
    }

    @Test
    fun `the range is iOS's`() {
        assertEquals(0.0..9_000.0, trendSpan(listOf(3_000.0, 9_000.0), fromZero = true))
        assertEquals(0.0..1.0, trendSpan(listOf(0.0), fromZero = true))
        assertEquals(38.0..50.0, trendSpan(listOf(41.0, 47.0), fromZero = false))
        assertEquals(39.0..43.0, trendSpan(listOf(41.0), fromZero = false))
    }
}

package com.fernandocorreia.khepri.feature.progress.ui.area

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.InsightsArea
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.progress.ui.CLOCK
import com.fernandocorreia.khepri.feature.progress.ui.areaPage
import com.fernandocorreia.khepri.feature.progress.ui.body
import com.fernandocorreia.khepri.feature.progress.ui.eating
import com.fernandocorreia.khepri.feature.progress.ui.lifting
import com.fernandocorreia.khepri.feature.progress.ui.stats.loaded
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every area's page: light, dark in Portuguese, and at large text. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AreaScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private var state by mutableStateOf(full(InsightsArea.Body))

    private fun full(area: InsightsArea) =
        AreaUiState(
            area,
            range = "month",
            page = loaded(areaPage(area)),
            trend = loaded(body()),
            lifting = loaded(lifting()),
            eating = loaded(eating()),
            zone = CLOCK.zone,
        )

    private fun everyArea(look: String) {
        shots.show { key(state.area) { AreaContent(state, onEvent = {}) } }
        InsightsArea.entries.forEach { area ->
            state = full(area)
            shots.capture("area_${area.key}_$look")
        }
    }

    @Test @Config(qualifiers = "w360dp-h2400dp-xhdpi") fun light() = everyArea("light")

    @Test
    @Config(qualifiers = "w360dp-h2400dp-xhdpi")
    fun `dark in Portuguese`() {
        shots.appearance = Appearance.Dark
        shots.language = "pt-PT"
        everyArea("dark_pt_pt")
    }

    @Test
    @Config(qualifiers = "w360dp-h4200dp-xhdpi")
    fun `large text`() {
        shots.fontScale = 2f
        everyArea("2x")
    }
}

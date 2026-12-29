package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.today.domain.model.BloodPressure
import com.fernandocorreia.khepri.feature.today.domain.model.SoreArea
import com.fernandocorreia.khepri.feature.today.ui.day
import com.fernandocorreia.khepri.feature.today.ui.fullDay
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class BodyCardTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val sore = listOf(SoreArea("quads", 2), SoreArea("lower_back", 1), SoreArea("jaw", 3))
    private var body by mutableStateOf(fullDay().body.copy(soreness = sore, bloodPressure = BloodPressure(122, 79)))
    private var updates = 0

    private fun show() = shots.show { BodyCard(body, onUpdate = { updates++ }, onHorizon = {}) }

    @Test
    fun `with everything, and with each part missing`() {
        show()
        compose.onNodeWithText("122/79 mmHg").assertExists()
        compose.onNodeWithText("Quads · Sore").assertExists()
        compose.onNodeWithText("jaw · Painful").assertExists()
        shots.capture("body_card_light")
        shots.appearance = Appearance.Dark
        shots.capture("body_card_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.capture("body_card_pt_pt")
        shots.fontScale = 2f
        shots.capture("body_card_2x_pt_pt")
        shots.fontScale = 1f
        shots.language = "en"
        body = body.copy(heightCm = null, bmi = null, bmiCategory = null, soreness = emptyList(), bloodPressure = null)
        shots.capture("body_card_no_height")
        body = day().body.copy(bloodPressure = BloodPressure(122, 79))
        shots.capture("body_card_pressure_only")
        compose.onNodeWithTag("body-add-height").assertDoesNotExist()
    }

    @Test
    fun `Update body and Add height open the sheet`() {
        body = body.copy(heightCm = null, bmi = null, bmiCategory = null)
        show()
        compose.onNodeWithTag("body-update").performClick()
        compose.onNodeWithTag("body-add-height").performClick()
        assertEquals(2, updates)
    }
}

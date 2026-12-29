package com.fernandocorreia.khepri.feature.today.ui.body

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.today.domain.model.SoreArea
import com.fernandocorreia.khepri.feature.today.ui.OFFLINE
import com.fernandocorreia.khepri.feature.today.ui.TODAY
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
@Config(qualifiers = "w360dp-h1000dp-xhdpi")
class BodyScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val filled =
        BodyUiState(
            TODAY,
            body = fullDay().body.copy(soreness = listOf(SoreArea("quads", 2), SoreArea("jaw", 3))),
            notes = mapOf(BodySection.Soreness to BodyNote.Saved),
        )
    private var state by mutableStateOf(filled)
    private val events = mutableListOf<BodyEvent>()

    private fun show() = shots.show {
        BodyContent(
            state,
            onEvent = {
                events += it
                if (it is BodyEvent.Target) state = state.copy(target = it.text)
            },
        )
    }

    @Test
    fun `filled, empty and refused`() {
        show()
        shots.capture("body_light")
        shots.appearance = Appearance.Dark
        shots.capture("body_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.capture("body_pt_pt")
        shots.language = "en"
        state = BodyUiState(TODAY, body = day().body)
        shots.capture("body_empty")
        state =
            filled.copy(
                target = "19",
                systolic = 90,
                diastolic = 90,
                notes =
                    mapOf(
                        BodySection.Soreness to BodyNote.Sending,
                        BodySection.Target to BodyNote.Refused(OFFLINE.error),
                    ),
            )
        shots.capture("body_refused")
        compose.onNodeWithTag("body-save-target").assertIsNotEnabled()
        compose.onNodeWithTag("body-save-pressure").assertIsNotEnabled()
        compose.onNodeWithTag("body-severity-1").assertIsNotEnabled()
        compose.onNodeWithTag("body-done").assertIsNotEnabled()
    }

    @Test
    @Config(qualifiers = "w360dp-h2000dp-xhdpi")
    fun `with large text`() {
        shots.fontScale = 2f
        show()
        shots.capture("body_2x")
    }

    @Test
    fun `each control says what was asked`() {
        state = filled.copy(target = "68")
        show()
        listOf("body-measurements", "body-severity-1", "body-severity-3", "body-clear-quads", "body-save-target")
            .forEach {
                compose.onNodeWithTag(it).performScrollTo().performClick()
            }
        compose.onNodeWithTag("body-region").performScrollTo().performClick()
        state = state.copy(isPickingRegion = true)
        compose.onNodeWithText("Lower back").performClick()
        compose.onNodeWithTag("body-target").performTextReplacement("71,5")
        compose.onNodeWithTag("body-save-pressure").performScrollTo().performClick()
        compose.onNodeWithTag("body-done").performClick()
        assertEquals(
            listOf(
                BodyEvent.OpenMeasurements,
                BodyEvent.Sore(1),
                BodyEvent.Sore(3),
                BodyEvent.Clear("quads"),
                BodyEvent.SaveTarget,
                BodyEvent.PickRegion(open = true),
                BodyEvent.Region("lower_back"),
                BodyEvent.Target("71,5"),
                BodyEvent.SavePressure,
                BodyEvent.Done,
            ),
            events,
        )
    }
}

package com.fernandocorreia.khepri.feature.training.ui

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.training.ui.markdone.MarkDoneContent
import com.fernandocorreia.khepri.feature.training.ui.markdone.MarkDoneUiState
import com.fernandocorreia.khepri.feature.training.ui.picker.PickerContent
import com.fernandocorreia.khepri.feature.training.ui.picker.PickerUiState
import com.fernandocorreia.khepri.feature.training.ui.prescription.PrescriptionContent
import com.fernandocorreia.khepri.feature.training.ui.prescription.PrescriptionUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class TrainingSheetsScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)

    /** Light, dark, then large Portuguese text. */
    private fun everyVariant(name: String) {
        shots.capture(name)
        shots.appearance = Appearance.Dark
        shots.capture("${name}_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.fontScale = 2f
        shots.capture("${name}_2x_pt_pt")
        shots.language = "en"
        shots.fontScale = 1f
    }

    @Test
    fun `the exercise picker`() {
        val rows =
            listOf(listing("push-up", "Push-Up", hasArt = true), listing("row", "Bent-Over Row, chest supported"))
        var state by mutableStateOf(PickerUiState(suggested = rows, art = mapOf("push-up" to artwork)))
        shots.show { OnBackground { PickerContent(state, onEvent = {}) } }
        everyVariant("picker")
        state = PickerUiState(isSwap = true, query = "zzz", found = emptyList())
        shots.capture("picker_nothing")
        state = PickerUiState(error = AppError.Network(interrupted = false))
        shots.capture("picker_failed")
    }

    @Test
    fun `sets, reps and rest`() {
        var state by mutableStateOf(PrescriptionUiState("Goblet squat", 3, "8-12", 90, isLoaded = true))
        shots.show { OnBackground { PrescriptionContent(state, onEvent = {}) } }
        everyVariant("prescription")
        state = state.copy(reps = " ")
        compose.onNodeWithTag("sheet-save").assertIsNotEnabled()
    }

    @Test
    fun `mark as done`() {
        var state by mutableStateOf(MarkDoneUiState())
        shots.show { OnBackground { MarkDoneContent(state, onEvent = {}) } }
        everyVariant("mark_done")
        state = MarkDoneUiState(45, error = AppError.Network(interrupted = false))
        shots.capture("mark_done_failed")
    }
}

@Composable
private fun OnBackground(content: @Composable () -> Unit) {
    Surface(
        color = KhepriTheme.colors.card,
        contentColor = KhepriTheme.colors.cardForeground,
        content = content,
    )
}

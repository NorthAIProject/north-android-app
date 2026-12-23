package com.fernandocorreia.khepri.feature.training.ui.exercise

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.training.ui.pushUp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class ExerciseScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private var screen by mutableStateOf(ExerciseUiState(Loadable.Content(pushUp), playing = false))

    private fun show() = shots.show { ExerciseContent(screen, onEvent = {}) }

    @Test
    fun `content in both appearances and Portuguese`() {
        show()
        shots.capture("exercise_content_light")
        shots.appearance = Appearance.Dark
        shots.capture("exercise_content_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.capture("exercise_content_pt_pt")
    }

    @Test
    @Config(qualifiers = "w360dp-h1500dp-xhdpi")
    fun `content at large text`() {
        show()
        shots.fontScale = 2f
        shots.capture("exercise_content_2x")
    }

    @Test
    fun `loading, failed, and one with no drawing, steps or video`() {
        show()
        screen = ExerciseUiState()
        shots.capture("exercise_loading")
        screen = ExerciseUiState(Loadable.Failed(AppError.Network(interrupted = false)))
        shots.capture("exercise_failed")
        screen = ExerciseUiState(Loadable.Content(pushUp.copy(instructions = "", videoUrl = null, art = null)))
        shots.capture("exercise_plain")
    }
}

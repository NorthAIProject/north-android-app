package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NewCheckScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private var state by mutableStateOf(previewNewCheck)

    private fun show() = shots.show {
        Surface(color = KhepriTheme.colors.card, contentColor = KhepriTheme.colors.cardForeground) {
            NewCheckContent(state, onEvent = {}, hasCamera = true)
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h1500dp-xhdpi")
    fun `the form filled, dark, large, and new`() {
        show()
        shots.capture("new_check")
        compose.onNodeWithTag("pose-front").assertContentDescriptionEquals("Front, Now")
        shots.appearance = Appearance.Dark
        shots.capture("new_check_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.fontScale = 2f
        shots.capture("new_check_2x_pt_pt")
        compose.onNodeWithTag("progress-arm").performScrollTo()
        shots.capture("new_check_numbers_2x_pt_pt")
        shots.language = "en"
        shots.fontScale = 1f
        state = NewCheckUiState(previewNewCheck.today)
        shots.capture("new_check_new")
    }

    @Test
    @Config(qualifiers = "w360dp-h1500dp-xhdpi")
    fun `what goes on and what went wrong`() {
        state = previewNewCheck.copy(work = FormWork.Estimating, estimate = null, last = emptyMap())
        show()
        shots.capture("new_check_estimating")
        state =
            previewNewCheck.copy(
                draft = CheckDraft(typed = mapOf(Measure.Waist to "8o")),
                chosen =
                    previewNewCheck.chosen.copy(
                        preparing = setOf(Pose.Side),
                        problems = mapOf(Pose.Back to PhotoProblem.Unreadable),
                    ),
                estimate = null,
                estimateError = AppError.Network(interrupted = false),
                error = AppError.FieldValidation("That date is in the future.", emptyMap()),
            )
        shots.capture("new_check_wrong")
        state = previewNewCheck.copy(work = FormWork.Saving)
        shots.capture("new_check_saving")
    }

    @Test
    @Config(qualifiers = "w360dp-h900dp-xhdpi")
    fun `where a photo comes from`() {
        state = previewNewCheck.copy(overlay = FormOverlay.Source(Pose.Front))
        show()
        shots.captureScreen("new_check_source")
    }
}

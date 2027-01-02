package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.progress.domain.model.AgeGate
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPerson
import com.fernandocorreia.khepri.feature.progress.domain.model.EquationProfile
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.NumberProblem
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoRefusal
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingAnswer
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.ui.check.PhotoGate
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
            NewCheckContent(state, onEvent = {}, hasCamera = true, onUnlock = {})
        }
    }

    /** Light, dark, then large Portuguese text. */
    private fun everyVariant(name: String) {
        shots.capture(name)
        shots.appearance = Appearance.Dark
        shots.capture("${name}_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.fontScale = 2f
        shots.capture("${name}_2x_pt_pt")
    }

    /** The end of the form, where the buttons are and what came of them. */
    private fun captureEnd(name: String) {
        compose.onNodeWithTag("progress-back").performScrollTo()
        shots.capture(name)
    }

    private fun inEnglish() {
        shots.language = "en"
        shots.fontScale = 1f
    }

    @Test
    @Config(qualifiers = "w360dp-h1100dp-xhdpi")
    fun `the numbers, filled in, as they open, and for others`() {
        show()
        everyVariant("new_check_numbers")
        compose.onNodeWithTag("progress-next").performScrollTo()
        shots.capture("new_check_numbers_end_2x_pt_pt")
        inEnglish()
        state = NewCheckUiState(previewNewCheck.today, units = StatsUnits.Metric)
        shots.capture("new_check_numbers_new")
        state =
            previewNewCheck.copy(
                draft =
                    CheckDraft(
                        typed =
                            mapOf(
                                Measure.Height to "65",
                                Measure.Weight to "9999",
                                Measure.Waist to "8o",
                                Measure.Neck to "13",
                                Measure.Hips to "38",
                            ),
                        profile = EquationProfile.Female,
                    ),
                units = StatsUnits.Imperial,
                person = CheckPerson(ageGate = AgeGate.Under18),
                isMoreOpen = true,
                fields =
                    mapOf(
                        Measure.Weight to FieldProblem.Typed(NumberProblem.OutOfBounds),
                        Measure.Waist to FieldProblem.Typed(NumberProblem.NotANumber),
                    ),
                dateProblem = "That date is in the future.",
            )
        shots.capture("new_check_numbers_wrong")
    }

    @Test
    @Config(qualifiers = "w360dp-h1900dp-xhdpi")
    fun `the photos, with a face found and one to be placed`() {
        state = previewPhotosStep
        show()
        compose.onNodeWithTag("preview-front").assertExists()
        everyVariant("new_check_photos")
        compose.onNodeWithTag("progress-save").performScrollTo()
        shots.capture("new_check_photos_end_2x_pt_pt")
        inEnglish()
        state =
            previewPhotosStep.copy(gate = PhotoGate(), lastFrames = emptyMap(), chosen = Chosen(), masks = emptyMap())
        shots.capture("new_check_photos_none")
    }

    @Test
    @Config(qualifiers = "w360dp-h1900dp-xhdpi")
    fun `photos that are only kept, or wait for AI data sharing`() {
        val nobody = Outcome.Ok(PhotoReader("Anthropic (Claude)", own = false, readsBodyFat = false))
        state = previewPhotosStep.copy(reader = nobody)
        show()
        captureEnd("new_check_photos_kept")
        state = previewPhotosStep.copy(isSharingOff = true)
        captureEnd("new_check_photos_sharing_off")
        state = previewPhotosStep.copy(reader = Outcome.Err(AppError.Network(interrupted = false)))
        captureEnd("new_check_photos_reader_unknown")
    }

    @Test
    @Config(qualifiers = "w360dp-h1900dp-xhdpi")
    fun `what goes on and what went wrong`() {
        state = previewPhotosStep.copy(work = FormWork.Reading)
        show()
        captureEnd("new_check_reading")
        val refused =
            ReadingAnswer.Refused(
                setOf(PhotoRefusal.TooDark, PhotoRefusal.LooseClothing),
                listOf("Stand facing a window.", "Wear something close to the body."),
            )
        state = previewPhotosStep.copy(problem = FormProblem.Refused(refused))
        captureEnd("new_check_refused")
        shots.appearance = Appearance.Dark
        shots.capture("new_check_refused_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.fontScale = 2f
        captureEnd("new_check_refused_2x_pt_pt")
        inEnglish()
        state =
            previewPhotosStep.copy(
                chosen =
                    previewPhotosStep.chosen.copy(
                        preparing = setOf(Pose.Side),
                        problems = mapOf(Pose.Back to PhotoProblem.Unreadable),
                    ),
                masks = mapOf(Pose.Front to MaskedFrame()),
                problem = FormProblem.ReadFailed,
            )
        captureEnd("new_check_photos_wrong")
    }

    @Test
    @Config(qualifiers = "w360dp-h900dp-xhdpi")
    fun `where a photo comes from, and the equations`() {
        state = previewPhotosStep.copy(overlay = FormOverlay.Source(Pose.Front))
        show()
        shots.captureScreen("new_check_source")
        state = previewNewCheck.copy(overlay = FormOverlay.Equation)
        shots.captureScreen("new_check_equation")
        state = previewNewCheck.copy(overlay = FormOverlay.Discard)
        shots.captureScreen("new_check_discard")
        state = NewCheckUiState(previewNewCheck.today, hasNoUnits = true)
        shots.capture("new_check_units_unknown")
    }
}

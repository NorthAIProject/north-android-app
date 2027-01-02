package com.fernandocorreia.khepri.feature.progress.ui.check.result

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.progress.domain.model.AgeGate
import com.fernandocorreia.khepri.feature.progress.domain.model.BmiBand
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyComposition
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyFat
import com.fernandocorreia.khepri.feature.progress.domain.model.FatConfidence
import com.fernandocorreia.khepri.feature.progress.domain.model.FatSource
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.Span
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.ui.check.PhotoGate
import com.fernandocorreia.khepri.feature.progress.ui.check.previewChecks
import com.fernandocorreia.khepri.feature.progress.ui.check.previewComposition
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CheckResultScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private var state by mutableStateOf(previewResult)

    private fun show() = shots.show { CheckResultContent(state, onEvent = {}, onUnlock = {}) }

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

    private fun scrollTo(tag: String) = compose.onNodeWithTag(tag).performScrollTo()

    private fun of(check: ProgressCheck) = CheckResultUiState(PageState(Loadable.Content(ShownCheck(check))))

    private fun of(composition: BodyComposition) =
        of(previewChecks.checks[0].copy(photos = emptyMap(), reading = null, composition = composition))

    @Test
    @Config(qualifiers = "w360dp-h2200dp-xhdpi")
    fun `a check by tape and photos`() {
        show()
        everyVariant("check_result")
        scrollTo("progress-result-delete")
        shots.capture("check_result_end_2x_pt_pt")
    }

    @Test
    @Config(qualifiers = "w360dp-h1900dp-xhdpi")
    fun `a tape and photos that disagree`() {
        val fat = BodyFat(Span(14.0, 25.0), FatSource.Hybrid, FatConfidence.Low, agrees = false)
        state =
            previewResult.copy(
                page =
                    PageState(
                        Loadable.Content(
                            ShownCheck(
                                previewChecks.checks[0].copy(
                                    composition = previewComposition.copy(tapePct = 24.6, bodyFat = fat)
                                )
                            )
                        )
                    )
            )
        show()
        everyVariant("check_result_conflict")
    }

    @Test
    @Config(qualifiers = "w360dp-h1500dp-xhdpi")
    fun `a check by tape alone, in pounds, and ones without a range`() {
        val tape = previewComposition.copy(bodyFat = BodyFat(Span(14.0, 21.0), FatSource.Tape, FatConfidence.TapeOnly))
        state = of(tape).copy(units = StatsUnits.Imperial)
        show()
        shots.capture("check_result_tape")
        state = of(BodyComposition(bmi = 21.0, bmiBand = BmiBand.Healthy, waistToHeight = 0.44))
        shots.capture("check_result_no_tape")
        state = of(BodyComposition(ageGate = AgeGate.Under18, bmi = 21.0, waistToHeight = 0.44))
        shots.capture("check_result_under_18")
        state = of(BodyComposition(ageGate = AgeGate.BirthDate, bmi = 21.0, waistToHeight = 0.44))
        shots.capture("check_result_no_birth_date")
    }

    @Test
    @Config(qualifiers = "w360dp-h900dp-xhdpi")
    fun `locked photos, the question to delete, and no connection`() {
        state = previewResult.copy(gate = PhotoGate(), photos = emptyMap())
        show()
        scrollTo("progress-unlock")
        shots.capture("check_result_locked")
        state = previewResult.copy(isAsking = true)
        shots.captureScreen("check_result_delete")
        state = CheckResultUiState(PageState(Loadable.Failed(AppError.Network(interrupted = false))))
        shots.capture("check_result_failed")
    }
}

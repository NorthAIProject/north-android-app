package com.fernandocorreia.khepri.feature.coach.ui.decisions

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionCalibration
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionDraft
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionHeld
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionLog
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class DecisionsScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val looked =
        sampleDecision()
            .copy(id = "d2", title = "Morning or evening runs", outcome = "Mornings stuck.", held = DecisionHeld.Yes)
    private val log = DecisionLog(listOf(sampleDecision(), looked), DecisionCalibration(4, 2, 1))
    private var list by mutableStateOf(DecisionsUiState(log = Loadable.Content(log), zone = ZoneId.of("Europe/Lisbon")))
    private var one by mutableStateOf(DecisionUiState())

    private fun showList() = shots.show { DecisionsContent(list, onEvent = {}) }

    private fun showOne() = shots.show { DecisionContent(one, onEvent = {}) }

    private fun captureAll(name: String) {
        shots.capture(name)
        shots.appearance = Appearance.Dark
        shots.capture("${name}_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("${name}_2x")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        shots.capture("${name}_pt_pt")
        shots.language = "en"
    }

    @Test
    fun `the log with its calibration, one waiting to be looked back on`() {
        showList()
        captureAll("decisions_content")
    }

    @Test
    fun `nothing written down yet, and a refresh that failed`() {
        showList()
        list = list.copy(log = Loadable.Content(DecisionLog(emptyList(), DecisionCalibration(0, 0, 0))))
        captureAll("decisions_empty")
        list = list.copy(log = Loadable.Content(log), problem = AppError.Network(interrupted = false))
        shots.capture("decisions_problem")
    }

    @Test
    fun `loading, then a log that did not load`() {
        showList()
        compose.mainClock.autoAdvance = false
        list = DecisionsUiState()
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(500)
        shots.capture("decisions_loading")
        compose.mainClock.autoAdvance = true
        list = DecisionsUiState(log = Loadable.Failed(AppError.Network(interrupted = false)))
        captureAll("decisions_failed")
    }

    @Test
    fun `the new decision sheet`() {
        showList()
        list = list.copy(creating = DecisionForm(DecisionDraft(title = "Half marathon in March")))
        compose.waitForIdle()
        shots.captureScreen("decisions_new")
    }

    @Test
    fun `one decision, being looked back on, and one refused`() {
        showOne()
        one =
            DecisionUiState(
                decision = Loadable.Content(sampleDecision()),
                form =
                    DecisionForm(
                        DecisionDraft.of(sampleDecision())
                            .copy(outcome = "March. The knee held up.", held = DecisionHeld.Partly)
                    ),
            )
        captureAll("decision_content")
        one =
            one.copy(
                form =
                    one.form?.copy(
                        draft = DecisionDraft(),
                        error = AppError.FieldValidation("invalid", mapOf("title" to "Name the decision.")),
                    )
            )
        shots.capture("decision_refused")
    }

    @Test
    fun `the end of one decision, where Did it hold is, at 2x and in pt-PT`() {
        showOne()
        one =
            DecisionUiState(
                decision = Loadable.Content(sampleDecision()),
                form = DecisionForm(DecisionDraft.of(sampleDecision()).copy(held = DecisionHeld.Partly)),
            )
        shots.fontScale = 2f
        compose.onNodeWithTag("decision-held-no").performScrollTo()
        shots.capture("decision_end_2x")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        compose.onNodeWithTag("decision-held-no").performScrollTo()
        shots.capture("decision_end_pt_pt")
    }

    @Test
    fun `one loading, then one that did not load`() {
        // Shown on a still screen first: a composition that starts on a running spinner draws blank.
        one = DecisionUiState(decision = Loadable.Failed(AppError.Network(interrupted = false)))
        showOne()
        compose.mainClock.autoAdvance = false
        one = DecisionUiState(decision = Loadable.Loading)
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(500)
        shots.capture("decision_loading")
        compose.mainClock.autoAdvance = true
        one = DecisionUiState(decision = Loadable.Failed(AppError.NotFound("Decision not found.")))
        captureAll("decision_failed")
    }
}

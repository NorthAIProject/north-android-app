package com.fernandocorreia.khepri.feature.coach.ui.quick

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.coach.domain.model.ApprovalCall
import com.fernandocorreia.khepri.feature.coach.domain.model.Role
import com.fernandocorreia.khepri.feature.coach.domain.model.ToolApproval
import com.fernandocorreia.khepri.feature.coach.ui.thread.DisplayMessage
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadPhase
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class QuickCoachScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private var state by mutableStateOf(QuickCoachUiState(open = true))
    private var orb by mutableStateOf(Orb.WithHint)

    private val question = DisplayMessage("u1", Role.User, "How many rest days should I take?")
    private val answered =
        QuickCoachUiState(
            open = true,
            conversationId = "c1",
            thread =
                ThreadUiState(
                    phase = ThreadPhase.Ready,
                    messages =
                        listOf(
                            question,
                            DisplayMessage(
                                "c1",
                                Role.Coach,
                                "Two, with **one** after your long run. Walk on the other.",
                            ),
                        ),
                ),
        )

    private fun showOverlay() {
        shots.show {
            Surface(Modifier.fillMaxSize(), color = KhepriTheme.colors.background) {
                Text("Today", Modifier.padding(16.dp))
                QuickCoachOverlay(state, onEvent = {}, onOpenChat = {}, onExercise = {})
            }
        }
    }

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
    fun `the orb, with its hint and without`() {
        shots.show {
            Surface(color = KhepriTheme.colors.background) {
                Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.BottomEnd) {
                    CoachOrb(hint = orb == Orb.WithHint, onTap = {}, onHold = {})
                }
            }
        }
        captureAll("coach_orb_hint")
        orb = Orb.Shown
        shots.capture("coach_orb")
    }

    @Test
    fun `open with nothing asked, then a message that could not go`() {
        showOverlay()
        captureAll("quick_coach_empty")
        state = state.copy(draft = "How many rest days should I take?", notice = AppError.Network(interrupted = false))
        captureAll("quick_coach_notice")
    }

    @Test
    fun `an answer, then one longer than the card`() {
        state = answered
        showOverlay()
        captureAll("quick_coach_reply")
        val long = List(30) { "Set ${it + 1}: eight slow squats, then rest two minutes." }.joinToString("\n\n")
        state =
            answered.copy(
                thread = answered.thread?.copy(messages = listOf(question, DisplayMessage("c1", Role.Coach, long)))
            )
        captureAll("quick_coach_long")
    }

    @Test
    fun `the coach asks before it writes`() {
        state =
            answered.copy(
                thread =
                    ThreadUiState(
                        phase = ThreadPhase.Ready,
                        messages = listOf(DisplayMessage("u1", Role.User, "Log my lunch")),
                        pendingApproval = ToolApproval("m9", listOf(ApprovalCall("log_meal", "Log your lunch"))),
                    )
            )
        showOverlay()
        captureAll("quick_coach_approval")
    }
}

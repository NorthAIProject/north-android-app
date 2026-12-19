package com.fernandocorreia.khepri.feature.auth.ui.sharing

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.auth.domain.model.ConsentChoice
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class AiDataSharingPageTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val events = mutableListOf<AiDataSharingEvent>()
    private val allowed = AiDataSharingUiState(listOf("Anthropic", "Google"), ConsentChoice.Allowed)
    private var state by mutableStateOf(allowed)

    private fun show() = shots.show { AiDataSharingContent(state, { events += it }, onBack = {}) }

    @Test
    fun `the page in every variant, and scrolled to the switch`() {
        show()
        shots.capture("ai_data_sharing")
        shots.appearance = Appearance.Dark
        shots.capture("ai_data_sharing_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("ai_data_sharing_2x")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        shots.capture("ai_data_sharing_pt_pt")
        shots.language = "en"
        compose.onNodeWithTag("ai-consent-toggle").performScrollTo()
        shots.capture("ai_data_sharing_switch")
    }

    @Test
    fun `a refused answer and an answer that never loaded`() {
        state = allowed.copy(error = AppError.Server(status = 500, message = "Try later.", code = null))
        show()
        compose.onNodeWithTag("ai-consent-toggle").performScrollTo()
        shots.capture("ai_data_sharing_refused")
        state = AiDataSharingUiState(error = AppError.Network(interrupted = false))
        compose.onNodeWithTag("ai-data-sharing-retry").performScrollTo()
        shots.capture("ai_data_sharing_failed")
    }

    @Test
    fun `the switch sends the answer, and is off limits before the answer is known`() {
        show()
        compose.onNodeWithTag("ai-consent-toggle").performScrollTo().assertIsOn().performClick()
        assertEquals(listOf<AiDataSharingEvent>(AiDataSharingEvent.Allow(false)), events)
        state = AiDataSharingUiState(error = AppError.Network(interrupted = false))
        compose.onNodeWithTag("ai-consent-toggle").assertIsNotEnabled()
        compose.onNodeWithTag("ai-data-sharing-retry").performScrollTo().performClick()
        assertEquals(AiDataSharingEvent.Retry, events.last())
    }
}

package com.fernandocorreia.khepri.feature.settings.ui.ai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.settings.domain.model.AiSettings
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class AiProviderPageTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val events = mutableListOf<AiProviderEvent>()
    private var state by mutableStateOf(loaded(previewAi))

    private fun loaded(settings: AiSettings) = Editable(settings, settings)

    private fun show() = shots.show { AiProviderContent(state, { events += it }, onBack = {}) }

    private val withProblem =
        previewAi.copy(
            current =
                previewAi.current?.copy(
                    supportsTools = false,
                    lastError = "The provider said the key is invalid (401).",
                )
        )

    @Test
    fun `the key in use in every variant`() {
        show()
        shots.capture("ai_provider")
        shots.appearance = Appearance.Dark
        shots.capture("ai_provider_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("ai_provider_2x")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        shots.capture("ai_provider_pt_pt")
    }

    @Test
    fun `tools not supported with the last problem, checking, Khepri's providers, off, loading and failed`() {
        state = loaded(withProblem)
        show()
        shots.capture("ai_provider_problem")
        compose.onNodeWithTag("ai-coach-tools").assert(hasText("Not supported"))
        state = loaded(previewAi.copy(current = previewAi.current?.copy(supportsTools = null)))
        compose.onNodeWithTag("ai-coach-tools").assert(hasText("Checking…"))
        state = loaded(previewAi.copy(current = null))
        shots.capture("ai_provider_none")
        state = loaded(previewAi.copy(enabled = false, current = null))
        shots.capture("ai_provider_off")
        compose.onNodeWithTag("ai-off").assertIsDisplayed()
        state = Editable()
        shots.capture("ai_provider_loading")
        state = Editable(error = AppError.Network(interrupted = false))
        shots.capture("ai_provider_failed")
    }

    @Test
    fun `the key in use reads as label and value, and its buttons send their events`() {
        show()
        compose.onNodeWithTag("ai-provider").assert(hasText("Provider")).assert(hasText("OpenRouter"))
        compose.onNodeWithTag("ai-key-hint").assert(hasText("…9f2c"))
        compose.onNodeWithTag("ai-coach-tools").assert(hasText("Supported"))
        compose.onNodeWithTag("ai-change-key").performClick()
        compose.onNodeWithTag("ai-use-khepris").performClick()
        state = loaded(previewAi.copy(current = null))
        compose.onNodeWithTag("ai-use-own-key").performClick()
        assertEquals(
            listOf(AiProviderEvent.EditKey, AiProviderEvent.UseKhepris, AiProviderEvent.EditKey),
            events,
        )
    }
}

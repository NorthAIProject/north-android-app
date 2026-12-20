package com.fernandocorreia.khepri.feature.settings.ui.ai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.autofill.ContentDataType
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class AiKeySheetTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val events = mutableListOf<AiKeyEvent>()
    private var state by mutableStateOf(AiKeyUiState().opened(previewAi))

    private fun show() = shots.show { AiKeyContent(state, { events += it }) }

    @Test
    fun `the sheet in every variant`() {
        show()
        shots.captureScreen("ai_key")
        shots.appearance = Appearance.Dark
        shots.captureScreen("ai_key_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.captureScreen("ai_key_2x")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        shots.captureScreen("ai_key_pt_pt")
    }

    @Test
    fun `a gateway asks for its base URL, then saving, refused and a load that failed`() {
        state = state.copy(provider = "hermes", apiKey = "key-under-test")
        show()
        shots.captureScreen("ai_key_gateway")
        compose.onNodeWithTag("ai-key-base-url").assertExists()
        compose.onNodeWithTag("ai-key-save").assertIsNotEnabled()
        state = state.copy(provider = "openrouter", saving = true)
        compose.onNodeWithTag("ai-key-base-url").assertDoesNotExist()
        shots.captureScreen("ai_key_saving")
        state =
            state.copy(
                saving = false,
                error =
                    AppError.FieldValidation(
                        "That provider could not be saved.",
                        mapOf("api_key" to "The provider refused this key."),
                    ),
            )
        shots.captureScreen("ai_key_refused")
        compose.onNodeWithTag("ai-key-field").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
        state = AiKeyUiState(error = AppError.Network(interrupted = false))
        shots.captureScreen("ai_key_failed")
        compose.onNodeWithTag("ai-key-retry").performClick()
        assertEquals(listOf<AiKeyEvent>(AiKeyEvent.Retry), events)
    }

    @Test
    fun `the key is masked and typing it sends it, and a provider is a radio choice`() {
        show()
        compose.onNodeWithTag("ai-key-provider-openrouter").assertIsSelected()
        compose.onNodeWithTag("ai-key-field").performTextInput("key-under-test")
        compose.onNodeWithTag("ai-key-field").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
        compose
            .onNodeWithTag("ai-key-field")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDataType, ContentDataType.None))
        compose.onNodeWithTag("ai-key-provider-hermes").performClick()
        val typed = events.filterIsInstance<AiKeyEvent.KeyTyped>().single()
        assertEquals("key-under-test", typed.text)
        assertTrue(AiKeyEvent.Pick("hermes") in events)
        state = state.copy(apiKey = "key-under-test")
        compose.onNodeWithTag("ai-key-save").assertIsEnabled().performClick()
        compose.onNodeWithTag("ai-key-cancel").performClick()
        assertEquals(listOf(AiKeyEvent.Save, AiKeyEvent.Cancel), events.takeLast(2))
    }
}

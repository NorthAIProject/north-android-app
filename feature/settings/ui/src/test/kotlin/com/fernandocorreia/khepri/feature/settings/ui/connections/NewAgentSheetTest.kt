package com.fernandocorreia.khepri.feature.settings.ui.connections

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentKind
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
class NewAgentSheetTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val events = mutableListOf<NewAgentEvent>()
    private var state by mutableStateOf(NewAgentUiState(name = "Work laptop"))

    private fun show() = shots.show { NewAgentContent(state, { events += it }) }

    @Test
    fun `the form in every variant`() {
        show()
        shots.captureScreen("new_agent")
        shots.appearance = Appearance.Dark
        shots.captureScreen("new_agent_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.captureScreen("new_agent_2x")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        shots.captureScreen("new_agent_pt_pt")
    }

    @Test
    fun `creating, refused, then the token before and after it is copied`() {
        state = NewAgentUiState(name = "Work laptop", creating = true)
        show()
        shots.captureScreen("new_agent_creating")
        compose.onNodeWithTag("new-agent-create").assertIsNotEnabled()
        state =
            NewAgentUiState(name = "Work laptop", error = AppError.Server(503, "Could not connect the agent.", null))
        shots.captureScreen("new_agent_refused")
        state = NewAgentUiState(created = previewCreated)
        shots.captureScreen("new_agent_token")
        compose.onNodeWithTag("new-agent-config").assert(hasText(previewCreated.config.orEmpty()))
        state = NewAgentUiState(created = previewCreated, copied = true)
        shots.captureScreen("new_agent_token_copied")
        compose.onNodeWithTag("new-agent-copy-token").assert(hasText("Copied"))
    }

    @Test
    fun `typing a name, picking a kind and Create send their events, and Create waits for a name`() {
        state = NewAgentUiState()
        show()
        compose.onNodeWithTag("new-agent-create").assertIsNotEnabled()
        compose.onNodeWithTag("new-agent-kind-claude_code").assertIsSelected()
        compose.onNodeWithTag("new-agent-name").performTextInput("Work laptop")
        compose.onNodeWithTag("new-agent-kind-hermes").performClick()
        state = NewAgentUiState(name = "Work laptop", kind = AgentKind.Hermes)
        compose.onNodeWithTag("new-agent-create").assertIsEnabled().performClick()
        compose.onNodeWithTag("new-agent-cancel").performClick()
        assertEquals(
            listOf(
                NewAgentEvent.NameTyped("Work laptop"),
                NewAgentEvent.Pick(AgentKind.Hermes),
                NewAgentEvent.Create,
                NewAgentEvent.Cancel,
            ),
            events,
        )
    }

    @Test
    fun `Copy Token puts it on the clipboard marked sensitive, and Done closes`() {
        state = NewAgentUiState(created = previewCreated)
        show()
        compose.onNodeWithTag("new-agent-copy-config").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(previewCreated.config, clip()?.getItemAt(0)?.text?.toString())
        assertTrue(clip().isSensitive())
        compose.onNodeWithTag("new-agent-copy-token").performScrollTo().performClick()
        compose.onNodeWithTag("new-agent-done").performScrollTo().performClick()
        assertEquals(listOf(NewAgentEvent.CopiedConfig, NewAgentEvent.Copied, NewAgentEvent.Done), events)
        compose.waitForIdle()
        assertEquals(previewCreated.token, clip()?.getItemAt(0)?.text?.toString())
        assertTrue(clip().isSensitive())
    }

    @Test
    fun `the token in every variant`() {
        state = NewAgentUiState(created = previewCreated)
        show()
        shots.appearance = Appearance.Dark
        shots.captureScreen("new_agent_token_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.captureScreen("new_agent_token_2x")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        shots.captureScreen("new_agent_token_pt_pt")
    }

    private fun clip(): ClipData? =
        ApplicationProvider.getApplicationContext<Context>().getSystemService(ClipboardManager::class.java).primaryClip

    private fun ClipData?.isSensitive(): Boolean =
        this?.description?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true
}

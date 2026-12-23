package com.fernandocorreia.khepri.feature.settings.ui.connections

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentConnections
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentKind
import com.fernandocorreia.khepri.feature.settings.domain.model.AssistantSetup
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class AssistantsPageTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val events = mutableListOf<AssistantsEvent>()
    private val now = Instant.parse("2026-12-20T10:00:00Z")
    private var state by mutableStateOf(AssistantsUiState(loaded(previewAgents), now))

    private fun loaded(list: AgentConnections) = Editable(list, list)

    private fun show() = shots.show { AssistantsContent(state, { events += it }, onBack = {}) }

    @Test
    fun `the agents in every variant`() {
        show()
        shots.capture("assistants")
        shots.appearance = Appearance.Dark
        shots.capture("assistants_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("assistants_2x")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        shots.capture("assistants_pt_pt")
    }

    @Test
    fun `none connected, loading and failed`() {
        state = AssistantsUiState(loaded(previewAgents.copy(connections = emptyList())), now)
        show()
        shots.capture("assistants_empty")
        compose.onNodeWithTag("assistants-empty").assertIsDisplayed()
        state = AssistantsUiState(Editable(), now)
        shots.capture("assistants_loading")
        state = AssistantsUiState(Editable(error = AppError.Network(interrupted = false)), now)
        shots.capture("assistants_failed")
    }

    @Test
    fun `each agent says its kind and when it was used, and revokes from its menu or TalkBack`() {
        show()
        compose.onNodeWithTag("assistants-agent-a1").assert(hasText("Work laptop", substring = true))
        compose.onNodeWithTag("assistants-agent-a1").assert(hasText("Claude Code · used 1 hour ago"))
        compose.onNodeWithTag("assistants-agent-a2").assert(hasText("Other · never used"))
        compose.onNodeWithTag("assistants-agent-menu-a1").performClick()
        compose.onNodeWithTag("assistants-revoke-a1").performClick()
        val actions =
            compose.onNodeWithTag("assistants-agent-a2").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnIdle { actions.single { it.label == "Revoke" }.action() }
        assertEquals(listOf(AssistantsEvent.Revoke("a1"), AssistantsEvent.Revoke("a2")), events)
    }

    @Test
    fun `Connect an Agent, Activity and Create a Key send their events, and Copy copies and says so`() {
        show()
        compose.onNodeWithTag("assistants-connect").performScrollTo().performClick()
        compose.onNodeWithTag("assistants-activity").performScrollTo().performClick()
        compose.onNodeWithTag("assistants-create-key").performScrollTo().performClick()
        assertEquals(
            listOf(
                AssistantsEvent.Connect(AgentKind.ClaudeCode),
                AssistantsEvent.OpenActivity,
                AssistantsEvent.Connect(AgentKind.Other),
            ),
            events,
        )
        compose.onNodeWithTag("assistants-copy-url").performScrollTo().assert(hasText("Copy URL")).performClick()
        compose.onNodeWithTag("assistants-copy-url").assert(hasText("Copied"))
        assertEquals("https://kheprios.com/mcp", clipboard())
        compose.onNodeWithTag("assistants-copy-message").performScrollTo().performClick()
        assertEquals(AssistantSetup.message("https://kheprios.com/mcp"), clipboard())
    }

    private fun clipboard(): String? {
        compose.waitForIdle()
        val manager =
            ApplicationProvider.getApplicationContext<Context>().getSystemService(ClipboardManager::class.java)
        return manager.primaryClip?.getItemAt(0)?.text?.toString()
    }
}

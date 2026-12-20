package com.fernandocorreia.khepri.feature.settings.ui.connections

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.autofill.ContentDataType
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentActivity
import com.fernandocorreia.khepri.feature.settings.domain.model.CalendarConnection
import com.fernandocorreia.khepri.feature.settings.domain.model.TelegramCode
import com.fernandocorreia.khepri.feature.settings.domain.model.TelegramSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.ToolOutcome
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Activity, Telegram and Calendar. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class ConnectionPagesTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val now = Instant.parse("2026-12-20T10:00:00Z")

    private fun <T> loaded(value: T) = Editable(value, value)

    private fun variants(name: String) {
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
    fun `activity in every variant, then empty, loading and failed`() {
        var state by mutableStateOf(loaded(previewActivity))
        shots.show { AgentActivityContent(state, ZoneOffset.UTC, onRetry = {}, onBack = {}) }
        variants("activity")
        compose.onNodeWithTag("activity-e1").assert(hasText("Log Check In")).assert(hasText("Executed"))
        compose.onNodeWithTag("activity-e2").assert(hasText("Coach", substring = true)).assert(hasText("Declined"))
        state = loaded(listOf(previewActivity[0].copy(outcome = ToolOutcome.Unknown)))
        compose.onNodeWithTag("activity-e1").assert(hasText("Log Check In"))
        state = loaded(emptyList<AgentActivity>())
        shots.capture("activity_empty")
        state = Editable()
        shots.capture("activity_loading")
        state = Editable(error = AppError.Network(interrupted = false))
        shots.capture("activity_failed")
    }

    @Test
    fun `Telegram linked in every variant, then a code, off, loading and failed`() {
        var state by mutableStateOf(TelegramUiState(loaded(TelegramView(previewTelegram)), now))
        val events = mutableListOf<TelegramEvent>()
        shots.show { TelegramContent(state, { events += it }, onBack = {}) }
        variants("telegram")
        compose.onNodeWithTag("telegram-bot").assert(hasText("@khepri_bot"))
        compose.onNodeWithTag("telegram-last-message").assert(hasText("1 hour ago"))
        compose.onNodeWithTag("telegram-disconnect").performClick()
        val unlinked = TelegramSettings(enabled = true, linked = false)
        state = TelegramUiState(loaded(TelegramView(unlinked)), now)
        shots.capture("telegram_unlinked")
        state = TelegramUiState(loaded(TelegramView(unlinked, TelegramCode("ABC123"))), now)
        shots.capture("telegram_code")
        compose.onNodeWithTag("telegram-code").assert(hasText("ABC123"))
        compose.onNodeWithText("Send /start ABC123 to the bot.").assertIsDisplayed()
        compose.onNodeWithTag("telegram-link").performClick()
        state = TelegramUiState(loaded(TelegramView(TelegramSettings(enabled = false, linked = false))), now)
        compose.onNodeWithTag("telegram-off").assertIsDisplayed()
        shots.capture("telegram_off")
        state = TelegramUiState(Editable(), now)
        shots.capture("telegram_loading")
        state = TelegramUiState(Editable(error = AppError.Network(interrupted = false)), now)
        shots.capture("telegram_failed")
        assertEquals(listOf(TelegramEvent.Unlink, TelegramEvent.Link), events)
    }

    @Test
    fun `a calendar connected in every variant, then the form, connecting, a problem, off, loading and failed`() {
        var state by mutableStateOf(CalendarUiState(loaded(previewCalendar)))
        val events = mutableListOf<CalendarEvent>()
        shots.show { CalendarContent(state, { events += it }, onBack = {}) }
        variants("calendar")
        compose.onNodeWithTag("calendar-status").assert(hasText("Ok"))
        val empty = previewCalendar.copy(connected = null)
        state = CalendarUiState(loaded(empty))
        shots.capture("calendar_form")
        compose.onNodeWithTag("calendar-connect").assertIsNotEnabled()
        compose
            .onNodeWithTag("calendar-token")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDataType, ContentDataType.None))
        state = CalendarUiState(loaded(empty).sending(), CalendarForm("https://cal.example/mcp", "token-under-test"))
        shots.capture("calendar_connecting")
        compose.onNodeWithTag("calendar-connect").assert(hasText("Connecting…")).assertIsNotEnabled()
        val broken = CalendarConnection("https://cal.example/mcp", "error", "The server refused the token.")
        state = CalendarUiState(loaded(previewCalendar.copy(connected = broken)))
        shots.capture("calendar_problem")
        state = CalendarUiState(loaded(previewCalendar.copy(enabled = false, connected = null)))
        shots.capture("calendar_off")
        state = CalendarUiState(Editable())
        shots.capture("calendar_loading")
        state = CalendarUiState(Editable(error = AppError.Network(interrupted = false)))
        shots.capture("calendar_failed")
        state = CalendarUiState(loaded(empty))
        compose.onNodeWithTag("calendar-endpoint").performTextInput("https://cal.example/mcp")
        state = CalendarUiState(loaded(empty), CalendarForm("https://cal.example/mcp", "token-under-test"))
        compose.onNodeWithTag("calendar-connect").performClick()
        assertEquals(CalendarEvent.EndpointTyped("https://cal.example/mcp"), events[0])
        assertEquals(CalendarEvent.Connect, events[1])
    }
}

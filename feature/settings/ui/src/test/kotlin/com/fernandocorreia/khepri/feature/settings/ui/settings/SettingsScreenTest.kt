package com.fernandocorreia.khepri.feature.settings.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.SettingsPageId
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceSetting
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule val compose = createComposeRule()

    private val events = mutableListOf<SettingsEvent>()
    private val opened = mutableListOf<Route>()
    private var exports = 0

    private fun show(state: SettingsUiState = SettingsUiState(version = "0.1.0 (1)", askToRate = true)) =
        compose.setContent {
            KhepriTheme {
                SettingsContent(
                    state,
                    onEvent = { events += it },
                    onOpen = { opened += it },
                    onExport = { exports++ },
                    onBack = {},
                )
            }
        }

    @Test
    fun `Export My Data asks for a place, waits while it runs, then says it is saved`() {
        var state by mutableStateOf(SettingsUiState(version = "0.1.0 (1)"))
        compose.setContent {
            KhepriTheme {
                SettingsContent(state, onEvent = {}, onOpen = {}, onExport = { exports++ }, onBack = {})
            }
        }
        compose.onNodeWithText("Export My Data").performScrollTo().performClick()
        assertEquals(1, exports)
        state = state.copy(export = ExportState.Running)
        compose.onNodeWithText("Preparing…").performScrollTo().assertIsNotEnabled()
        state = state.copy(export = ExportState.Saved)
        compose.onNodeWithText("Your export is saved.").assertIsDisplayed()
    }

    @Test
    fun `each row opens its page, and the other features' pages by their own routes`() {
        show()
        listOf(
                "settings-row-account",
                "settings-row-coaching-style",
                "settings-row-ai-provider",
                "settings-row-ai-data-sharing",
                "settings-row-health-connect",
                "settings-row-strava",
                "settings-row-assistants",
                "settings-row-telegram",
                "settings-row-calendar",
                "settings-row-language",
                "settings-row-notifications",
                "settings-row-units",
                "settings-row-diets",
                "settings-row-body-goal",
                "settings-row-acknowledgements",
                "delete-account",
            )
            .forEach { compose.onNodeWithTag(it).performScrollTo().performClick() }
        assertEquals(
            listOf(
                Route.SettingsPage(SettingsPageId.Account),
                Route.SettingsPage(SettingsPageId.CoachingStyle),
                Route.SettingsPage(SettingsPageId.AiProvider),
                Route.AiDataSharing,
                Route.SettingsPage(SettingsPageId.HealthConnect),
                Route.SettingsPage(SettingsPageId.Strava),
                Route.SettingsPage(SettingsPageId.Assistants),
                Route.SettingsPage(SettingsPageId.Telegram),
                Route.SettingsPage(SettingsPageId.Calendar),
                Route.SettingsPage(SettingsPageId.Language),
                Route.SettingsPage(SettingsPageId.Notifications),
                Route.SettingsPage(SettingsPageId.Units),
                Route.SettingsPage(SettingsPageId.Diets),
                Route.BodyAndGoal,
                Route.SettingsPage(SettingsPageId.Acknowledgements),
                Sheet.DeleteAccount,
            ),
            opened,
        )
    }

    @Test
    fun `sign out asks, and the confirmation either signs out or cancels`() {
        show()
        compose.onNodeWithTag("sign-out").performScrollTo().performClick()
        compose.onNodeWithTag("sign-out-confirm").assertDoesNotExist()
        assertEquals(listOf(SettingsEvent.AskSignOut), events)
    }

    @Test
    fun `the open confirmation signs out or cancels`() {
        show(SettingsUiState(version = "0.1.0 (1)", confirmingSignOut = true))
        compose.onNodeWithText("Sign out of Rumosol?").assertExists()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithTag("sign-out-confirm").performClick()
        assertEquals(listOf(SettingsEvent.CancelSignOut, SettingsEvent.SignOut), events)
    }

    @Test
    fun `the account row reads Account until the profile loads, and for a blank name`() {
        show(SettingsUiState(version = "0.1.0 (1)", account = AccountLine(" ", "ana@example.com")))
        compose.onNodeWithTag("settings-row-account").assert(hasText("Account")).assert(hasText("ana@example.com"))
    }

    @Test
    fun `show me around restarts the tour, and the version is under sign out`() {
        show()
        compose.onNodeWithTag("show-me-around").performScrollTo().performClick()
        assertEquals(listOf(SettingsEvent.ShowMeAround), events)
        compose.onNodeWithText("Version 0.1.0 (1)").performScrollTo()
    }

    @Test
    fun `the appearance row reads its choice, and its menu marks it and picks another`() {
        show(settings(AppearanceState(AppearanceSetting.Dark, open = true)))
        compose.onNodeWithTag("appearance").assert(hasText("Appearance")).assert(hasText("Dark"))
        compose.onNodeWithTag("appearance-2").assertIsSelected()
        compose.onNodeWithTag("appearance-1").performClick()
        assertEquals(listOf<SettingsEvent>(SettingsEvent.ChooseAppearance(AppearanceSetting.Light)), events)
    }

    @Test
    fun `an appearance the account did not take says so under the row`() {
        show(
            settings(
                AppearanceState(AppearanceSetting.Dark, error = AppError.Conflict("Busy.", newerVersionJson = null))
            )
        )
        compose
            .onNodeWithTag("appearance-error")
            .performScrollTo()
            .assert(hasText("Saved on this phone, but not to your account: Busy."))
    }

    private fun settings(appearance: AppearanceState) = SettingsUiState(version = "0.1.0 (1)", appearance = appearance)

    @Test
    fun `the rating switch is one switch that sends the new choice`() {
        show()
        compose
            .onNodeWithTag("ask-to-rate")
            .performScrollTo()
            .assert(hasText("Ask me to rate Rumosol"))
            .assertIsOn()
            .performClick()
        assertEquals(listOf<SettingsEvent>(SettingsEvent.AskToRate(false)), events)
    }
}

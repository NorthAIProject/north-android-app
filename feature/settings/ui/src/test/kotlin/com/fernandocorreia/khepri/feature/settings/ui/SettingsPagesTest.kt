package com.fernandocorreia.khepri.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.feature.settings.domain.language.AccountLanguage
import com.fernandocorreia.khepri.feature.settings.domain.model.CoachingTone
import com.fernandocorreia.khepri.feature.settings.domain.model.UnitsSystem
import com.fernandocorreia.khepri.feature.settings.domain.repository.UNKNOWN_VALUE
import com.fernandocorreia.khepri.feature.settings.domain.repository.UnknownField
import com.fernandocorreia.khepri.feature.settings.ui.account.AccountContent
import com.fernandocorreia.khepri.feature.settings.ui.account.AccountEvent
import com.fernandocorreia.khepri.feature.settings.ui.account.AccountUiState
import com.fernandocorreia.khepri.feature.settings.ui.coaching.CoachingStyleContent
import com.fernandocorreia.khepri.feature.settings.ui.coaching.CoachingStyleEvent
import com.fernandocorreia.khepri.feature.settings.ui.coaching.CoachingStyleUiState
import com.fernandocorreia.khepri.feature.settings.ui.diets.DietsContent
import com.fernandocorreia.khepri.feature.settings.ui.diets.DietsEvent
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.language.LanguageContent
import com.fernandocorreia.khepri.feature.settings.ui.language.LanguageEvent
import com.fernandocorreia.khepri.feature.settings.ui.units.UnitsContent
import com.fernandocorreia.khepri.feature.settings.ui.units.UnitsEvent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsPagesTest {
    @get:Rule val compose = createComposeRule()

    private val events = mutableListOf<Any>()

    private fun show(content: @Composable () -> Unit) = compose.setContent { KhepriTheme { content() } }

    private fun account(state: AccountUiState) = show {
        AccountContent(state, onEvent = { events += it }, onOpenCoachingStyle = { events += "coaching" }, onBack = {})
    }

    private fun role(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    @Test
    fun `Account offers this phone's zone while the account's differs, and Save only once there is a change`() {
        account(AccountUiState(Editable(sampleProfile, sampleProfile), deviceZone = "Asia/Tokyo"))
        compose.onNodeWithTag("settings-save").assertDoesNotExist()
        compose.onNodeWithText("Use This Phone's (Asia/Tokyo)").performClick()
        assertEquals(listOf<Any>(AccountEvent.UseDeviceZone), events)
    }

    @Test
    fun `Account shows Save for an edit, and a tone it cannot send points to Coaching Style`() {
        val refused = AppError.FieldValidation(UNKNOWN_VALUE, mapOf(UnknownField.COACHING_TONE to UNKNOWN_VALUE))
        val edited = sampleProfile.copy(displayName = "Ana M")
        account(AccountUiState(Editable(edited, sampleProfile, error = refused), deviceZone = "Europe/Lisbon"))
        compose.onNodeWithTag("account-use-device-zone").assertDoesNotExist()
        compose.onNodeWithText("Choose a tone in Coaching Style first, then save again.").performScrollTo()
        compose.onNodeWithTag("settings-save").performClick()
        assertEquals(listOf<Any>(AccountEvent.Save), events)
    }

    @Test
    fun `Account with a tone it cannot send says so before any edit, links to Coaching Style and offers no Save`() {
        val unknown = sampleProfile.copy(coachingTone = CoachingTone.Unknown)
        account(AccountUiState(Editable(unknown.copy(displayName = "Ana M"), unknown), deviceZone = "Europe/Lisbon"))
        compose.onNodeWithText("Choose a tone in Coaching Style first, then save again.").assertIsDisplayed()
        compose.onNodeWithTag("settings-save").assertDoesNotExist()
        compose.onNodeWithTag("account-pick-tone").performClick()
        assertEquals(listOf<Any>("coaching"), events)
    }

    @Test
    fun `Language names each of the four in itself, marks the account's and sends a pick`() {
        show { LanguageContent(Editable(sampleProfile, sampleProfile), { events += it }, onBack = {}) }
        compose.onNodeWithText("English").assertIsSelected()
        compose.onNodeWithText("Português (Portugal)").assertIsNotSelected()
        compose.onNodeWithText("Português (Brasil)").assertIsNotSelected()
        compose.onNodeWithText("Español").assertIsNotSelected().performClick()
        assertEquals(listOf<Any>(LanguageEvent.Pick(AccountLanguage.Spanish)), events)
        compose.onNodeWithTag("settings-save").assertDoesNotExist()
    }

    @Test
    fun `Units read as one choice of two, and picking sends it`() {
        val preferences = samplePreferences
        show { UnitsContent(Editable(preferences, preferences), { events += it }, onBack = {}) }
        compose.onNodeWithTag("units-metric").assertIsSelected()
        compose.onNodeWithTag("units-imperial").assertIsNotSelected().performClick()
        assertEquals(listOf<Any>(UnitsEvent.Pick(UnitsSystem.Imperial)), events)
    }

    @Test
    fun `a page that never loaded says so, and Try Again asks again`() {
        account(AccountUiState(Editable(error = AppError.Network(interrupted = false)), deviceZone = "Europe/Lisbon"))
        compose.onNodeWithText("Could not load").assertIsDisplayed()
        compose.onNodeWithText("Try Again").performClick()
        assertEquals(listOf<Any>(AccountEvent.Retry), events)
    }

    @Test
    fun `presets and tones read as radio buttons, and a tone it does not know is none of them`() {
        val profile = sampleProfile.copy(coachingStyle = "Be direct. Skip pep talks. Challenge me.")
        val unknown = profile.copy(coachingTone = CoachingTone.Unknown)
        show { CoachingStyleContent(CoachingStyleUiState(Editable(unknown, unknown)), { events += it }, onBack = {}) }
        compose.onNodeWithTag("coaching-preset-direct").assert(role(Role.RadioButton)).assertIsSelected()
        compose.onNodeWithTag("coaching-preset-socratic").assertIsNotSelected()
        compose.onNodeWithText("Be direct. Skip pep talks. Challenge me.").assertIsDisplayed()
        compose
            .onNodeWithTag("coaching-tone-warm")
            .performScrollTo()
            .assert(role(Role.RadioButton))
            .assertIsNotSelected()
        compose.onNodeWithTag("coaching-tone-direct").assertIsNotSelected()
        compose.onNodeWithText("Choose a tone to save your changes.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coaching-tone-warm").performClick()
        assertEquals(listOf<Any>(CoachingStyleEvent.PickTone(CoachingTone.Warm)), events)
    }

    @Test
    fun `a diet's whole row is its switch`() {
        show { DietsContent(Editable(sampleDiets, sampleDiets), { events += it }, onBack = {}) }
        compose.onNodeWithTag("diet-vegetarian").assert(role(Role.Switch)).assertIsOff()
        compose.onNodeWithText("No meat or fish.").performClick()
        assertEquals(listOf<Any>(DietsEvent.Toggle("vegetarian", on = true)), events)
    }
}

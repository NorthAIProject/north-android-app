package com.fernandocorreia.khepri.feature.settings.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.settings.domain.model.CoachingPreset
import com.fernandocorreia.khepri.feature.settings.domain.model.CoachingTone
import com.fernandocorreia.khepri.feature.settings.domain.model.Preferences
import com.fernandocorreia.khepri.feature.settings.domain.model.Profile
import com.fernandocorreia.khepri.feature.settings.ui.account.AccountContent
import com.fernandocorreia.khepri.feature.settings.ui.account.AccountUiState
import com.fernandocorreia.khepri.feature.settings.ui.account.previewProfile
import com.fernandocorreia.khepri.feature.settings.ui.coaching.CoachingStyleContent
import com.fernandocorreia.khepri.feature.settings.ui.coaching.CoachingStyleUiState
import com.fernandocorreia.khepri.feature.settings.ui.diets.DietsContent
import com.fernandocorreia.khepri.feature.settings.ui.diets.previewDiets
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.language.LanguageContent
import com.fernandocorreia.khepri.feature.settings.ui.units.UnitsContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class SettingsPagesScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)

    /** Dark, font scale 2 and pt-PT after the light shot, as every screen has. */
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
    }

    @Test
    fun `account, with this phone's zone offered and an edit to save`() {
        val edited = previewProfile.copy(displayName = "Ana M. Moreira")
        shots.show {
            AccountContent(AccountUiState(Editable(edited, previewProfile), "Europe/Lisbon"), {}, {}, onBack = {})
        }
        variants("account")
    }

    @Test
    fun `account loading, failed, and a refused save`() {
        var editable by mutableStateOf(Editable<Profile>())
        shots.show { AccountContent(AccountUiState(editable, "Europe/Lisbon"), {}, {}, onBack = {}) }
        shots.capture("account_loading")
        editable = Editable(error = AppError.Network(interrupted = false))
        shots.capture("account_failed")
        editable = Editable(previewProfile, previewProfile, error = AppError.Refused("bad_zone", "Unknown time zone."))
        shots.capture("account_refused")
        val unknown = previewProfile.copy(coachingTone = CoachingTone.Unknown)
        editable = Editable(unknown.copy(displayName = "Ana M."), unknown)
        shots.capture("account_needs_tone")
    }

    @Test
    fun `coaching style, a preset picked`() {
        val profile = previewProfile.copy(coachingStyle = CoachingPreset.Supportive.wireDetail)
        shots.show { CoachingStyleContent(CoachingStyleUiState(Editable(profile, profile)), {}, onBack = {}) }
        variants("coaching_style")
    }

    @Test
    fun `coaching style in the person's own words, saving`() {
        val profile = previewProfile.copy(coachingStyle = "Short answers. Numbers first, then one thing to try.")
        val editable = Editable(profile, previewProfile, saving = true)
        shots.show { CoachingStyleContent(CoachingStyleUiState(editable), {}, onBack = {}) }
        shots.capture("coaching_style_own_words")
    }

    @Test
    fun `coaching style with a tone this build does not know`() {
        val profile = previewProfile.copy(coachingTone = CoachingTone.Unknown)
        shots.show { CoachingStyleContent(CoachingStyleUiState(Editable(profile, profile)), {}, onBack = {}) }
        compose.onNodeWithText("Choose a tone to save your changes.").performScrollTo()
        shots.capture("coaching_style_needs_tone")
    }

    @Test
    fun `language with an unsaved pick`() {
        val picked = sampleProfile.copy(locale = "pt-PT")
        shots.show { LanguageContent(Editable(picked, sampleProfile), {}, onBack = {}) }
        variants("language")
    }

    @Test
    fun `units`() {
        val preferences = Preferences(samplePreferences.units, "maintain", "balanced")
        shots.show { UnitsContent(Editable(preferences, preferences), {}, onBack = {}) }
        variants("units")
    }

    @Test
    fun `diets`() {
        shots.show { DietsContent(Editable(previewDiets, previewDiets), {}, onBack = {}) }
        variants("diets")
    }

    @Test
    fun `a refused diet, and none to choose from`() {
        var editable by
            mutableStateOf(Editable(previewDiets, previewDiets, error = AppError.Network(interrupted = false)))
        shots.show { DietsContent(editable, {}, onBack = {}) }
        shots.capture("diets_refused")
        editable = Editable(emptyList(), emptyList())
        shots.capture("diets_empty")
    }
}

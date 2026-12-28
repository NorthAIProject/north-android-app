package com.fernandocorreia.khepri.feature.friends.ui.profile

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.friends.domain.model.Profile
import com.fernandocorreia.khepri.feature.friends.domain.model.SharedAwards
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** What a profile says of awards: held, none yet, or kept private. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1400dp-xhdpi")
class ProfileAwardsTest {
    @get:Rule val compose = createComposeRule()

    private val sent = mutableListOf<ProfileEvent>()

    private fun show(profile: Profile) = ScreenshotHarness(compose).show { ProfileContent(profile.shown(), sent::add) }

    @Test
    fun `shared awards show their coins, the month's challenge and a way to all of them`() {
        show(previewProfile)
        compose.onNodeWithTag("monthly-challenge").assertIsDisplayed()
        compose.onNodeWithTag("profile-all-awards").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf<ProfileEvent>(ProfileEvent.AllAwards(previewProfile)), sent)
    }

    @Test
    fun `none yet leads on from your own profile only`() {
        val none = previewProfile.copy(awards = SharedAwards.None, challenge = null)
        show(none.copy(isSelf = true))
        compose.onNodeWithText("No awards yet.").assertIsDisplayed()
        compose.onNodeWithTag("profile-all-awards").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `somebody with none yet has nowhere to lead`() {
        show(previewProfile.copy(awards = SharedAwards.None, challenge = null))
        compose.onNodeWithText("No awards yet.").assertIsDisplayed()
        compose.onNodeWithTag("profile-all-awards").assertDoesNotExist()
        compose.onNodeWithTag("monthly-challenge").assertDoesNotExist()
    }

    @Test
    fun `awards kept private say so`() {
        show(previewProfile.copy(awards = SharedAwards.Hidden, challenge = null))
        compose.onNodeWithText("Awards aren't shared.").assertIsDisplayed()
        compose.onNodeWithTag("profile-all-awards").assertDoesNotExist()
    }
}

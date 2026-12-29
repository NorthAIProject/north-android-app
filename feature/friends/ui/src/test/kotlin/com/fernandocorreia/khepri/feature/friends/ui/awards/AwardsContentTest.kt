package com.fernandocorreia.khepri.feature.friends.ui.awards

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** What a row, the challenge and the sheet say, to eyes and to TalkBack. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h900dp-xhdpi")
class AwardsContentTest {
    @get:Rule val compose = createComposeRule()

    private val sent = mutableListOf<AwardsEvent>()

    private fun show(state: AwardsUiState) = ScreenshotHarness(compose).show { AwardsContent(state, sent::add) }

    @Test
    fun `a row reads as one, a new one says so, and one to earn says how far`() {
        show(previewAwards.shown(unseen = setOf(previewFirstWorkout.id)))
        compose.onNodeWithTag("award-workouts_1").assertTextEquals("First Workout", "New", "Finish your first workout.")
        compose
            .onNodeWithTag("award-workouts_100")
            .performScrollTo()
            .assertTextEquals("100 Workouts", "Finish 100 workouts.", "72 of 100")
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf<AwardsEvent>(AwardsEvent.Open(previewHundred)), sent)
    }

    @Test
    fun `medals are listed but not counted`() {
        show(previewAwards.shown())
        compose.onNodeWithTag("award-monthly-2026-09").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("EARNED · 2 OF 4").assertExists()
    }

    @Test
    fun `the challenge says how far, then that it is met`() {
        show(previewAwards.shown())
        compose.onNodeWithTag("monthly-challenge").assertTextContains("8 of 12 workouts")
    }

    @Test
    fun `a met challenge says so instead of how far`() {
        show(previewAwards.copy(challenge = previewChallenge.copy(progress = 13, met = true)).shown())
        compose
            .onNodeWithTag("monthly-challenge")
            .assertTextEquals(previewChallenge.title, previewChallenge.goal, "Challenge met")
    }

    @Test
    fun `the sheet dates an earned award in the reader's zone and Done closes it`() {
        var opened by mutableStateOf<Award?>(previewFirstWorkout)
        ScreenshotHarness(compose).show {
            AwardDetailSheet(opened, ZoneId.of("America/Lima"), onClose = { opened = null })
        }
        // 02:30 on the 20th in London is still the 19th in Lima.
        compose.onNodeWithText("Earned Oct 19, 2026").assertIsDisplayed()
        compose.onNodeWithText("Earned by 38% of Rumosol members").assertIsDisplayed()
        compose.onNodeWithTag("award-done").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("award-sheet").assertDoesNotExist()
    }

    @Test
    fun `the sheet of one to earn says how far and not when`() {
        ScreenshotHarness(compose).show { AwardDetailSheet(previewHundred, ZoneId.of("UTC"), onClose = {}) }
        compose.onNodeWithText("72 of 100").assertIsDisplayed()
        compose.onNodeWithText("Earned", substring = true).assertDoesNotExist()
    }
}

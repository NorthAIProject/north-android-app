package com.fernandocorreia.khepri.feature.friends.ui.awards

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.friends.domain.model.Awards
import com.fernandocorreia.khepri.feature.friends.ui.everyVariant
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Your awards, one of them large, and somebody's. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h900dp-xhdpi")
class AwardsScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val offline = AppError.Network(interrupted = false)

    private fun show(content: @Composable () -> Unit) = shots.show {
        Surface(color = KhepriTheme.colors.background, contentColor = KhepriTheme.colors.foreground) { content() }
    }

    @Test
    fun `your awards`() {
        var state by mutableStateOf(previewAwards.shown(unseen = setOf(previewFirstWorkout.id)))
        show { AwardsContent(state, onEvent = {}) }
        shots.everyVariant("awards")
        state = previewAwards.copy(earned = emptyList(), challenge = null).shown()
        shots.capture("awards_none")
        state = previewAwards.copy(challenge = previewChallenge.copy(progress = 12, met = true)).shown()
        shots.capture("awards_challenge_met")
        state = state.copy(page = PageState(Loadable.Loading))
        shots.capture("awards_loading")
        state = state.copy(page = PageState(Loadable.Failed(offline)))
        shots.capture("awards_failed")
    }

    @Test
    fun `the card on Progress`() {
        var awards by mutableStateOf<Awards?>(previewAwards)
        show { AwardsCard(awards, onOpen = {}) }
        shots.everyVariant("awards_card")
        awards = previewAwards.copy(earned = emptyList(), challenge = null)
        shots.capture("awards_card_none")
        awards = null
        shots.capture("awards_card_loading")
    }

    @Test
    fun `one award`() {
        var award by mutableStateOf(previewFirstWorkout)
        show { AwardDetail(award, ZoneOffset.UTC, onDone = {}) }
        shots.everyVariant("award")
        award = previewHundred
        shots.capture("award_to_earn")
        award = previewMedal
        shots.capture("award_medal")
    }

    @Test
    fun `an award over the list`() {
        val state = previewAwards.shown()
        show { AwardsContent(state.copy(opened = previewFirstWorkout), onEvent = {}) }
        compose.waitForIdle()
        shots.captureScreen("award_sheet")
    }

    @Test
    fun `awards just earned`() {
        var state by mutableStateOf(CelebrationUiState(ZoneOffset.UTC, listOf(previewFirstWorkout, previewStreak)))
        show { Celebration(state, onEvent = {}) }
        shots.everyVariant("celebration")
        state = state.copy(awards = listOf(previewMedal))
        shots.capture("celebration_one")
    }

    @Test
    fun `awards just earned, over the app`() {
        show { CelebrationWindow(CelebrationUiState(ZoneOffset.UTC, listOf(previewStreak)), onEvent = {}) }
        compose.waitForIdle()
        shots.captureScreen("celebration_window")
    }

    @Test
    fun `somebody's awards`() {
        var state by mutableStateOf(previewPersonAwards.shown())
        show { PersonAwardsContent(state, onEvent = {}) }
        shots.everyVariant("person_awards")
        state = previewPersonAwards.copy(earned = emptyList()).shown()
        shots.capture("person_awards_none")
        state = previewPersonAwards.copy(earned = emptyList(), shared = false).shown()
        shots.capture("person_awards_private")
        state = state.copy(page = PageState(Loadable.Loading))
        shots.capture("person_awards_loading")
        state = state.copy(page = PageState(Loadable.Failed(offline)))
        shots.capture("person_awards_failed")
    }
}

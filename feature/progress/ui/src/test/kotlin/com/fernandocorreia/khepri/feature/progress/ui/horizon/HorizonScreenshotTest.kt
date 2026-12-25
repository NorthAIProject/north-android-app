package com.fernandocorreia.khepri.feature.progress.ui.horizon

import androidx.compose.foundation.background
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.progress.domain.model.HorizonDay
import com.fernandocorreia.khepri.feature.progress.domain.model.WhatIf
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import com.fernandocorreia.khepri.feature.progress.ui.horizon.lift.HorizonLiftContent
import com.fernandocorreia.khepri.feature.progress.ui.horizon.lift.LiftAhead
import com.fernandocorreia.khepri.feature.progress.ui.page.PageUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HorizonScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val offline = AppError.Network(interrupted = false)
    private val ready = HorizonUiState(shownBlock(previewHorizon))

    /** Light, dark, then large Portuguese text. */
    private fun everyVariant(name: String) {
        shots.capture(name)
        shots.appearance = Appearance.Dark
        shots.capture("${name}_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.fontScale = 2f
        shots.capture("${name}_2x_pt_pt")
        shots.language = "en"
        shots.fontScale = 1f
    }

    @Test
    @Config(qualifiers = "w360dp-h450dp-xhdpi")
    fun `the picture, with one lift and with three`() {
        val squat = previewHorizon.sharedLifts().take(1)
        val three = List(3) { squat.single().copy(name = "Barbell Romanian Deadlift ${it + 1}") }
        val real = "A range from your own history, not a promise. It shows what tends to follow, not what causes what."
        var lifts by mutableStateOf(squat)
        shots.show { HorizonShareCard(lifts, real) }
        shots.capture("horizon_card")
        lifts = three
        shots.language = "pt-PT"
        shots.capture("horizon_card_full_pt_pt")
    }

    @Test
    @Config(qualifiers = "w360dp-h1700dp-xhdpi")
    fun `the forecast today, on a day ahead and under a what-if`() {
        var state by mutableStateOf(ready)
        shots.show {
            Surface(color = KhepriTheme.colors.background) { HorizonContent(state, onEvent = {}, onShare = {}) }
        }
        everyVariant("horizon")
        shots.language = "pt-PT"
        shots.fontScale = 2f
        compose.onNodeWithTag("horizon-what-if").performScrollTo()
        shots.capture("horizon_choices_2x_pt_pt")
        shots.language = "en"
        shots.fontScale = 1f
        compose.onNodeWithTag("horizon-day").performScrollTo()
        state = ready.copy(dayIndex = previewOffsets.indexOf(56))
        shots.capture("horizon_ahead")
        val row = compose.onNodeWithTag("horizon-forecast-barbell-squat").fetchSemanticsNode().config
        assertEquals(
            listOf(
                "Barbell Squat",
                "Progressing",
                "Est. 1RM",
                "139.4 to 142.2 kg",
                "Would have landed in range 23 of 23 times",
            ),
            row[SemanticsProperties.Text].map { it.text },
        )
        assertNull(row.getOrNull(SemanticsProperties.ContentDescription))
        val untrained =
            previewHorizon.days.map { HorizonDay(it.offsetDays, it.date, it.fatigue, listOf("quads", "delts")) }
        val whatIf = WhatIf(weeksOff = 3, extraSession = true)
        state =
            HorizonUiState(
                StatsBlock(Loadable.Content(previewHorizon.copy(days = untrained, whatIf = whatIf)), offline),
                whatIf,
                dayIndex = 1,
                loading = true,
            )
        shots.capture("horizon_what_if")
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun `too little to forecast, waiting and failed`() {
        var state by mutableStateOf(HorizonUiState(shownBlock(previewTooLittle)))
        shots.show { Surface(color = KhepriTheme.colors.background) { HorizonContent(state, onEvent = {}) } }
        everyVariant("horizon_too_little")
        state = HorizonUiState()
        shots.capture("horizon_loading")
        state = HorizonUiState(StatsBlock(Loadable.Failed(offline)))
        shots.capture("horizon_failed")
    }

    @Test
    @Config(qualifiers = "w360dp-h1100dp-xhdpi")
    fun `a lift, one with nothing logged, waiting and failed`() {
        var state by mutableStateOf(PageUiState(shownBlock(previewLift)))
        var route by mutableStateOf(previewLiftRoute)
        shots.show { HorizonLiftContent(route, state, onEvent = {}) }
        everyVariant("horizon_lift")
        compose.onNodeWithTag("horizon-lift-past").performScrollTo()
        shots.fontScale = 1f
        route = previewLiftRoute.copy(linksToStats = false)
        val bare =
            previewLift.lift.copy(
                forecast = previewSquat.copy(isReady = false, points = emptyList(), needs = listOf("0 of 6 sessions")),
                history = emptyList(),
                past = emptyList(),
                formNote = null,
            )
        state = PageUiState(shownBlock(LiftAhead(bare, previewHorizonToday)))
        shots.capture("horizon_lift_bare")
        val old = previewLift.lift.history.map { it.copy(date = it.date.minusDays(100)) }
        state = PageUiState(shownBlock(LiftAhead(bare.copy(history = old), previewHorizonToday)))
        shots.capture("horizon_lift_left_alone")
        state = PageUiState()
        shots.capture("horizon_lift_loading")
        state = PageUiState(StatsBlock(Loadable.Failed(offline)))
        shots.capture("horizon_lift_failed")
    }
}

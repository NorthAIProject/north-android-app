package com.fernandocorreia.khepri.feature.onboarding.ui.wizard

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.feature.onboarding.domain.model.CoachingStyle
import com.fernandocorreia.khepri.feature.onboarding.domain.model.FocusArea
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardStep
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class WizardScreenScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val answered =
        WizardDraft(
            focusAreas = listOf(FocusArea.Fitness, FocusArea.Health),
            coachingStyle = CoachingStyle.Direct,
            goal = "Run a half marathon",
        )
    private var screen by mutableStateOf(WizardUiState(loaded = true, displayName = "Alex", draft = answered))

    private fun show() {
        // Under reduce motion each step is drawn where it lands, not halfway through its slide.
        shots.show {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                WizardContent(screen, onEvent = {}, onSignOut = {})
            }
        }
    }

    private fun at(step: WizardStep, draft: WizardDraft = answered) {
        screen = screen.copy(draft = draft.copy(step = step))
    }

    @Test
    fun `every step`() {
        show()
        shots.capture("wizard_welcome")
        at(WizardStep.FocusAreas)
        shots.capture("wizard_focus")
        at(WizardStep.CoachingStyle)
        shots.capture("wizard_style")
        at(
            WizardStep.CoachingStyle,
            answered.copy(coachingStyle = CoachingStyle.Custom, customStyle = "Blunt, but ask first"),
        )
        shots.capture("wizard_style_custom")
        at(WizardStep.FirstGoal)
        shots.capture("wizard_goal")
        at(WizardStep.Health, answered.copy(submitted = true))
        shots.capture("wizard_health")
        at(WizardStep.Notifications, answered.copy(submitted = true))
        shots.capture("wizard_notifications")
    }

    @Test
    fun `refused, failed and sending`() {
        show()
        screen = screen.copy(fieldErrors = mapOf("focus_areas" to "Pick at least one focus area."))
        at(WizardStep.FocusAreas, answered.copy(focusAreas = emptyList()))
        shots.capture("wizard_field_error")
        screen = screen.copy(fieldErrors = emptyMap(), submitError = AppError.Network(interrupted = false))
        at(WizardStep.FirstGoal)
        shots.capture("wizard_submit_error")
        screen = screen.copy(submitError = null, working = true)
        shots.capture("wizard_working")
    }

    @Test
    fun `dark, large text and Portuguese`() {
        show()
        at(WizardStep.FocusAreas)
        shots.appearance = Appearance.Dark
        shots.capture("wizard_focus_dark")
        at(WizardStep.Notifications, answered.copy(submitted = true))
        shots.capture("wizard_notifications_dark")
        screen = screen.copy(fieldErrors = mapOf("goal_title" to "Make it shorter."))
        at(WizardStep.FirstGoal)
        shots.capture("wizard_goal_error_dark")
        screen = screen.copy(fieldErrors = emptyMap())
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        at(WizardStep.CoachingStyle)
        shots.capture("wizard_style_2x")
        at(WizardStep.Welcome)
        shots.capture("wizard_welcome_2x")
        at(
            WizardStep.CoachingStyle,
            answered.copy(coachingStyle = CoachingStyle.Custom, customStyle = "Blunt, but ask first"),
        )
        shots.capture("wizard_style_custom_2x")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        at(WizardStep.FirstGoal)
        shots.capture("wizard_goal_pt_pt")
        at(WizardStep.Health, answered.copy(submitted = true))
        shots.capture("wizard_health_pt_pt")
    }
}

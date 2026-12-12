package com.fernandocorreia.khepri.feature.onboarding.ui.wizard

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.feature.onboarding.domain.model.CoachingStyle
import com.fernandocorreia.khepri.feature.onboarding.domain.model.FocusArea
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardStep

private val answered =
    WizardDraft(
        focusAreas = listOf(FocusArea.Fitness),
        coachingStyle = CoachingStyle.Direct,
        goal = "Run a half marathon",
    )

private class WizardStates : PreviewParameterProvider<WizardUiState> {
    override val values =
        WizardStep.entries.asSequence().map { step ->
            WizardUiState(
                loaded = true,
                displayName = "Alex",
                draft = answered.copy(step = step, submitted = step >= WizardStep.Health),
            )
        } +
            sequenceOf(
                WizardUiState(
                    loaded = true,
                    draft = answered.copy(step = WizardStep.FocusAreas, focusAreas = emptyList()),
                    fieldErrors = mapOf("focus_areas" to "Pick at least one focus area."),
                ),
                WizardUiState(
                    loaded = true,
                    draft = answered.copy(step = WizardStep.FirstGoal),
                    submitError = AppError.Network(interrupted = false),
                ),
                WizardUiState(loaded = true, draft = answered.copy(step = WizardStep.FirstGoal), working = true),
            )
}

@Preview
@Composable
private fun WizardPreview(@PreviewParameter(WizardStates::class) state: WizardUiState) {
    KhepriTheme { WizardContent(state, onEvent = {}, onSignOut = {}) }
}

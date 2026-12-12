package com.fernandocorreia.khepri.feature.onboarding.data.remote

import com.fernandocorreia.khepri.core.api.model.OnboardingRequestDto
import com.fernandocorreia.khepri.feature.onboarding.domain.model.CoachingStyle
import com.fernandocorreia.khepri.feature.onboarding.domain.model.FocusArea
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft

/** iOS's submission: the preset's wire value (custom when none), the custom text only for custom, trimmed. */
internal fun WizardDraft.toRequest(): OnboardingRequestDto {
    val style = coachingStyle ?: CoachingStyle.Custom
    return OnboardingRequestDto(
        focusAreas = FocusArea.entries.filter { it in focusAreas }.map { it.wire },
        coachingStyle = style.wire,
        coachingStyleCustom = customStyle.trim().takeIf { style == CoachingStyle.Custom },
        nearTermGoal = goal.trim(),
    )
}

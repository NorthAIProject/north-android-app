package com.fernandocorreia.khepri.feature.onboarding.data.remote

import com.fernandocorreia.khepri.core.api.model.OnboardingRequestDto
import com.fernandocorreia.khepri.feature.onboarding.domain.model.CoachingStyle
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft

/**
 * iOS's submission: the areas in the order they were picked (the server files the goal under the first), the preset's
 * wire value (custom when none), the custom text only when Custom was chosen, trimmed.
 */
internal fun WizardDraft.toRequest(): OnboardingRequestDto {
    val style = coachingStyle ?: CoachingStyle.Custom
    return OnboardingRequestDto(
        focusAreas = focusAreas.map { it.wire },
        coachingStyle = style.wire,
        coachingStyleCustom = customStyle.trim().takeIf { coachingStyle == CoachingStyle.Custom },
        nearTermGoal = goal.trim(),
    )
}

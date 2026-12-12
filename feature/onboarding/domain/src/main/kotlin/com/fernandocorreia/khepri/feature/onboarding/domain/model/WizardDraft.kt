package com.fernandocorreia.khepri.feature.onboarding.domain.model

/** The wizard's answers so far, saved after every change so a quit resumes where it stopped (iOS `WizardDraft`). */
data class WizardDraft(
    val step: WizardStep = WizardStep.Welcome,
    /** In the order they were picked: the server files the first goal under the first area. */
    val focusAreas: List<FocusArea> = emptyList(),
    val coachingStyle: CoachingStyle? = null,
    val customStyle: String = "",
    val goal: String = "",
    /** The server has the answers; the steps before Health can no longer change them. */
    val submitted: Boolean = false,
) {
    /**
     * Whether the current step has its answer, by the server's minimums. Its maximums (a goal over 200 bytes, a style
     * over 1000) come back as field errors, as on iOS.
     */
    val canContinue: Boolean
        get() =
            when (step) {
                WizardStep.FocusAreas -> focusAreas.isNotEmpty()
                WizardStep.CoachingStyle ->
                    when (coachingStyle) {
                        null -> false
                        CoachingStyle.Custom -> customStyle.trim().length >= MIN_CUSTOM_STYLE
                        else -> true
                    }
                WizardStep.FirstGoal -> goal.isNotBlank()
                else -> true
            }

    /** The step Back returns to; null on Welcome, and on Health once the answers are with the server. */
    val previous: WizardStep?
        get() {
            val before = WizardStep.entries.getOrNull(step.ordinal - 1) ?: return null
            return before.takeUnless { submitted && it <= WizardStep.FirstGoal }
        }

    /** The step after this one; null on the last. */
    val next: WizardStep?
        get() = WizardStep.entries.getOrNull(step.ordinal + 1)

    private companion object {
        /** The server refuses a custom style under 8 characters. */
        const val MIN_CUSTOM_STYLE = 8
    }
}

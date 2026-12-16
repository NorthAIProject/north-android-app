package com.fernandocorreia.khepri.feature.onboarding.domain.model

/** iOS `WizardStep`, in order. */
enum class WizardStep {
    Welcome,
    FocusAreas,
    CoachingStyle,
    FirstGoal,
    Health,
    Notifications;

    companion object {
        /** The step that asks for a field the server refused, by the server's key; null for a key no step owns. */
        fun forField(key: String): WizardStep? =
            when (key) {
                "focus_areas" -> FocusAreas
                "coaching_style" -> CoachingStyle
                "goal_title" -> FirstGoal
                else -> null
            }
    }
}

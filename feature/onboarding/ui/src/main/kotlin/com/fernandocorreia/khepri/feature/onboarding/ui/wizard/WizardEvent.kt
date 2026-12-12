package com.fernandocorreia.khepri.feature.onboarding.ui.wizard

import com.fernandocorreia.khepri.feature.onboarding.domain.model.CoachingStyle
import com.fernandocorreia.khepri.feature.onboarding.domain.model.FocusArea

sealed interface WizardEvent {
    data object Continue : WizardEvent

    data object Back : WizardEvent

    data class Toggle(val area: FocusArea) : WizardEvent

    data class Choose(val style: CoachingStyle) : WizardEvent

    data class CustomStyle(val text: String) : WizardEvent

    data class Goal(val text: String) : WizardEvent

    /** The notification permission was answered, whatever the answer (or there was nothing to ask). */
    data object NotificationsAnswered : WizardEvent
}

sealed interface WizardEffect {
    /** Ask for the notification permission, then send [WizardEvent.NotificationsAnswered]. */
    data object AskNotifications : WizardEffect
}

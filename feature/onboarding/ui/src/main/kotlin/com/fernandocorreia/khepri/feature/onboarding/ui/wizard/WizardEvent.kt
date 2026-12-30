package com.fernandocorreia.khepri.feature.onboarding.ui.wizard

import com.fernandocorreia.khepri.feature.onboarding.domain.model.CoachingStyle
import com.fernandocorreia.khepri.feature.onboarding.domain.model.FocusArea
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardStep

sealed interface WizardEvent {
    /** Continue on [step]: a tap that lands after the wizard moved on (a double tap mid-slide) is dropped. */
    data class Continue(val step: WizardStep) : WizardEvent

    data object Back : WizardEvent

    data class Toggle(val area: FocusArea) : WizardEvent

    data class Choose(val style: CoachingStyle) : WizardEvent

    data class CustomStyle(val text: String) : WizardEvent

    data class Goal(val text: String) : WizardEvent

    /** Health Connect's permission screen closed, whatever was allowed. */
    data object HealthAnswered : WizardEvent

    /** The notification permission was answered, whatever the answer (or there was nothing to ask). */
    data object NotificationsAnswered : WizardEvent
}

sealed interface WizardEffect {
    /** Open Health Connect's screen for [permissions], then send [WizardEvent.HealthAnswered]. */
    data class AskHealth(val permissions: Set<String>) : WizardEffect

    /** Ask for the notification permission, then send [WizardEvent.NotificationsAnswered]. */
    data object AskNotifications : WizardEffect
}

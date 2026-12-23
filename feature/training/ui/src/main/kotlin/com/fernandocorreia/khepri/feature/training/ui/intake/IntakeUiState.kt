package com.fernandocorreia.khepri.feature.training.ui.intake

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingIntake

data class IntakeUiState(
    val form: TrainingIntake = TrainingIntake(goal = "", experience = "beginner", daysPerWeek = 3, sessionMinutes = 45),
    val creating: Boolean = false,
    val error: AppError? = null,
) {
    /** The days picked set how many there are, when any are. */
    val trainingDays: Int
        get() = form.weekdays.size.takeIf { it > 0 } ?: form.daysPerWeek

    val canCreate: Boolean
        get() = form.goal.isNotBlank() && !creating

    companion object {
        val DAYS = 1..7
        val MINUTES = 10..240
        const val MINUTES_STEP = 5
    }
}

sealed interface IntakeEvent {
    data class Goal(val text: String) : IntakeEvent

    data class Experience(val value: String) : IntakeEvent

    data class Days(val count: Int) : IntakeEvent

    data class Minutes(val count: Int) : IntakeEvent

    data class Weekday(val weekday: String) : IntakeEvent

    data class Equipment(val value: String, val isOn: Boolean) : IntakeEvent

    data class Limitations(val text: String) : IntakeEvent

    data object Create : IntakeEvent

    data object Cancel : IntakeEvent
}

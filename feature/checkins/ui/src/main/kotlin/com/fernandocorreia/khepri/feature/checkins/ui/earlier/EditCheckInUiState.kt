package com.fernandocorreia.khepri.feature.checkins.ui.earlier

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.feature.checkins.domain.model.GoalOption
import com.fernandocorreia.khepri.feature.checkins.domain.model.SavedCheckIn
import com.fernandocorreia.khepri.feature.checkins.ui.today.CheckInDraft
import com.fernandocorreia.khepri.feature.checkins.ui.today.CheckInEvent

/** An earlier day's check-in being changed: null until it is read, or [unread] when it could not be. */
data class EditCheckInUiState(
    val checkIn: SavedCheckIn? = null,
    val unread: AppError? = null,
    val goals: List<GoalOption> = emptyList(),
    val draft: CheckInDraft = CheckInDraft(),
    val goalMenuOpen: Boolean = false,
    val save: ActionState = ActionState.Idle,
)

sealed interface EditCheckInEvent {
    /** The form's own events. */
    data class Form(val event: CheckInEvent.Form) : EditCheckInEvent

    /** Reads the check-in again after it could not be. */
    data object Retry : EditCheckInEvent

    data object Cancel : EditCheckInEvent
}

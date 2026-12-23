package com.fernandocorreia.khepri.feature.nutrition.ui.goal

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.nutrition.domain.model.BodyAndGoal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.GoalChoice
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Measurements
import java.time.LocalDate

data class BodyAndGoalUiState(
    val page: PageState<BodyAndGoal> = PageState(),
    val body: BodyForm = BodyForm(),
    val choice: GoalChoice = USUAL_CHOICE,
    /** What is open over the page. */
    val open: BodyMenu? = null,
    val saving: BodyWrite? = null,
    /** Which write failed last, and why. */
    val failed: Failed? = null,
    val today: LocalDate = LocalDate.ofEpochDay(0),
) {
    data class Failed(val write: BodyWrite, val error: AppError)

    val canSaveBody: Boolean
        get() = saving == null && body.isComplete && body.isChanged

    val canWorkOut: Boolean
        get() = saving == null && body.isComplete

    companion object {
        /** What the choices start at (iOS). */
        val USUAL_CHOICE = GoalChoice(activity = "moderate", goal = "maintenance", split = "moderate_carb")
    }
}

/** The measurements as they are edited, in pounds and inches when [imperial]. */
data class BodyForm(
    val weight: Double? = null,
    val height: Double? = null,
    val born: LocalDate = LocalDate.ofEpochDay(0),
    val sex: String = Measurements.FEMALE,
    val imperial: Boolean = false,
    /** Whether there is anything to save: nothing was saved yet, or something was changed since. */
    val isChanged: Boolean = false,
) {
    val isComplete: Boolean
        get() = (weight ?: 0.0) > 0 && (height ?: 0.0) > 0
}

enum class BodyMenu {
    Born,
    Sex,
    Activity,
    Goal,
    Split,
}

enum class BodyWrite {
    Measurements,
    Goal,
}

sealed interface BodyAndGoalEvent {
    data object Refresh : BodyAndGoalEvent

    data class Weight(val amount: Double?) : BodyAndGoalEvent

    data class Height(val amount: Double?) : BodyAndGoalEvent

    data class Born(val date: LocalDate) : BodyAndGoalEvent

    data class Sex(val sex: String) : BodyAndGoalEvent

    data class Choose(val choice: GoalChoice) : BodyAndGoalEvent

    data class Open(val menu: BodyMenu) : BodyAndGoalEvent

    data object Close : BodyAndGoalEvent

    data object SaveMeasurements : BodyAndGoalEvent

    data object WorkOut : BodyAndGoalEvent

    data object Back : BodyAndGoalEvent
}

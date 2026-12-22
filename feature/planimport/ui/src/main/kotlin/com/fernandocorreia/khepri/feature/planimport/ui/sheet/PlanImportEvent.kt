package com.fernandocorreia.khepri.feature.planimport.ui.sheet

import com.fernandocorreia.khepri.feature.planimport.domain.model.MealEdit
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanSource
import com.fernandocorreia.khepri.feature.planimport.domain.model.WorkoutEdit

sealed interface PlanImportEvent {
    data class Picked(val source: PlanSource) : PlanImportEvent

    data object TakePhoto : PlanImportEvent

    /** The camera app closed, with a photo when [taken]. */
    data class CameraClosed(val taken: Boolean) : PlanImportEvent

    data object CameraMissing : PlanImportEvent

    data class EditWorkout(val edit: WorkoutEdit) : PlanImportEvent

    data class EditMeal(val edit: MealEdit) : PlanImportEvent

    /** A number field lost the cursor: what it left blank is worked out again. */
    data object NumberLeft : PlanImportEvent

    data object Save : PlanImportEvent

    data object SaveAnyway : PlanImportEvent

    data object CloseOverage : PlanImportEvent

    /** Cancel, or Skip while another plan waits. */
    data object Close : PlanImportEvent

    data object Back : PlanImportEvent

    data object KeepChecking : PlanImportEvent

    data object Discard : PlanImportEvent
}

sealed interface PlanImportEffect {
    /** Have the camera app write a photo to [uri]. */
    data class OpenCamera(val uri: String) : PlanImportEffect
}

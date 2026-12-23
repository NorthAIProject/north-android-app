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
}

/** What a person does with the plans under review. */
sealed interface PlanReviewEvent : PlanImportEvent {
    data class EditWorkout(val edit: WorkoutEdit) : PlanReviewEvent

    data class EditMeal(val edit: MealEdit) : PlanReviewEvent

    /** A number field lost the cursor: what it left blank is worked out again. */
    data object NumberLeft : PlanReviewEvent

    data object Save : PlanReviewEvent

    data object SaveAnyway : PlanReviewEvent

    data object CloseOverage : PlanReviewEvent

    /** Cancel, or Skip while another plan waits. */
    data object Close : PlanReviewEvent

    data object Back : PlanReviewEvent

    data object KeepChecking : PlanReviewEvent

    data object Discard : PlanReviewEvent
}

sealed interface PlanImportEffect {
    /** Have the camera app write a photo to [uri]. */
    data class OpenCamera(val uri: String) : PlanImportEffect
}

package com.fernandocorreia.khepri.feature.planimport.domain.model

import com.fernandocorreia.khepri.core.model.AppError

/** How reading a picked file ended. */
sealed interface PlanReading {
    data class Found(val drafts: PlanDrafts) : PlanReading

    /** The phone could not open it; [photo] when it was to be a picture. */
    data class Unreadable(val photo: Boolean) : PlanReading

    data object TooLarge : PlanReading

    data class Failed(val error: AppError) : PlanReading
}

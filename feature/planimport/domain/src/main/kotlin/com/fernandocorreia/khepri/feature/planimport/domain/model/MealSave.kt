package com.fernandocorreia.khepri.feature.planimport.domain.model

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.PlanOverage

/** How saving a reviewed meal plan ended. */
sealed interface MealSave {
    data object Saved : MealSave

    /** Some day is over its target: refused until confirmed, or outright on an easy plan. */
    data class Over(val overage: PlanOverage) : MealSave

    /** Refused with what is wrong; [draft] is the same plan, recomputed, with a check on each line that blocks it. */
    data class Refused(val error: AppError, val draft: MealDraft) : MealSave
}

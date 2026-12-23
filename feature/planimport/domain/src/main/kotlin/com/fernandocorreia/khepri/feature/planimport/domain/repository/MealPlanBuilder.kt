package com.fernandocorreia.khepri.feature.planimport.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealIntake
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealIntakeStart

/** The coach building a meal plan to the daily target. */
interface MealPlanBuilder {
    suspend fun start(): Outcome<MealIntakeStart>

    /** Keeps the answers and drafts a plan, up to a minute; nothing is saved as a plan until the draft is. */
    suspend fun build(intake: MealIntake): Outcome<MealDraft>
}

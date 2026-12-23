package com.fernandocorreia.khepri.feature.nutrition.domain.repository

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.nutrition.domain.model.BodyAndGoal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.GoalChoice
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanSummary
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Measurements
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanOptions
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanWrite
import kotlinx.coroutines.flow.Flow

/** The person's meal plans. Held in memory, never on disk. */
interface MealPlansRepository {
    fun observe(): Flow<Cached<List<MealPlanSummary>>?>

    suspend fun refresh(): Outcome<Unit>

    /** What a new plan can be made of now. */
    suspend fun options(): Outcome<PlanOptions>

    suspend fun create(plan: NewMealPlan): Outcome<Unit>

    suspend fun delete(planId: String): Outcome<Unit>

    /** Every plan whole, in the order they are listed. */
    suspend fun everyPlan(): Outcome<List<MealPlan>>
}

/** One plan, which its page and every sheet over it show and change (iOS `MealPlanStore`). Never on disk. */
interface MealPlanRepository {
    fun observe(planId: String): Flow<Cached<MealPlan>?>

    suspend fun refresh(planId: String): Outcome<Unit>

    /**
     * Makes one change, then shows the plan it left. The server says whether a day would go over its target; the same
     * change goes through with [confirmOverage] when [PlanWrite.Over] can be confirmed.
     */
    suspend fun edit(planId: String, change: MealPlanEdit, confirmOverage: Boolean): Outcome<PlanWrite>
}

/** Measurements and the macro goal. Held in memory, never on disk. */
interface BodyAndGoalRepository {
    fun observe(): Flow<Cached<BodyAndGoal>?>

    suspend fun refresh(): Outcome<Unit>

    suspend fun save(measurements: Measurements): Outcome<Unit>

    /** Works out the daily goal from the measurements saved last. */
    suspend fun workOut(choice: GoalChoice): Outcome<Unit>
}

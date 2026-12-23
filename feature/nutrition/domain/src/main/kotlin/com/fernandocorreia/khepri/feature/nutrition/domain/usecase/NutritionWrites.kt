package com.fernandocorreia.khepri.feature.nutrition.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.nutrition.domain.model.GoalChoice
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Measurements
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewIngredient
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanWrite
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.BodyAndGoalRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.FoodLogRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.IngredientRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.MealPlanRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.MealPlansRepository
import javax.inject.Inject

/**
 * Runs a write to its end and says what it changed, once it did. One of a thing that is gone says so too: it went
 * somewhere else, and what is on screen is old.
 */
class NutritionWrites @Inject constructor(private val writes: AccountWrites, private val bus: DataChangeBus) {
    internal suspend fun <T> run(vararg changes: DataScope, write: suspend () -> Outcome<T>): Outcome<T> = writes.run {
        write().also { if (it is Outcome.Ok || it.isGone()) changes.forEach(bus::changed) }
    }
}

private fun Outcome<*>.isGone() = this is Outcome.Err && error is AppError.NotFound

/** Today shows what was eaten, so logging food changes the day too. */
class LogIngredient
@Inject
constructor(private val repository: FoodLogRepository, private val writes: NutritionWrites) {
    suspend operator fun invoke(ingredientId: String, grams: Double): Outcome<Unit> =
        writes.run(DataScope.Nutrition, DataScope.Day) { repository.logIngredient(ingredientId, grams) }
}

class LogPlanMeal @Inject constructor(private val repository: FoodLogRepository, private val writes: NutritionWrites) {
    suspend operator fun invoke(mealId: String): Outcome<Unit> =
        writes.run(DataScope.Nutrition, DataScope.Day) { repository.logMeal(mealId) }
}

class DeleteEatenFood
@Inject
constructor(private val repository: FoodLogRepository, private val writes: NutritionWrites) {
    suspend operator fun invoke(entryId: String): Outcome<Unit> =
        writes.run(DataScope.Nutrition, DataScope.Day) { repository.delete(entryId) }
}

class CreateIngredient
@Inject
constructor(private val repository: IngredientRepository, private val writes: NutritionWrites) {
    suspend operator fun invoke(ingredient: NewIngredient): Outcome<Unit> =
        writes.run(DataScope.Nutrition) { repository.create(ingredient) }
}

class DeleteIngredient
@Inject
constructor(private val repository: IngredientRepository, private val writes: NutritionWrites) {
    suspend operator fun invoke(ingredientId: String): Outcome<Unit> =
        writes.run(DataScope.Nutrition) { repository.delete(ingredientId) }
}

class CreateMealPlan
@Inject
constructor(private val repository: MealPlansRepository, private val writes: NutritionWrites) {
    suspend operator fun invoke(plan: NewMealPlan): Outcome<Unit> =
        writes.run(DataScope.Nutrition) { repository.create(plan) }
}

class DeleteMealPlan
@Inject
constructor(private val repository: MealPlansRepository, private val writes: NutritionWrites) {
    suspend operator fun invoke(planId: String): Outcome<Unit> =
        writes.run(DataScope.Nutrition) { repository.delete(planId) }
}

/**
 * One change to a plan; [confirmOverage] once the person accepted the days over target. Refused, it changes nothing.
 */
class EditMealPlan
@Inject
constructor(
    private val repository: MealPlanRepository,
    private val writes: AccountWrites,
    private val bus: DataChangeBus,
) {
    suspend operator fun invoke(
        planId: String,
        change: MealPlanEdit,
        confirmOverage: Boolean = false,
    ): Outcome<PlanWrite> = writes.run {
        repository.edit(planId, change, confirmOverage).also {
            if (it == Outcome.Ok(PlanWrite.Saved) || it.isGone()) bus.changed(DataScope.Nutrition)
        }
    }
}

/** The measurements are in the profile, workout calories and the goal, which Today shows. */
class SaveMeasurements
@Inject
constructor(private val repository: BodyAndGoalRepository, private val writes: NutritionWrites) {
    suspend operator fun invoke(measurements: Measurements): Outcome<Unit> =
        writes.run(DataScope.Nutrition, DataScope.Day) { repository.save(measurements) }
}

class WorkOutGoal
@Inject
constructor(private val repository: BodyAndGoalRepository, private val writes: NutritionWrites) {
    suspend operator fun invoke(choice: GoalChoice): Outcome<Unit> =
        writes.run(DataScope.Nutrition, DataScope.Day) { repository.workOut(choice) }
}

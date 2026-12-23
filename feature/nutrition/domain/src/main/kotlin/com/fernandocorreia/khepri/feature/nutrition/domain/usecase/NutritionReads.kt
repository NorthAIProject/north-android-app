package com.fernandocorreia.khepri.feature.nutrition.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountClock
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.map
import com.fernandocorreia.khepri.feature.nutrition.domain.model.BodyAndGoal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.FoodLog
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Ingredient
import com.fernandocorreia.khepri.feature.nutrition.domain.model.LoggableMeal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanSummary
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanOptions
import com.fernandocorreia.khepri.feature.nutrition.domain.model.ReadMeal
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.BodyAndGoalRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.FoodLogRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.IngredientRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.MealPlanRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.MealPlansRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.MealReader
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class ObserveFoodLog @Inject constructor(private val repository: FoodLogRepository) {
    operator fun invoke(): Flow<Cached<FoodLog>?> = repository.observe()
}

class RefreshFoodLog @Inject constructor(private val repository: FoodLogRepository) {
    suspend operator fun invoke(): Outcome<Unit> = repository.refresh()
}

/** The meals of every plan that can be logged today, in the order of the plans. */
class LoadLoggableMeals
@Inject
constructor(private val plans: MealPlansRepository, @AccountClock private val clock: Clock) {
    suspend operator fun invoke(): Outcome<List<LoggableMeal>> {
        val today = LocalDate.now(clock).dayOfWeek.value % DAYS
        return plans.everyPlan().map { all -> all.flatMap { it.loggableMeals(today) } }
    }

    private companion object {
        const val DAYS = 7
    }
}

class SearchIngredients @Inject constructor(private val repository: IngredientRepository) {
    suspend operator fun invoke(query: String): Outcome<List<Ingredient>> = repository.search(query.trim())
}

class ObserveMealPlans @Inject constructor(private val repository: MealPlansRepository) {
    operator fun invoke(): Flow<Cached<List<MealPlanSummary>>?> = repository.observe()
}

class RefreshMealPlans @Inject constructor(private val repository: MealPlansRepository) {
    suspend operator fun invoke(): Outcome<Unit> = repository.refresh()
}

class LoadPlanOptions @Inject constructor(private val repository: MealPlansRepository) {
    suspend operator fun invoke(): Outcome<PlanOptions> = repository.options()
}

class ObserveMealPlan @Inject constructor(private val repository: MealPlanRepository) {
    operator fun invoke(planId: String): Flow<Cached<MealPlan>?> = repository.observe(planId)
}

/** The plan held, or read when none is: a sheet can come back after process death before its plan does. */
class LoadMealPlan @Inject constructor(private val repository: MealPlanRepository) {
    suspend operator fun invoke(planId: String): Outcome<MealPlan> {
        held(planId)?.let {
            return Outcome.Ok(it)
        }
        return when (val read = repository.refresh(planId)) {
            is Outcome.Ok -> held(planId)?.let { Outcome.Ok(it) } ?: Outcome.Err(AppError.SignedOut)
            is Outcome.Err -> read
        }
    }

    private suspend fun held(planId: String) = repository.observe(planId).first()?.value
}

class RefreshMealPlan @Inject constructor(private val repository: MealPlanRepository) {
    suspend operator fun invoke(planId: String): Outcome<Unit> = repository.refresh(planId)
}

class ObserveBodyAndGoal @Inject constructor(private val repository: BodyAndGoalRepository) {
    operator fun invoke(): Flow<Cached<BodyAndGoal>?> = repository.observe()
}

class RefreshBodyAndGoal @Inject constructor(private val repository: BodyAndGoalRepository) {
    suspend operator fun invoke(): Outcome<Unit> = repository.refresh()
}

/** Finds the foods in a sentence, without adding any. */
class ReadMealText @Inject constructor(private val reader: MealReader) {
    suspend operator fun invoke(text: String): Outcome<ReadMeal> = reader.read(text.trim())
}

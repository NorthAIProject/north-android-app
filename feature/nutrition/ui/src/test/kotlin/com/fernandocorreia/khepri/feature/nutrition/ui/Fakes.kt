package com.fernandocorreia.khepri.feature.nutrition.ui

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.testing.FakeHeld
import com.fernandocorreia.khepri.feature.nutrition.domain.model.FoodLog
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Ingredient
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanSummary
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewIngredient
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanOptions
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.FoodLogRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.IngredientRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.MealPlansRepository
import com.fernandocorreia.khepri.feature.nutrition.ui.log.previewFoods
import kotlinx.coroutines.CompletableDeferred

class FakeNavigator : Navigator {
    val pushed = mutableListOf<Route>()
    val closed = mutableListOf<Route>()

    override fun open(destination: AppDestination) = Unit

    override fun open(link: String): Boolean = true

    override fun push(route: Route) {
        pushed += route
    }

    override fun pop() = Unit

    override fun close(route: Route) {
        closed += route
    }

    override fun popToRoot() = Unit

    override fun select(tab: AppTab) = Unit
}

/** [write] answers every write, whose words [writes] keeps; [gate] holds each until it completes. */
class FakeFoodLog : FoodLogRepository {
    val log = FakeHeld<FoodLog>()
    val writes = mutableListOf<String>()
    var write: Outcome<Unit> = Outcome.Ok(Unit)
    var gate: CompletableDeferred<Unit>? = null

    override fun observe() = log.held

    override suspend fun refresh() = log.refresh()

    override suspend fun logIngredient(ingredientId: String, grams: Double) = answer("log $ingredientId $grams")

    override suspend fun logMeal(mealId: String) = answer("meal $mealId")

    override suspend fun delete(entryId: String) = answer("delete $entryId")

    private suspend fun answer(call: String): Outcome<Unit> {
        writes += call
        gate?.await()
        return write
    }
}

/** Answers every search with [found]. */
class FakeIngredients : IngredientRepository {
    var found: Outcome<List<Ingredient>> = Outcome.Ok(previewFoods)
    var write: Outcome<Unit> = Outcome.Ok(Unit)
    val searches = mutableListOf<String>()
    val created = mutableListOf<NewIngredient>()
    val deleted = mutableListOf<String>()

    override suspend fun search(query: String): Outcome<List<Ingredient>> {
        searches += query
        return found
    }

    override suspend fun create(ingredient: NewIngredient): Outcome<Unit> {
        created += ingredient
        return write
    }

    override suspend fun delete(ingredientId: String): Outcome<Unit> {
        deleted += ingredientId
        return write
    }
}

class FakeMealPlans : MealPlansRepository {
    val list = FakeHeld<List<MealPlanSummary>>()
    var options: Outcome<PlanOptions> = Outcome.Ok(PlanOptions(maxDays = 14, carbTypes = emptyList()))
    var every: Outcome<List<MealPlan>> = Outcome.Ok(emptyList())
    var write: Outcome<Unit> = Outcome.Ok(Unit)
    val created = mutableListOf<NewMealPlan>()
    val deleted = mutableListOf<String>()

    override fun observe() = list.held

    override suspend fun refresh() = list.refresh()

    override suspend fun options() = options

    override suspend fun create(plan: NewMealPlan): Outcome<Unit> {
        created += plan
        return write
    }

    override suspend fun delete(planId: String): Outcome<Unit> {
        deleted += planId
        return write
    }

    override suspend fun everyPlan() = every
}

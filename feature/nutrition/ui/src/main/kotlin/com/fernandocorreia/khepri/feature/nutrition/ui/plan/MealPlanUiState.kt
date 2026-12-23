package com.fernandocorreia.khepri.feature.nutrition.ui.plan

import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanDay
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMeal

data class MealPlanUiState(
    val name: String = "",
    val page: PageState<MealPlan> = PageState(),
    val edit: PlanEditState = PlanEditState(),
    val asking: PlanQuestion? = null,
)

/** What the page asks before it changes the plan. */
sealed interface PlanQuestion {
    /** One answered with [text]. */
    sealed interface Words : PlanQuestion {
        val text: String
    }

    data class NewMeal(val dayId: String, override val text: String = "") : Words

    data class NewOption(val mealId: String, override val text: String = "") : Words

    /** Only a day that has meals is asked about. */
    data class RemoveDay(val day: PlanDay) : PlanQuestion

    /** Only a meal that has other options is asked about. */
    data class RemoveMeal(val meal: PlanMeal) : PlanQuestion

    /** Which carbs an easy plan goes back to: every day's own target is dropped. */
    data class SwitchToEasy(val carbType: String) : PlanQuestion
}

sealed interface MealPlanEvent {
    data object Refresh : MealPlanEvent

    data object Back : MealPlanEvent

    data object SetGoal : MealPlanEvent

    data object Settings : MealPlanEvent

    data object SwitchMode : MealPlanEvent

    data class ChangeTarget(val dayId: String) : MealPlanEvent

    data class AddIngredient(val mealId: String) : MealPlanEvent

    data class SayIngredients(val mealId: String) : MealPlanEvent

    data class RemoveDay(val day: PlanDay) : MealPlanEvent

    data class RemoveMeal(val meal: PlanMeal) : MealPlanEvent

    /** A change that needs no question first. */
    data class Change(val edit: MealPlanEdit) : MealPlanEvent

    data class Ask(val question: PlanQuestion) : MealPlanEvent

    data class Type(val text: String) : MealPlanEvent

    /** Yes to the question asked. */
    data object Agree : MealPlanEvent

    data class SwitchToEasy(val preset: String) : MealPlanEvent

    data object Dismiss : MealPlanEvent

    data object SaveAnyway : MealPlanEvent

    data object LeaveOut : MealPlanEvent
}

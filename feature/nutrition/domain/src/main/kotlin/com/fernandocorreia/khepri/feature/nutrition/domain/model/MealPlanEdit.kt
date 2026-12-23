package com.fernandocorreia.khepri.feature.nutrition.domain.model

import com.fernandocorreia.khepri.core.model.PlanOverage

/** One change to a plan. A meal is named by its first option's id; an option by its own. */
sealed interface MealPlanEdit {
    /** The plan's name, carbs and mode, all sent together. [confirmReset] is for going back to easy. */
    data class Settings(
        val name: String,
        val description: String,
        val carbType: String,
        val mode: PlanMode,
        val customCarbPct: Double? = null,
        val confirmReset: Boolean = false,
    ) : MealPlanEdit

    /** The next day of the week for an easy plan, null; the [weekday] chosen for an advanced one. */
    data class AddDay(val weekday: Int?) : MealPlanEdit

    data class ChangeDay(val dayId: String, val target: DayTarget) : MealPlanEdit

    data class RemoveDay(val dayId: String) : MealPlanEdit

    data class AddMeal(val dayId: String, val name: String) : MealPlanEdit

    /** A whole meal, or one option of it. */
    data class RemoveMeal(val mealId: String) : MealPlanEdit

    /** A null [label] is numbered by the server. */
    data class AddOption(val mealId: String, val label: String?) : MealPlanEdit

    /** All of them or none. */
    data class AddPortions(val mealId: String, val portions: List<NewPortion>) : MealPlanEdit

    data class RemovePortion(val portionId: String) : MealPlanEdit

    data class PortionOptional(val portionId: String, val optional: Boolean) : MealPlanEdit

    data class MealOptional(val mealId: String, val optional: Boolean) : MealPlanEdit
}

data class NewPortion(val ingredientId: String, val grams: Double)

/** How a change ended. [Over]: refused for taking a day over its target, until confirmed or for good. */
sealed interface PlanWrite {
    data object Saved : PlanWrite

    data class Over(val overage: PlanOverage) : PlanWrite
}

/** Another option for [mealId]: a blank label is none. */
fun addOption(mealId: String, label: String): MealPlanEdit =
    MealPlanEdit.AddOption(mealId, label.trim().ifEmpty { null })

/** The plan's name and carbs; its mode stays. */
fun MealPlan.withSettings(name: String, carbType: String, customCarbPct: Double?): MealPlanEdit =
    MealPlanEdit.Settings(
        name.trim(),
        description,
        carbType,
        mode,
        customCarbPct.takeIf { carbType == CarbTypes.CUSTOM },
    )

fun MealPlan.toAdvanced(): MealPlanEdit =
    MealPlanEdit.Settings(name, description, carbType, PlanMode.Advanced, customCarbPct)

/** Back to easy with one of [CarbTypes.PRESETS]. Every day's own target is dropped, so the person is asked first. */
fun MealPlan.toEasy(preset: String): MealPlanEdit =
    MealPlanEdit.Settings(name, description, preset, PlanMode.Easy, confirmReset = true)

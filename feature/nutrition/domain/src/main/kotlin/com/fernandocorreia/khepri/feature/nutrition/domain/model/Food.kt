package com.fernandocorreia.khepri.feature.nutrition.domain.model

import com.fernandocorreia.khepri.core.model.PlanMacros
import java.time.LocalDate

/** A food of the catalog, or one the person added ([own]), which only they can delete. */
data class Ingredient(
    val id: String,
    val name: String,
    val own: Boolean,
    val servingGrams: Double,
    val per100g: PlanMacros,
)

data class NewIngredient(val name: String, val per100g: PlanMacros)

/** What was eaten on [date], a day of the account's. [goal] and what is said about it are null until there is one. */
data class FoodLog(
    val date: LocalDate,
    val eaten: List<EatenFood>,
    val totals: PlanMacros,
    val goal: PlanMacros? = null,
    val summary: String? = null,
    val recommendation: String? = null,
)

/** [grams] is null for a whole meal of a plan. */
data class EatenFood(val id: String, val label: String, val calories: Double, val grams: Double? = null)

/** A meal of a plan that can be logged, or one of its options, each by its own [id]. */
data class LoggableMeal(
    val id: String,
    val plan: String,
    val meal: String,
    val calories: Double,
    /** Counted from Sunday, 0; null when the plan has a day for today, which then goes without saying. */
    val weekday: Int? = null,
    /** Which option it is; null for a meal without any other. */
    val option: MealOption? = null,
)

/** What [grams] of a food that has these macros in 100 g come to. */
fun PlanMacros.portion(grams: Double): PlanMacros {
    val share = grams / PER
    return PlanMacros(calories * share, proteinG * share, carbG * share, fatG * share)
}

operator fun PlanMacros.minus(other: PlanMacros): PlanMacros =
    PlanMacros(calories - other.calories, proteinG - other.proteinG, carbG - other.carbG, fatG - other.fatG)

private const val PER = 100

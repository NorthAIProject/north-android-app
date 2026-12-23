package com.fernandocorreia.khepri.feature.nutrition.data.remote

import com.fernandocorreia.khepri.core.api.model.MealDayStatusDto
import com.fernandocorreia.khepri.core.api.model.MealPlanDayDto
import com.fernandocorreia.khepri.core.api.model.MealPlanDetailDto
import com.fernandocorreia.khepri.core.api.model.MealPlanListDto
import com.fernandocorreia.khepri.core.api.model.MealPlanMealDto
import com.fernandocorreia.khepri.core.api.model.MealPlanModeDto
import com.fernandocorreia.khepri.core.api.model.MealPlanOptionsDto
import com.fernandocorreia.khepri.core.api.model.MealPortionDto
import com.fernandocorreia.khepri.core.network.toMacros
import com.fernandocorreia.khepri.feature.nutrition.domain.model.CarbType
import com.fernandocorreia.khepri.feature.nutrition.domain.model.DayStatus
import com.fernandocorreia.khepri.feature.nutrition.domain.model.DayTarget
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealOption
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanSummary
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanDay
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMeal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMode
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanOptions
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Portion

internal fun MealPlanListDto.toSummaries() = plans.map {
    MealPlanSummary(it.id, it.name, it.planType.value, it.mode.toMode(), it.dayCount)
}

internal fun MealPlanDetailDto.toMealPlan() =
    MealPlan(
        id = id,
        name = name,
        description = description,
        carbType = planType.value,
        mode = mode.toMode(),
        days = days.map { it.toDay() },
        customCarbPct = customCarbPct,
        target = target?.toMacros(),
        notes = notes?.trim()?.ifEmpty { null },
    )

/** A mode this build does not know follows the stricter rules; the server decides anyway. */
private fun MealPlanModeDto.toMode() = if (this == MealPlanModeDto.ADVANCED) PlanMode.Advanced else PlanMode.Easy

private fun MealPlanDayDto.toDay(): PlanDay {
    val carbType = carbType
    val carbG = carbG
    val carbs =
        when {
            carbType != null -> DayTarget.Carbs.Band(carbType.value)
            carbG != null -> DayTarget.Carbs.Grams(carbG)
            else -> DayTarget.Carbs.Plan
        }
    return PlanDay(id, weekday, meals.map { it.toMeal() }, DayTarget(carbs, proteinG, fatG), status?.toStatus())
}

private fun MealDayStatusDto.toStatus() =
    DayStatus(target.toMacros(), consumed.toMacros(), remaining.toMacros(), over.toMacros())

private fun MealPlanMealDto.toMeal(): PlanMeal {
    val first = option(id, 1, totalMacros.calories, ingredients, optionLabel)
    val others =
        alternatives.orEmpty().mapIndexed { index, other ->
            option(other.id, index + 2, other.totalMacros.calories, other.ingredients, other.optionLabel)
        }
    return PlanMeal(name, listOf(first) + others, optional == true)
}

private fun option(id: String, place: Int, calories: Double, portions: List<MealPortionDto>, label: String?) =
    MealOption(id, place, calories, portions.map { it.toPortion() }, label?.trim()?.ifEmpty { null })

private fun MealPortionDto.toPortion() =
    Portion(
        id = id,
        name = name,
        grams = quantityGrams,
        calories = macros.calories,
        source = sourceText?.ifBlank { null },
        estimated = estimated == true,
        optional = optional == true,
    )

internal fun MealPlanOptionsDto.toOptions() =
    PlanOptions(
        maxDays = maxDays,
        carbTypes = planTypes.map { CarbType(it.id.value, it.minPct, it.maxPct, it.advancedOnly, it.defaultCarbG) },
        target = target?.toMacros(),
    )

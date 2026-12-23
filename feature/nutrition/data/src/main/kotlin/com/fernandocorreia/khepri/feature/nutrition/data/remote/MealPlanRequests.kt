package com.fernandocorreia.khepri.feature.nutrition.data.remote

import com.fernandocorreia.khepri.core.api.model.MealPlanDayOverrideDto
import com.fernandocorreia.khepri.core.api.model.MealPlanModeDto
import com.fernandocorreia.khepri.core.api.model.MealPlanRequestDto
import com.fernandocorreia.khepri.core.api.model.MealPlanTypeDto
import com.fernandocorreia.khepri.core.api.model.MealPlanUpdateDto
import com.fernandocorreia.khepri.core.api.model.PortionLineDto
import com.fernandocorreia.khepri.core.api.model.PortionsRequestDto
import com.fernandocorreia.khepri.feature.nutrition.domain.model.DayTarget
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMode

internal fun NewMealPlan.toDto() =
    MealPlanRequestDto(
        name = name,
        planType = carbType(carbType),
        mode = mode.toDto(),
        customCarbPct = customCarbPct,
        dayCount = dayCount,
        weekdays = weekdays,
    )

internal fun MealPlanEdit.Settings.toDto(confirmOverage: Boolean) =
    MealPlanUpdateDto(
        name = name,
        planType = carbType(carbType),
        mode = mode.toDto(),
        description = description,
        customCarbPct = customCarbPct,
        confirmReset = confirmReset,
        confirmOverage = confirmOverage,
    )

internal fun DayTarget.toDto(confirmOverage: Boolean) =
    MealPlanDayOverrideDto(
        carbType = (carbs as? DayTarget.Carbs.Band)?.let { carbType(it.type) },
        carbG = (carbs as? DayTarget.Carbs.Grams)?.grams,
        proteinG = proteinG,
        fatG = fatG,
        confirmOverage = confirmOverage,
    )

internal fun MealPlanEdit.AddPortions.toDto(confirmOverage: Boolean) =
    PortionsRequestDto(portions.map { PortionLineDto(it.ingredientId, it.grams) }, confirmOverage)

private fun PlanMode.toDto() =
    when (this) {
        PlanMode.Easy -> MealPlanModeDto.EASY
        PlanMode.Advanced -> MealPlanModeDto.ADVANCED
    }

/** Every id comes from the server or [com.fernandocorreia.khepri.feature.nutrition.domain.model.CarbTypes]. */
private fun carbType(id: String) = MealPlanTypeDto.entries.first { it.value == id }

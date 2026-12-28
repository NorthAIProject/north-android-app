package com.fernandocorreia.khepri.core.network

import com.fernandocorreia.khepri.core.api.model.MealEstimateDto
import com.fernandocorreia.khepri.core.model.MealEstimate
import com.fernandocorreia.khepri.core.model.PlanMacros

/** The coach shows a plate and Nutrition edits one. A confidence this build does not know is low. */
public fun MealEstimateDto.toEstimate(): MealEstimate =
    MealEstimate(
        name = name,
        foods =
            items.map {
                MealEstimate.Food(
                    name = it.name,
                    grams = it.grams,
                    macros = PlanMacros(it.calories, it.proteinG, it.carbG, it.fatG),
                    alcoholG = it.alcoholG,
                )
            },
        totals = totals.toMacros(),
        confidence =
            when (confidence) {
                "high" -> MealEstimate.Confidence.High
                "medium" -> MealEstimate.Confidence.Medium
                else -> MealEstimate.Confidence.Low
            },
        notes = notes?.ifBlank { null },
    )

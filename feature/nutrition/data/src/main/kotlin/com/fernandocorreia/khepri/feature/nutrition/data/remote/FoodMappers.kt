package com.fernandocorreia.khepri.feature.nutrition.data.remote

import com.fernandocorreia.khepri.core.api.model.FoodDraftDto
import com.fernandocorreia.khepri.core.api.model.FoodLogDto
import com.fernandocorreia.khepri.core.api.model.IngredientListDto
import com.fernandocorreia.khepri.core.api.model.IngredientRequestDto
import com.fernandocorreia.khepri.core.api.model.MacrosDto
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.feature.nutrition.domain.model.EatenFood
import com.fernandocorreia.khepri.feature.nutrition.domain.model.FoodLog
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Ingredient
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewIngredient
import com.fernandocorreia.khepri.feature.nutrition.domain.model.ReadFood
import com.fernandocorreia.khepri.feature.nutrition.domain.model.ReadMeal
import java.time.LocalDate

internal fun MacrosDto.toMacros() = PlanMacros(calories = calories, proteinG = proteinG, carbG = carbG, fatG = fatG)

internal fun FoodLogDto.toLog() =
    FoodLog(
        date = LocalDate.parse(date),
        eaten = propertyEntries.map { EatenFood(it.id, it.label, it.macros.calories, it.quantityGrams) },
        totals = totals.toMacros(),
        goal = progress?.goal?.toMacros(),
        summary = progress?.summary?.ifBlank { null },
        recommendation = progress?.recommendation?.ifBlank { null },
    )

internal fun IngredientListDto.toIngredients() = ingredients.map {
    Ingredient(it.id, it.name, it.own, it.servingSizeGrams, it.per100g.toMacros())
}

internal fun NewIngredient.toDto() =
    IngredientRequestDto(
        name = name,
        per100g = MacrosDto(per100g.calories, per100g.proteinG, per100g.fatG, per100g.carbG),
    )

internal fun FoodDraftDto.toReadMeal() =
    ReadMeal(
        foods =
            lines.map { line ->
                ReadFood(
                    source = line.source,
                    query = line.query,
                    grams = line.grams,
                    candidates = line.candidates.map { ReadFood.Candidate(it.id, it.name) },
                    uncertain = line.uncertain == true,
                    ingredientId = line.ingredientId,
                    problem = line.problem,
                )
            },
        unparsed = unparsed,
    )

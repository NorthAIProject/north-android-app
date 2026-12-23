package com.fernandocorreia.khepri.feature.planimport.data.remote

import com.fernandocorreia.khepri.core.api.model.ImportCandidateDto
import com.fernandocorreia.khepri.core.api.model.ImportMacrosDto
import com.fernandocorreia.khepri.core.api.model.MealImportDayDto
import com.fernandocorreia.khepri.core.api.model.MealImportDraftDto
import com.fernandocorreia.khepri.core.api.model.MealImportFoodDto
import com.fernandocorreia.khepri.core.api.model.MealImportMealDto
import com.fernandocorreia.khepri.core.api.model.MealImportOptionDto
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanMacros

internal fun MealDraft.toDto() =
    MealImportDraftDto(
        name = name,
        planType = planType,
        mode = mode,
        hasTarget = hasTarget,
        canConfirm = canConfirm,
        days = days.map { it.toDto() },
        unparsed = unparsed,
        customCarbPct = customCarbPct,
        everyDay = everyDay,
        notes = notes,
    )

private fun MealDraft.Day.toDto() =
    MealImportDayDto(
        label = label,
        meals = meals.map { it.toDto() },
        weekday = weekday,
        totals = totals?.toDto(),
        target = target?.toDto(),
        remaining = remaining?.toDto(),
        over = over,
    )

private fun MealDraft.Meal.toDto() =
    MealImportMealDto(
        name = name,
        foods = foods.map { it.toDto() },
        optionLabel = optionLabel,
        optional = optional,
        alternatives = alternatives?.map { MealImportOptionDto(it.label, it.foods.map { food -> food.toDto() }) },
    )

private fun MealDraft.Food.toDto() =
    MealImportFoodDto(
        food = food,
        unit = unit,
        matchedName = matchedName,
        saveAsMine = saveAsMine,
        quantity = quantity,
        grams = grams,
        sourceText = sourceText,
        estimated = estimated,
        optional = optional,
        statedProteinG = statedProteinG,
        statedCarbG = statedCarbG,
        statedFatG = statedFatG,
        ingredientId = ingredientId,
        candidates = candidates?.map { ImportCandidateDto(it.id, it.name) },
        macros = macros?.toDto(),
        flags = flags,
        checks = checks,
    )

private fun PlanMacros.toDto() = ImportMacrosDto(calories = calories, proteinG = proteinG, carbG = carbG, fatG = fatG)

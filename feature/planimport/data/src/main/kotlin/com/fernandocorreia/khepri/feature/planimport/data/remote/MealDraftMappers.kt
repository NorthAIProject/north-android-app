package com.fernandocorreia.khepri.feature.planimport.data.remote

import com.fernandocorreia.khepri.core.api.model.ImportMacrosDto
import com.fernandocorreia.khepri.core.api.model.MacroOverageDto
import com.fernandocorreia.khepri.core.api.model.MacrosDto
import com.fernandocorreia.khepri.core.api.model.MealImportDayDto
import com.fernandocorreia.khepri.core.api.model.MealImportDraftDto
import com.fernandocorreia.khepri.core.api.model.MealImportFoodDto
import com.fernandocorreia.khepri.core.api.model.MealImportMealDto
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanMacros
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanOverage

internal fun MealImportDraftDto.toDraft() =
    MealDraft(
        name = name,
        planType = planType,
        mode = mode,
        hasTarget = hasTarget,
        canConfirm = canConfirm,
        days = days.map { it.toDay() },
        unparsed = unparsed,
        customCarbPct = customCarbPct,
        everyDay = everyDay,
        notes = notes,
    )

private fun MealImportDayDto.toDay() =
    MealDraft.Day(
        label = label,
        meals = meals.map { it.toMeal() },
        weekday = weekday,
        totals = totals?.toMacros(),
        target = target?.toMacros(),
        remaining = remaining?.toMacros(),
        over = over,
    )

private fun MealImportMealDto.toMeal() =
    MealDraft.Meal(
        name = name,
        foods = foods.map { it.toFood() },
        optionLabel = optionLabel,
        optional = optional,
        alternatives = alternatives?.map { option -> MealDraft.Option(option.label, option.foods.map { it.toFood() }) },
    )

private fun MealImportFoodDto.toFood() =
    MealDraft.Food(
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
        candidates = candidates?.map { MealDraft.Candidate(it.id, it.name) },
        macros = macros?.toMacros(),
        flags = flags,
        checks = checks,
    )

private fun ImportMacrosDto.toMacros() = PlanMacros(calories, proteinG, carbG, fatG)

internal fun MacroOverageDto.toOverage() =
    PlanOverage(
        canConfirm = canConfirm,
        days =
            days.map {
                PlanOverage.Day(it.weekday, it.target.toMacros(), it.consumed.toMacros(), it.over.toMacros())
            },
    )

private fun MacrosDto.toMacros() = PlanMacros(calories = calories, proteinG = proteinG, carbG = carbG, fatG = fatG)

package com.fernandocorreia.khepri.core.network

import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.api.model.MacroOverageDto
import com.fernandocorreia.khepri.core.api.model.MacrosDto
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.core.model.PlanOverage

/** The days a meal plan change was refused for, when this is that refusal: a 409 with a `MacroOverage` in it. */
public fun AppError.macroOverage(): PlanOverage? =
    (this as? AppError.Conflict)?.newerVersionJson?.let { body ->
        runCatching { ApiJson.default.decodeFromString<MacroOverageDto>(body).toOverage() }.getOrNull()
    }

private fun MacroOverageDto.toOverage() =
    PlanOverage(
        canConfirm = canConfirm,
        days =
            days.map {
                PlanOverage.Day(it.weekday, it.target.toMacros(), it.consumed.toMacros(), it.over.toMacros())
            },
    )

public fun MacrosDto.toMacros(): PlanMacros =
    PlanMacros(calories = calories, proteinG = proteinG, carbG = carbG, fatG = fatG)

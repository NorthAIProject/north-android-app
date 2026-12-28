package com.fernandocorreia.khepri.feature.nutrition.data.remote

import com.fernandocorreia.khepri.core.api.model.LogEstimateRequestDto
import com.fernandocorreia.khepri.core.api.model.MealEstimateItemDto
import com.fernandocorreia.khepri.core.api.model.MealScanDto
import com.fernandocorreia.khepri.core.api.model.ProgressAssistDto
import com.fernandocorreia.khepri.core.network.toEstimate
import com.fernandocorreia.khepri.feature.nutrition.domain.model.LoggedPlate
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlateReader
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlateScan

/** The one answer for every photo the person has read, whatever is in it. */
internal fun ProgressAssistDto.toPlateReader(): PlateReader? =
    providerLabel?.takeIf { available }?.let { PlateReader(it, ownProvider) }

/** `kind` is an open string: what matters is whether there is a plate. */
internal fun MealScanDto.toScan(): PlateScan =
    estimate?.let { PlateScan.Plate(it.toEstimate()) } ?: if (kind == "menu") PlateScan.Menu else PlateScan.NoFood

internal fun LoggedPlate.toDto() =
    LogEstimateRequestDto(
        id = id,
        name = name,
        items =
            foods.map {
                MealEstimateItemDto(
                    name = it.name,
                    grams = it.grams,
                    calories = it.macros.calories,
                    proteinG = it.macros.proteinG,
                    carbG = it.macros.carbG,
                    fatG = it.macros.fatG,
                    alcoholG = it.alcoholG,
                )
            },
    )

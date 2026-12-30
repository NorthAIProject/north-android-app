package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.CalculatorDto
import com.fernandocorreia.khepri.feature.progress.domain.model.CalorieGoal
import com.fernandocorreia.khepri.feature.progress.domain.model.FitnessBody
import java.time.LocalDate

internal fun CalculatorDto.toFitnessBody() =
    FitnessBody(
        weightKg = biometrics?.weightKg,
        born = biometrics?.let { LocalDate.parse(it.dateOfBirth) },
        sex = biometrics?.sex,
        goal = goal?.let { CalorieGoal(it.goal, it.calorieGoal, it.proteinG) },
    )

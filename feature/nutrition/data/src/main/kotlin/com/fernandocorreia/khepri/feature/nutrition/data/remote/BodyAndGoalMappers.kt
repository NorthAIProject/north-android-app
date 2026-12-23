package com.fernandocorreia.khepri.feature.nutrition.data.remote

import com.fernandocorreia.khepri.core.api.model.BiometricsRequestDto
import com.fernandocorreia.khepri.core.api.model.CalculatorDto
import com.fernandocorreia.khepri.core.api.model.MacroGoalRequestDto
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.feature.nutrition.domain.model.BodyAndGoal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.GoalChoice
import com.fernandocorreia.khepri.feature.nutrition.domain.model.GoalOptions
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MacroGoal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Measurements
import java.time.LocalDate

internal fun CalculatorDto.toBodyAndGoal() =
    BodyAndGoal(
        options = GoalOptions(options.activityLevels, options.goals, options.macroSplits),
        measurements =
            biometrics?.let { Measurements(it.weightKg, it.heightCm, LocalDate.parse(it.dateOfBirth), it.sex) },
        goal =
            goal?.let {
                MacroGoal(
                    choice = GoalChoice(it.activityLevel, it.goal, it.macroSplit),
                    daily =
                        PlanMacros(
                            calories = it.calorieGoal,
                            proteinG = it.proteinG,
                            carbG = it.carbG,
                            fatG = it.fatG,
                        ),
                    maintenance = it.tdee,
                )
            },
    )

internal fun Measurements.toDto() = BiometricsRequestDto(weightKg, heightCm, born.toString(), sex)

internal fun GoalChoice.toDto() = MacroGoalRequestDto(activityLevel = activity, goal = goal, macroSplit = split)

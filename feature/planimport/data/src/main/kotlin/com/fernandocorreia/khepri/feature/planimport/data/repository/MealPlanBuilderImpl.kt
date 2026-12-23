package com.fernandocorreia.khepri.feature.planimport.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.NutritionApi
import com.fernandocorreia.khepri.core.api.model.MealPlanIntakeDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.planimport.data.remote.toDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealIntake
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealIntakeStart
import com.fernandocorreia.khepri.feature.planimport.domain.repository.MealPlanBuilder
import javax.inject.Inject

internal class MealPlanBuilderImpl @Inject constructor(private val nutrition: NutritionApi) : MealPlanBuilder {
    override suspend fun start(): Outcome<MealIntakeStart> =
        apiCall(map = { MealIntakeStart(it.hasTarget, it.intake?.toIntake()) }) { nutrition.getMealPlanIntake() }

    override suspend fun build(intake: MealIntake): Outcome<MealDraft> =
        apiCall(map = { it.toDraft() }) { nutrition.generateMealPlan(intake.toDto()) }

    private fun MealPlanIntakeDto.toIntake() = MealIntake(objective, days, mealsPerDay, planType, exclusions, notes)

    private fun MealIntake.toDto() = MealPlanIntakeDto(objective, days, mealsPerDay, carbType, exclusions, notes)
}

package com.fernandocorreia.khepri.feature.nutrition.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.NutritionApi
import com.fernandocorreia.khepri.core.api.model.MealOptionRequestDto
import com.fernandocorreia.khepri.core.api.model.MealPlanDayRequestDto
import com.fernandocorreia.khepri.core.api.model.MealPlanDetailDto
import com.fernandocorreia.khepri.core.api.model.MealRequestDto
import com.fernandocorreia.khepri.core.api.model.OptionalRequestDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.nutrition.data.remote.toDto
import com.fernandocorreia.khepri.feature.nutrition.data.remote.toMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import javax.inject.Inject
import retrofit2.Response

internal class MealPlanRemote @Inject constructor(private val api: NutritionApi) {
    suspend fun plan(id: String): Outcome<MealPlanDetailDto> = whole { api.getMealPlan(id) }

    /** Sends [change]. The answer is the plan it left, or null when the server answers without it. */
    suspend fun send(planId: String, change: MealPlanEdit, confirm: Boolean): Outcome<MealPlanDetailDto?> =
        when (change) {
            is MealPlanEdit.Settings -> whole { api.updateMealPlan(planId, change.toDto(confirm)) }
            is MealPlanEdit.AddDay -> whole { api.addMealPlanDay(planId, MealPlanDayRequestDto(change.weekday)) }
            is MealPlanEdit.ChangeDay -> whole { api.updateMealPlanDay(change.dayId, change.target.toDto(confirm)) }
            is MealPlanEdit.AddMeal -> whole { api.addPlanMeal(change.dayId, MealRequestDto(change.name)) }
            is MealPlanEdit.AddOption -> whole { api.addMealOption(change.mealId, MealOptionRequestDto(change.label)) }
            is MealPlanEdit.PortionOptional ->
                whole { api.setMealPortionOptional(change.portionId, OptionalRequestDto(change.optional, confirm)) }
            is MealPlanEdit.MealOptional ->
                whole { api.setMealOptional(change.mealId, OptionalRequestDto(change.optional, confirm)) }
            is MealPlanEdit.AddPortions ->
                apiCall(map = { null }) { api.addMealPortions(change.mealId, change.toDto(confirm)) }
            is MealPlanEdit.RemoveDay -> gone { api.removeMealPlanDay(change.dayId) }
            is MealPlanEdit.RemoveMeal -> gone { api.removePlanMeal(change.mealId) }
            is MealPlanEdit.RemovePortion -> gone { api.removeMealPortion(change.portionId) }
        }

    private suspend fun whole(call: suspend () -> Response<MealPlanDetailDto>): Outcome<MealPlanDetailDto> =
        apiCall(map = { it.also(MealPlanDetailDto::toMealPlan) }, call)

    private suspend fun gone(call: suspend () -> Response<Unit>): Outcome<MealPlanDetailDto?> =
        when (val answer = apiCallUnit(call)) {
            is Outcome.Ok -> Outcome.Ok(null)
            is Outcome.Err -> answer
        }
}

package com.fernandocorreia.khepri.feature.nutrition.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.CaptureApi
import com.fernandocorreia.khepri.core.api.endpoint.NutritionApi
import com.fernandocorreia.khepri.core.api.model.IngredientListDto
import com.fernandocorreia.khepri.core.api.model.ParseRequestDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.nutrition.data.remote.toDto
import com.fernandocorreia.khepri.feature.nutrition.data.remote.toIngredients
import com.fernandocorreia.khepri.feature.nutrition.data.remote.toReadMeal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Ingredient
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewIngredient
import com.fernandocorreia.khepri.feature.nutrition.domain.model.ReadMeal
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.IngredientRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.MealReader
import javax.inject.Inject

internal class IngredientRepositoryImpl
@Inject
constructor(private val api: NutritionApi, private val capture: CaptureApi) : IngredientRepository, MealReader {
    override suspend fun search(query: String): Outcome<List<Ingredient>> =
        apiCall(map = IngredientListDto::toIngredients) { api.searchIngredients(q = query.ifEmpty { null }) }

    override suspend fun create(ingredient: NewIngredient): Outcome<Unit> =
        apiCall(map = {}) { api.createIngredient(ingredient.toDto()) }

    override suspend fun delete(ingredientId: String): Outcome<Unit> = apiCallUnit {
        api.deleteIngredient(ingredientId)
    }

    override suspend fun read(text: String): Outcome<ReadMeal> =
        apiCall(map = { it.toReadMeal() }) { capture.parseMealFoods(ParseRequestDto(text)) }
}

package com.fernandocorreia.khepri.feature.nutrition.domain.repository

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.nutrition.domain.model.FoodLog
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Ingredient
import com.fernandocorreia.khepri.feature.nutrition.domain.model.LoggedPlate
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewIngredient
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlateReader
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlateScan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.ReadMeal
import kotlinx.coroutines.flow.Flow

/** Today's food. Held in memory, never on disk; every write shows the log it answers. */
interface FoodLogRepository {
    /** What was read today: a log read on a day that has passed is not there. */
    fun observe(): Flow<Cached<FoodLog>?>

    suspend fun refresh(): Outcome<Unit>

    suspend fun logIngredient(ingredientId: String, grams: Double): Outcome<Unit>

    /** Logs a meal of a plan, or one option of it. */
    suspend fun logMeal(mealId: String): Outcome<Unit>

    suspend fun logPlate(plate: LoggedPlate): Outcome<Unit>

    suspend fun delete(entryId: String): Outcome<Unit>
}

/** The foods to choose from. Always asked, never kept. */
interface IngredientRepository {
    suspend fun search(query: String): Outcome<List<Ingredient>>

    suspend fun create(ingredient: NewIngredient): Outcome<Unit>

    suspend fun delete(ingredientId: String): Outcome<Unit>
}

interface PlateScanner {
    /** Who would read a photo; null when nobody may. */
    suspend fun reader(): Outcome<PlateReader?>

    /** Reads the plate in [photo] and writes nothing. */
    suspend fun scan(photo: PickedFile): Outcome<PlateScan>
}

interface MealReader {
    /** Finds the foods in [text] and writes nothing. */
    suspend fun read(text: String): Outcome<ReadMeal>
}

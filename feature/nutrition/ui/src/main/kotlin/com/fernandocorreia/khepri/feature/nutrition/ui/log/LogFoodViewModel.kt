package com.fernandocorreia.khepri.feature.nutrition.ui.log

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Ingredient
import com.fernandocorreia.khepri.feature.nutrition.domain.model.LoggableMeal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.portion
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.LoadLoggableMeals
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.LogIngredient
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.LogPlanMeal
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.SearchIngredients
import com.fernandocorreia.khepri.feature.nutrition.ui.components.IngredientResults
import com.fernandocorreia.khepri.feature.nutrition.ui.components.IngredientSearch
import com.fernandocorreia.khepri.feature.nutrition.ui.components.shown
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LogFoodUiState(
    val search: IngredientResults = IngredientResults(),
    /** The meals of the person's plans; null until they were read. */
    val meals: List<LoggableMeal>? = null,
    val picked: Ingredient? = null,
    val grams: Int = USUAL_GRAMS,
    val saving: Boolean = false,
    /** Why the meals did not load, or why nothing was logged. */
    val error: AppError? = null,
) {
    /**
     * Whether there is something to choose from. The plans' meals stand over the ingredients and one tap logs them, so
     * they never push in above a list already in reach.
     */
    val isReady: Boolean
        get() = search.query.isNotEmpty() || meals != null

    val offeredMeals: List<LoggableMeal>
        get() = meals.orEmpty().takeIf { search.query.isEmpty() }.orEmpty()

    /** What the grams chosen of the picked food come to. */
    val calories: Double
        get() = picked?.per100g?.portion(grams.toDouble())?.calories ?: 0.0

    companion object {
        const val USUAL_GRAMS = 100
        val GRAMS = 5..2000
        const val GRAMS_STEP = 5
    }
}

sealed interface LogFoodEvent {
    data class Search(val query: String) : LogFoodEvent

    data class Pick(val ingredient: Ingredient) : LogFoodEvent

    data class Grams(val count: Int) : LogFoodEvent

    /** Logs the picked food. */
    data object LogPicked : LogFoodEvent

    data class LogMeal(val mealId: String) : LogFoodEvent

    data object Retry : LogFoodEvent

    data object Cancel : LogFoodEvent
}

/** iOS `LogFoodSheet`: an ingredient by weight, or a whole meal of a plan. Logging closes it. */
@HiltViewModel
class LogFoodViewModel
@Inject
constructor(
    search: SearchIngredients,
    private val loadMeals: LoadLoggableMeals,
    private val logIngredient: LogIngredient,
    private val logPlanMeal: LogPlanMeal,
    private val navigator: Navigator,
) : ViewModel() {
    private val foods = IngredientSearch(search, viewModelScope)
    private val mutable = MutableStateFlow(LogFoodUiState())
    val state: StateFlow<LogFoodUiState> =
        combine(foods.results, mutable) { search, own -> own.copy(search = search) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LogFoodUiState())

    init {
        foods.again()
        launchMeals()
    }

    fun onEvent(event: LogFoodEvent) {
        if (mutable.value.saving) return
        when (event) {
            is LogFoodEvent.Search -> foods.type(event.query)
            is LogFoodEvent.Pick ->
                mutable.update { it.copy(picked = event.ingredient, grams = event.ingredient.usual()) }
            is LogFoodEvent.Grams -> mutable.update { it.copy(grams = event.count) }
            LogFoodEvent.LogPicked -> mutable.value.let { form -> form.picked?.let { logPicked(it, form.grams) } }
            is LogFoodEvent.LogMeal -> save { logPlanMeal(event.mealId) }
            LogFoodEvent.Retry -> retry()
            LogFoodEvent.Cancel -> navigator.close(Sheet.LogFood)
        }
    }

    private fun logPicked(food: Ingredient, grams: Int) = save { logIngredient(food.id, grams.toDouble()) }

    private fun retry() {
        if (foods.results.value.error != null) foods.again()
        if (mutable.value.meals == null || mutable.value.error != null) launchMeals()
    }

    private fun launchMeals() {
        viewModelScope.launch {
            mutable.update { it.copy(error = null) }
            val answer = loadMeals()
            mutable.update {
                when (answer) {
                    is Outcome.Ok -> it.copy(meals = answer.value)
                    is Outcome.Err -> it.copy(meals = it.meals.orEmpty(), error = answer.error.shown())
                }
            }
        }
    }

    private fun save(write: suspend () -> Outcome<Unit>) {
        mutable.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            when (val outcome = write()) {
                is Outcome.Ok -> navigator.close(Sheet.LogFood)
                is Outcome.Err -> mutable.update { it.copy(saving = false, error = outcome.error.shown()) }
            }
        }
    }

    /** One serving, or 100 g of a food without one. */
    private fun Ingredient.usual(): Int =
        servingGrams.roundToInt().takeIf { it > 0 }?.coerceAtMost(LogFoodUiState.GRAMS.last)
            ?: LogFoodUiState.USUAL_GRAMS

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

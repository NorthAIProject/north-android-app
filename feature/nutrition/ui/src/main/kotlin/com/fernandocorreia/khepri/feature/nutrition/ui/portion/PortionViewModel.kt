package com.fernandocorreia.khepri.feature.nutrition.ui.portion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Ingredient
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewPortion
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.EditMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.ObserveMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.SearchIngredients
import com.fernandocorreia.khepri.feature.nutrition.ui.components.IngredientResults
import com.fernandocorreia.khepri.feature.nutrition.ui.components.IngredientSearch
import com.fernandocorreia.khepri.feature.nutrition.ui.components.PortionGrams
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.PlanEditState
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.PlanEditing
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class PortionUiState(
    val search: IngredientResults = IngredientResults(),
    /** What the day has left; null for a meal it does not count. */
    val left: PlanMacros? = null,
    /** Whether the food goes to an option eaten instead of the meal's first. */
    val isAlternative: Boolean = false,
    val picked: Ingredient? = null,
    val grams: Int = PortionGrams.USUAL,
    /** What the day would have left with the picked food in it; null when the meal does not count. */
    val after: PlanMacros? = null,
    val edit: PlanEditState = PlanEditState(),
)

sealed interface PortionEvent {
    data class Search(val query: String) : PortionEvent

    data object Retry : PortionEvent

    data class Pick(val ingredient: Ingredient) : PortionEvent

    data class Grams(val count: Int) : PortionEvent

    data object Add : PortionEvent

    data object SaveAnyway : PortionEvent

    data object LeaveOut : PortionEvent

    data object Cancel : PortionEvent
}

/** iOS `PortionSheet`: a food for one option of a meal, against what its day has left. */
@HiltViewModel(assistedFactory = PortionViewModel.Factory::class)
class PortionViewModel
@AssistedInject
constructor(
    @Assisted private val route: Sheet.MealPortion,
    observe: ObserveMealPlan,
    search: SearchIngredients,
    edit: EditMealPlan,
    private val navigator: Navigator,
) : ViewModel() {
    private data class Picking(val food: Ingredient? = null, val grams: Int = PortionGrams.USUAL)

    private val foods = IngredientSearch(search, viewModelScope)
    private val editing = PlanEditing(route.planId, edit, viewModelScope)
    private val picking = MutableStateFlow(Picking())
    val state: StateFlow<PortionUiState> =
        combine(observe(route.planId), foods.results, picking, editing.state) { held, search, picking, edit ->
                val day = held?.value?.dayCounting(route.mealId)
                val isCounted = day?.meals?.any { it.id == route.mealId && !it.optional } == true
                val grams = picking.grams.toDouble()
                PortionUiState(
                    search = search,
                    left = day?.status?.remaining,
                    isAlternative = held?.value?.isAlternative(route.mealId) == true,
                    picked = picking.food,
                    grams = picking.grams,
                    after = picking.food?.takeIf { isCounted }?.let { day?.remainingAfter(it.per100g, grams) },
                    edit = edit,
                )
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PortionUiState())

    init {
        foods.again()
    }

    fun onEvent(event: PortionEvent) {
        if (editing.state.value.saving) return
        when (event) {
            is PortionEvent.Search -> foods.type(event.query)
            PortionEvent.Retry -> foods.again()
            is PortionEvent.Pick -> picking.update { it.copy(food = event.ingredient) }
            is PortionEvent.Grams -> picking.update { it.copy(grams = event.count) }
            PortionEvent.Add -> picking.value.food?.let { add(it, picking.value.grams) }
            PortionEvent.SaveAnyway -> editing.saveAnyway()
            PortionEvent.LeaveOut -> editing.leaveOut()
            PortionEvent.Cancel -> navigator.close(route)
        }
    }

    private fun add(food: Ingredient, grams: Int) {
        val portions = listOf(NewPortion(food.id, grams.toDouble()))
        editing.send(MealPlanEdit.AddPortions(route.mealId, portions)) { navigator.close(route) }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Sheet.MealPortion): PortionViewModel
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

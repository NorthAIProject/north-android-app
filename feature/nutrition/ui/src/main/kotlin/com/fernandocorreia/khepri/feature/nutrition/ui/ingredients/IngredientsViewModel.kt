package com.fernandocorreia.khepri.feature.nutrition.ui.ingredients

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.DeleteIngredient
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.SearchIngredients
import com.fernandocorreia.khepri.feature.nutrition.ui.components.IngredientResults
import com.fernandocorreia.khepri.feature.nutrition.ui.components.IngredientSearch
import com.fernandocorreia.khepri.feature.nutrition.ui.components.shown
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class IngredientsUiState(
    val search: IngredientResults = IngredientResults(),
    /** The ones being deleted. */
    val deleting: Set<String> = emptySet(),
    /** Why the last delete failed. */
    val error: AppError? = null,
)

sealed interface IngredientsEvent {
    data class Search(val query: String) : IngredientsEvent

    data class Delete(val ingredientId: String) : IngredientsEvent

    data object Retry : IngredientsEvent
}

/** iOS `IngredientsView`: every food to choose from, of which the person can delete their own. */
@HiltViewModel
class IngredientsViewModel
@Inject
constructor(search: SearchIngredients, private val delete: DeleteIngredient, bus: DataChangeBus) : ViewModel() {
    private val foods = IngredientSearch(search, viewModelScope)
    private val mutable = MutableStateFlow(IngredientsUiState())
    val state: StateFlow<IngredientsUiState> =
        combine(foods.results, mutable) { search, own -> own.copy(search = search) }
            .onStart { foods.again() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), IngredientsUiState())

    init {
        viewModelScope.launch { bus.reloads(DataScope.Nutrition).collect { foods.again() } }
    }

    fun onEvent(event: IngredientsEvent) {
        when (event) {
            is IngredientsEvent.Search -> foods.type(event.query)
            is IngredientsEvent.Delete -> remove(event.ingredientId)
            IngredientsEvent.Retry -> foods.again()
        }
    }

    private fun remove(id: String) {
        if (id in mutable.value.deleting) return
        mutable.update { it.copy(deleting = it.deleting + id, error = null) }
        viewModelScope.launch {
            val failed = delete(id) as? Outcome.Err
            mutable.update { it.copy(deleting = it.deleting - id, error = failed?.error?.shown()) }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

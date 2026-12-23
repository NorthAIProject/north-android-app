package com.fernandocorreia.khepri.feature.nutrition.ui.components

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Ingredient
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.SearchIngredients
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The foods that match [query]; [found] is null until the first answer and stays while the next one is looked for. */
data class IngredientResults(
    val query: String = "",
    val found: List<Ingredient>? = null,
    val error: AppError? = null,
)

/** Searches the foods as the person types, once they pause. Only the last search answers. */
internal class IngredientSearch(private val search: SearchIngredients, private val scope: CoroutineScope) {
    private val mutable = MutableStateFlow(IngredientResults())
    val results: StateFlow<IngredientResults> = mutable.asStateFlow()
    private var searching: Job? = null

    fun type(query: String) {
        mutable.update { it.copy(query = query) }
        launchSearch(PAUSE_MS)
    }

    /** Searches for the same words again, at once. */
    fun again() = launchSearch(waitMs = 0)

    private fun launchSearch(waitMs: Long) {
        searching?.cancel()
        searching = scope.launch {
            delay(waitMs)
            val answer = search(mutable.value.query)
            mutable.update {
                when (answer) {
                    is Outcome.Ok -> it.copy(found = answer.value, error = null)
                    is Outcome.Err -> it.copy(error = answer.error.shown())
                }
            }
        }
    }

    internal companion object {
        const val PAUSE_MS = 250L
    }
}

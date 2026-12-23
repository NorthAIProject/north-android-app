package com.fernandocorreia.khepri.feature.nutrition.ui.speak

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.ReadFood
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.PlanEditState

data class SpeakMealUiState(
    val text: String = "",
    val reading: Boolean = false,
    /** What was heard, one row a food; null before anything was read. */
    val foods: List<SpokenFood>? = null,
    val unparsed: List<String> = emptyList(),
    /** Why the text could not be read. */
    val error: AppError? = null,
    /** The row whose foods to choose from are open. */
    val choosing: Int? = null,
    val edit: PlanEditState = PlanEditState(),
) {
    val busy: Boolean
        get() = reading || edit.saving

    val canFind: Boolean
        get() = !busy && text.isNotBlank()

    /** The rows Add sends: ticked, with an ingredient chosen. */
    val kept: List<SpokenFood>
        get() = foods.orEmpty().filter { it.included && it.ingredientId != null }

    val canAdd: Boolean
        get() = !busy && kept.isNotEmpty()
}

/** One food heard. [ingredientId] is set from the start only when a single ingredient answers to its name. */
data class SpokenFood(val heard: ReadFood, val ingredientId: String?, val grams: Double, val included: Boolean) {
    constructor(
        heard: ReadFood
    ) : this(
        heard,
        heard.ingredientId,
        heard.grams.coerceIn(GRAMS.first.toDouble(), GRAMS.last.toDouble()),
        included = heard.ingredientId != null,
    )

    /** Choosing between two rices is the person saying which one they ate, so the choice ticks the row. */
    fun choosing(ingredientId: String): SpokenFood = copy(ingredientId = ingredientId, included = true)

    companion object {
        /** The server's own bounds for one portion. */
        val GRAMS = 1..5000
        const val STEP = 5
    }
}

sealed interface SpeakMealEvent {
    data class Text(val text: String) : SpeakMealEvent

    data object Find : SpeakMealEvent

    data class Include(val row: Int, val included: Boolean) : SpeakMealEvent

    data class OpenChoices(val row: Int) : SpeakMealEvent

    data object CloseChoices : SpeakMealEvent

    data class Choose(val row: Int, val ingredientId: String) : SpeakMealEvent

    data class Grams(val row: Int, val count: Int) : SpeakMealEvent

    data object Add : SpeakMealEvent

    data object SaveAnyway : SpeakMealEvent

    data object LeaveOut : SpeakMealEvent

    data object Cancel : SpeakMealEvent
}

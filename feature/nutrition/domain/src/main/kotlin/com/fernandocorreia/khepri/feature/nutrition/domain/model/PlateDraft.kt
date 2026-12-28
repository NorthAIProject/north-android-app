package com.fernandocorreia.khepri.feature.nutrition.domain.model

import com.fernandocorreia.khepri.core.model.MealEstimate
import com.fernandocorreia.khepri.core.model.PlanMacros
import kotlin.math.roundToInt

/** Who would read a photo of food, on the person's [own] key or not: named before one is sent. */
data class PlateReader(val provider: String, val own: Boolean)

/** What a photo was read as. */
sealed interface PlateScan {
    data class Plate(val estimate: MealEstimate) : PlateScan

    /** A menu or a recipe, which says nothing of what was eaten. */
    data object Menu : PlateScan

    data object NoFood : PlateScan
}

/** A plate to put in the log. The server takes an [id] once, so a retry cannot log the plate twice. */
data class LoggedPlate(val id: String, val name: String, val foods: List<MealEstimate.Food>)

/**
 * A scanned plate while the person corrects it. A food's macros follow its weight, and the server works out the
 * calories again when the plate is added. [id] is made once a scan.
 */
data class PlateDraft(
    val id: String,
    val name: String,
    val confidence: MealEstimate.Confidence,
    val notes: String?,
    val lines: List<Line>,
) {
    /** [typed] is what stands in the field, which may be no weight at all while it is being typed. */
    data class Line(val key: Int, val estimated: MealEstimate.Food, val typed: String) {
        /** The food at the weight in the field; null while that is none. */
        val food: MealEstimate.Food?
            get() {
                val grams = typed.toIntOrNull()?.takeIf { it in GRAMS && estimated.grams > 0 } ?: return null
                // Untouched, it goes back exactly as it came.
                return if (grams == estimated.shownGrams()) estimated else estimated.at(grams.toDouble())
            }
    }

    val totals: PlanMacros
        get() =
            lines
                .mapNotNull { it.food?.macros }
                .fold(PlanMacros(0.0, 0.0, 0.0, 0.0)) { sum, food ->
                    PlanMacros(
                        sum.calories + food.calories,
                        sum.proteinG + food.proteinG,
                        sum.carbG + food.carbG,
                        sum.fatG + food.fatG,
                    )
                }

    /** What can be added; null while nothing is on the plate or a weight is missing. */
    val plate: LoggedPlate?
        get() {
            val foods = lines.mapNotNull { it.food }
            return if (foods.isEmpty() || foods.size != lines.size) null else LoggedPlate(id, name, foods)
        }

    fun weigh(key: Int, typed: String): PlateDraft =
        copy(lines = lines.map { if (it.key == key) it.copy(typed = typed) else it })

    fun without(key: Int): PlateDraft = copy(lines = lines.filterNot { it.key == key })

    companion object {
        /** What the server takes for the weight of one food. */
        val GRAMS = 1..2000

        fun of(estimate: MealEstimate, id: String): PlateDraft =
            PlateDraft(
                id = id,
                name = estimate.name,
                confidence = estimate.confidence,
                notes = estimate.notes,
                lines = estimate.foods.mapIndexed { key, food -> Line(key, food, food.shownGrams().toString()) },
            )
    }
}

/** A trace of oil is still a gram. */
private fun MealEstimate.Food.shownGrams(): Int = grams.roundToInt().coerceAtLeast(1)

private fun MealEstimate.Food.at(weight: Double): MealEstimate.Food {
    val share = weight / grams
    return copy(
        grams = weight,
        macros =
            PlanMacros(macros.calories * share, macros.proteinG * share, macros.carbG * share, macros.fatG * share),
        alcoholG = alcoholG?.times(share),
    )
}

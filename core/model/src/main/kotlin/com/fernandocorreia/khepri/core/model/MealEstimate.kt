package com.fernandocorreia.khepri.core.model

/** A plate of food read off a photo: always an estimate. [totals] are of its [foods] together. */
public data class MealEstimate(
    val name: String,
    val foods: List<Food>,
    val totals: PlanMacros,
    val confidence: Confidence,
    /** One line on what was hard to judge. */
    val notes: String? = null,
) {
    /** [grams] of one food and what they come to; [alcoholG] of pure alcohol is counted in the calories. */
    public data class Food(
        val name: String,
        val grams: Double,
        val macros: PlanMacros,
        val alcoholG: Double? = null,
    )

    public enum class Confidence {
        Low,
        Medium,
        High,
    }
}

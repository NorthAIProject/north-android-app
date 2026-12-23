package com.fernandocorreia.khepri.feature.nutrition.domain.model

/** A meal read from a sentence. Nothing is added by reading it. [unparsed] is what was left out. */
data class ReadMeal(val foods: List<ReadFood>, val unparsed: List<String>)

/**
 * One food of it: [source] as it was said, [query] as it was looked up. [ingredientId] is set only when one food of the
 * catalog answers to it; [uncertain] when the grams are a guess.
 */
data class ReadFood(
    val source: String,
    val query: String,
    val grams: Double,
    val candidates: List<Candidate>,
    val uncertain: Boolean = false,
    val ingredientId: String? = null,
    val problem: String? = null,
) {
    data class Candidate(val id: String, val name: String)
}

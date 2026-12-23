package com.fernandocorreia.khepri.core.model

/** Energy in kcal and the three macros in grams: of a food, a meal, a day or its target. */
public data class PlanMacros(val calories: Double, val proteinG: Double, val carbG: Double, val fatG: Double)

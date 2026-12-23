package com.fernandocorreia.khepri.feature.planimport.domain.model

/** What a meal plan is built around. [objective] and [carbType] are the server's words. */
data class MealIntake(
    val objective: String,
    val days: Int,
    val mealsPerDay: Int,
    val carbType: String,
    /** Foods to leave out, in the person's words. */
    val exclusions: List<String>,
    val notes: String,
)

/** Whether there is a daily target to build to, and the answers given [last], if any were. */
data class MealIntakeStart(val hasTarget: Boolean, val last: MealIntake?)

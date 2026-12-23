package com.fernandocorreia.khepri.feature.nutrition.domain.model

import com.fernandocorreia.khepri.core.model.PlanMacros
import java.time.LocalDate

/** The body's measurements and the daily goal worked out from them, both null until there are any. */
data class BodyAndGoal(
    val options: GoalOptions,
    val measurements: Measurements? = null,
    val goal: MacroGoal? = null,
)

/** Always metric. [sex] is the server's word, [FEMALE] or [MALE]. */
data class Measurements(val weightKg: Double, val heightCm: Double, val born: LocalDate, val sex: String) {
    companion object {
        const val FEMALE = "female"
        const val MALE = "male"
    }
}

/** The server's ids for each choice, in the order to offer them. */
data class GoalOptions(val activities: List<String>, val goals: List<String>, val splits: List<String>)

data class GoalChoice(val activity: String, val goal: String, val split: String)

/** [maintenance]: the calories a day that keep the weight as it is. */
data class MacroGoal(val choice: GoalChoice, val daily: PlanMacros, val maintenance: Double)

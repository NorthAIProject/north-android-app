package com.fernandocorreia.khepri.feature.planimport.domain.model

import com.fernandocorreia.khepri.core.model.AppError
import kotlin.math.roundToInt

/** How saving a reviewed meal plan ended. */
sealed interface MealSave {
    data object Saved : MealSave

    /** Some day is over its target: refused until confirmed, or outright on an easy plan. */
    data class Over(val overage: PlanOverage) : MealSave

    /** Refused with what is wrong; [draft] is the same plan, recomputed, with a check on each line that blocks it. */
    data class Refused(val error: AppError, val draft: MealDraft) : MealSave
}

data class PlanOverage(val canConfirm: Boolean, val days: List<Day>) {
    /** [weekday] counts from Sunday, 0. */
    data class Day(val weekday: Int, val target: PlanMacros, val consumed: PlanMacros, val over: PlanMacros) {
        /** The macros over by half a gram or more, in whole grams. */
        val excesses: List<Excess>
            get() =
                Macro.entries
                    .filter { it.of(over) >= HALF_GRAM }
                    .map {
                        Excess(it, it.of(over).roundToInt(), it.of(consumed).roundToInt(), it.of(target).roundToInt())
                    }
    }

    data class Excess(val macro: Macro, val over: Int, val consumed: Int, val target: Int)

    enum class Macro(internal val of: (PlanMacros) -> Double) {
        Protein({ it.proteinG }),
        Carbs({ it.carbG }),
        Fat({ it.fatG }),
    }

    private companion object {
        const val HALF_GRAM = 0.5
    }
}

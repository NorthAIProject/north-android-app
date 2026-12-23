package com.fernandocorreia.khepri.core.model

import kotlin.math.roundToInt

/** The days a refused plan would put over their target. [canConfirm]: it is saved if the person says so. */
public data class PlanOverage(val canConfirm: Boolean, val days: List<Day>) {
    /** [weekday] counts from Sunday, 0. */
    public data class Day(val weekday: Int, val target: PlanMacros, val consumed: PlanMacros, val over: PlanMacros) {
        /** The macros over by half a gram or more, in whole grams. */
        public val excesses: List<Excess>
            get() =
                Macro.entries
                    .filter { it.of(over) >= HALF_GRAM }
                    .map {
                        Excess(it, it.of(over).roundToInt(), it.of(consumed).roundToInt(), it.of(target).roundToInt())
                    }
    }

    public data class Excess(val macro: Macro, val over: Int, val consumed: Int, val target: Int)

    public enum class Macro(internal val of: (PlanMacros) -> Double) {
        Protein({ it.proteinG }),
        Carbs({ it.carbG }),
        Fat({ it.fatG }),
    }

    private companion object {
        const val HALF_GRAM = 0.5
    }
}

package com.fernandocorreia.khepri.feature.nutrition.ui.daytarget

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.feature.nutrition.domain.model.CarbTypes
import com.fernandocorreia.khepri.feature.nutrition.domain.model.DayTarget
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.PlanEditState

/** Where a day's carbs come from. [key] is what the choice is saved under. */
sealed interface CarbRule {
    val key: String

    data object Plan : CarbRule {
        override val key = "plan"
    }

    data class Band(val type: String) : CarbRule {
        override val key = type
    }

    data object Exact : CarbRule {
        override val key = "exact"
    }

    companion object {
        /** In the order they are offered. */
        val ALL: List<CarbRule> = listOf(Plan) + CarbTypes.PRESETS.map(::Band) + Exact

        fun of(key: String): CarbRule = ALL.firstOrNull { it.key == key } ?: Plan
    }
}

data class DayTargetUiState(
    /** From Sunday, 0; null until the plan is read, and nothing can be changed before. */
    val weekday: Int? = null,
    /** The daily target, which no day can go above. */
    val limits: PlanMacros? = null,
    val rule: CarbRule = CarbRule.Plan,
    val carbG: Double? = null,
    val proteinG: Double? = null,
    val fatG: Double? = null,
    /** Why the plan could not be read. */
    val unread: AppError? = null,
    val edit: PlanEditState = PlanEditState(),
) {
    val canSave: Boolean
        get() = weekday != null && !edit.saving

    /** Exact grams left blank follow the plan. */
    fun toTarget(): DayTarget =
        DayTarget(
            carbs =
                when (rule) {
                    CarbRule.Plan -> DayTarget.Carbs.Plan
                    is CarbRule.Band -> DayTarget.Carbs.Band(rule.type)
                    CarbRule.Exact -> carbG?.let { DayTarget.Carbs.Grams(it) } ?: DayTarget.Carbs.Plan
                },
            proteinG = proteinG,
            fatG = fatG,
        )
}

sealed interface DayTargetEvent {
    data class Rule(val rule: CarbRule) : DayTargetEvent

    data class Carbs(val grams: Double?) : DayTargetEvent

    data class Protein(val grams: Double?) : DayTargetEvent

    data class Fat(val grams: Double?) : DayTargetEvent

    data object Retry : DayTargetEvent

    data object Save : DayTargetEvent

    data object SaveAnyway : DayTargetEvent

    data object LeaveOut : DayTargetEvent

    data object Cancel : DayTargetEvent
}

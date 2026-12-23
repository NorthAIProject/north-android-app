package com.fernandocorreia.khepri.feature.nutrition.ui.newplan

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.CarbType
import com.fernandocorreia.khepri.feature.nutrition.domain.model.CarbTypes
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MONDAY_FIRST
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMode
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanOptions

data class NewMealPlanUiState(
    /** What a plan can be made of; null until read. */
    val options: PlanOptions? = null,
    val form: MealPlanForm = MealPlanForm(),
    val saving: Boolean = false,
    val error: AppError? = null,
) {
    val canCreate: Boolean
        get() = options?.target != null && !saving && form.isComplete

    /** A custom share is for an advanced plan only. */
    val carbTypes: List<CarbType>
        get() = options?.carbTypes.orEmpty().filter { !it.advancedOnly || form.mode == PlanMode.Advanced }
}

/** [weekdays] count from Sunday, 0; an easy plan takes [dayCount] days from Monday instead. */
data class MealPlanForm(
    val name: String = "",
    val mode: PlanMode = PlanMode.Easy,
    val carbType: String = CarbTypes.MID,
    val customPct: Int = CarbTypes.CUSTOM_USUAL,
    val dayCount: Int = 7,
    val weekdays: Set<Int> = WORKING_WEEK,
) {
    val isComplete: Boolean
        get() = name.isNotBlank() && (mode == PlanMode.Easy || weekdays.isNotEmpty())

    /** Easy has no share of the person's own. */
    fun withMode(mode: PlanMode): MealPlanForm {
        val dropsShare = mode == PlanMode.Easy && carbType == CarbTypes.CUSTOM
        return copy(mode = mode, carbType = if (dropsShare) CarbTypes.MID else carbType)
    }

    fun toggle(weekday: Int): MealPlanForm =
        copy(weekdays = if (weekday in weekdays) weekdays - weekday else weekdays + weekday)

    fun toPlan(): NewMealPlan =
        NewMealPlan(
            name = name.trim(),
            mode = mode,
            carbType = carbType,
            customCarbPct = customPct.toDouble().takeIf { carbType == CarbTypes.CUSTOM },
            dayCount = dayCount.takeIf { mode == PlanMode.Easy },
            weekdays = MONDAY_FIRST.filter(weekdays::contains).takeIf { mode == PlanMode.Advanced },
        )
}

sealed interface NewMealPlanEvent {
    data class Name(val text: String) : NewMealPlanEvent

    data class Mode(val mode: PlanMode) : NewMealPlanEvent

    data class Carbs(val type: String) : NewMealPlanEvent

    data class CustomShare(val percent: Int) : NewMealPlanEvent

    data class DayCount(val days: Int) : NewMealPlanEvent

    data class Weekday(val fromSunday: Int) : NewMealPlanEvent

    data object SetGoal : NewMealPlanEvent

    data object Retry : NewMealPlanEvent

    data object Create : NewMealPlanEvent

    data object Cancel : NewMealPlanEvent
}

/** Monday to Friday, counted from Sunday, 0 (iOS). */
private val WORKING_WEEK = (1..5).toSet()

package com.fernandocorreia.khepri.feature.nutrition.domain.model

import com.fernandocorreia.khepri.core.model.PlanMacros

/** Easy: every day has the plan's target and nothing goes over it. Advanced: a day can have its own. */
enum class PlanMode {
    Easy,
    Advanced,
}

/** The server's ids of how much of the target's carbs a plan or a day takes. */
object CarbTypes {
    /** A share of the person's own, for an advanced plan only. */
    const val CUSTOM = "custom"
    const val MID = "mid_carb"

    /** Those with a fixed band. */
    val PRESETS = listOf("no_carb", "low_carb", MID, "high_carb")

    /** The percent of the target's carbs a [CUSTOM] plan can take, a [CUSTOM_STEP] at a time from [CUSTOM_USUAL]. */
    val CUSTOM_SHARES = 0..100
    const val CUSTOM_STEP = 5
    const val CUSTOM_USUAL = 40
}

/** Weekdays as the server counts them, from Sunday, 0, in the order a week is shown. */
val MONDAY_FIRST: List<Int> = listOf(1, 2, 3, 4, 5, 6, 0)

data class MealPlanSummary(
    val id: String,
    val name: String,
    val carbType: String,
    val mode: PlanMode,
    val dayCount: Int,
)

/** A plan of meals. [target] is the person's daily one; without it the plan can only be read. */
data class MealPlan(
    val id: String,
    val name: String,
    val description: String,
    val carbType: String,
    val mode: PlanMode,
    val days: List<PlanDay>,
    val customCarbPct: Double? = null,
    val target: PlanMacros? = null,
    /** The advice an imported plan carried beside its meals; null when blank. */
    val notes: String? = null,
) {
    val isAdvanced: Boolean
        get() = mode == PlanMode.Advanced

    val hasTarget: Boolean
        get() = target != null

    /** The weekdays the plan has no day for, Monday first. */
    val freeWeekdays: List<Int>
        get() = MONDAY_FIRST - days.map { it.weekday }.toSet()

    fun day(dayId: String): PlanDay? = days.firstOrNull { it.id == dayId }

    /**
     * The day [mealId] counts toward. Null for an alternative, which is eaten instead of its meal's first option and so
     * never moves the day.
     */
    fun dayCounting(mealId: String): PlanDay? = days.firstOrNull { day -> day.meals.any { it.id == mealId } }

    /** True for one of a meal's other options, not its counted first one. */
    fun isAlternative(mealId: String): Boolean = days.any { day ->
        day.meals.any { meal -> meal.alternatives.any { it.id == mealId } }
    }

    /** What can be logged on [today], counted from Sunday: its day's meals, or every day's when it has none. */
    fun loggableMeals(today: Int): List<LoggableMeal> {
        val todays = days.filter { it.weekday == today }
        return todays.ifEmpty { days }.flatMap { day -> day.loggable(name, day.weekday.takeIf { todays.isEmpty() }) }
    }

    private fun PlanDay.loggable(plan: String, weekday: Int?) = meals.flatMap { meal ->
        meal.options.map { option ->
            LoggableMeal(
                id = option.id,
                plan = plan,
                meal = meal.name,
                calories = option.calories,
                weekday = weekday,
                option = option.takeIf { meal.alternatives.isNotEmpty() },
            )
        }
    }
}

/** [weekday] counts from Sunday, 0. [status] is the server's, and null without a target. */
data class PlanDay(
    val id: String,
    val weekday: Int,
    val meals: List<PlanMeal>,
    val own: DayTarget = DayTarget(),
    val status: DayStatus? = null,
) {
    /** What the day would have left after [grams] of a food still being chosen; null without a target. */
    fun remainingAfter(per100g: PlanMacros, grams: Double): PlanMacros? = status?.let {
        it.remaining - per100g.portion(grams)
    }
}

data class DayStatus(
    val target: PlanMacros,
    val consumed: PlanMacros,
    val remaining: PlanMacros,
    val over: PlanMacros,
)

/** What an advanced day asks for itself; whatever is null, or [Carbs.Plan], follows the plan. */
data class DayTarget(val carbs: Carbs = Carbs.Plan, val proteinG: Double? = null, val fatG: Double? = null) {
    sealed interface Carbs {
        data object Plan : Carbs

        data class Band(val type: String) : Carbs

        data class Grams(val grams: Double) : Carbs
    }
}

/** A meal of a day: its [options], of which the first is the one the day counts. There is always one. */
data class PlanMeal(val name: String, val options: List<MealOption>, val optional: Boolean = false) {
    /** The first option's: what changes the meal as a whole acts on. */
    val id: String
        get() = options.first().id

    val alternatives: List<MealOption>
        get() = options.drop(1)
}

/** One choice of a meal, with an id of its own. [place] counts from 1 and names one without a [label]. */
data class MealOption(
    val id: String,
    val place: Int,
    val calories: Double,
    val portions: List<Portion>,
    val label: String? = null,
)

/** [source] is what an imported plan said for it. An [optional] one is offered, not counted. */
data class Portion(
    val id: String,
    val name: String,
    val grams: Double,
    val calories: Double,
    val source: String? = null,
    val estimated: Boolean = false,
    val optional: Boolean = false,
)

/** What a new plan can be made of. [target] is null until one is worked out, and then none can be made. */
data class PlanOptions(val maxDays: Int, val carbTypes: List<CarbType>, val target: PlanMacros? = null)

/** A band of the target's carbs; [aboutGrams] is what its default comes to in a day. */
data class CarbType(
    val id: String,
    val minPct: Double,
    val maxPct: Double,
    val advancedOnly: Boolean,
    val aboutGrams: Double? = null,
)

/** An easy plan takes a [dayCount] from Monday on, an advanced one its [weekdays]. */
data class NewMealPlan(
    val name: String,
    val mode: PlanMode,
    val carbType: String,
    val customCarbPct: Double? = null,
    val dayCount: Int? = null,
    val weekdays: List<Int>? = null,
)

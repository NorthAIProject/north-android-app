package com.fernandocorreia.khepri.feature.planimport.domain.model

/**
 * A meal plan read from a file, under review. Everything the server sent goes back with it: a null field was absent and
 * stays so, which is not the same as empty. The server recomputes all of it on every preview; [keepingIds] carries the
 * rows' ids across, so a list does not rebuild itself (and drop the keyboard) each time a total changes.
 */
data class MealDraft(
    val name: String,
    val planType: String,
    val mode: String,
    val hasTarget: Boolean,
    val canConfirm: Boolean,
    val days: List<Day>,
    val unparsed: List<String>,
    val customCarbPct: Double? = null,
    val everyDay: Boolean? = null,
    val notes: String? = null,
) {
    /** [weekday] counts from Sunday, 0; null until chosen. */
    data class Day(
        val label: String,
        val meals: List<Meal>,
        val weekday: Int? = null,
        val totals: PlanMacros? = null,
        val target: PlanMacros? = null,
        val remaining: PlanMacros? = null,
        val over: List<String>? = null,
        val id: String = newRowId(),
    )

    /** A meal slot. [foods] is its first option, the one its day counts; [alternatives] are eaten instead of it. */
    data class Meal(
        val name: String,
        val foods: List<Food>,
        val optionLabel: String? = null,
        val optional: Boolean? = null,
        val alternatives: List<Option>? = null,
        val id: String = newRowId(),
    ) {
        /** The whole meal is offered, not counted toward its day. */
        val isOptional: Boolean
            get() = optional == true

        /** Nothing left in any option: the slot is gone. */
        val isEmpty: Boolean
            get() = foods.isEmpty() && alternatives.isNullOrEmpty()
    }

    data class Option(val label: String, val foods: List<Food>, val id: String = newRowId())

    data class Food(
        val food: String,
        val unit: String,
        val matchedName: String,
        val saveAsMine: Boolean,
        val quantity: Double? = null,
        val grams: Double? = null,
        val sourceText: String? = null,
        val estimated: Boolean? = null,
        val optional: Boolean? = null,
        val statedProteinG: Double? = null,
        val statedCarbG: Double? = null,
        val statedFatG: Double? = null,
        val ingredientId: String? = null,
        val candidates: List<Candidate>? = null,
        val macros: PlanMacros? = null,
        val flags: List<String>? = null,
        val checks: List<String>? = null,
        val id: String = newRowId(),
    ) {
        /** The file states all three macros, so a food of the person's own can be made from them. */
        val hasStatedMacros: Boolean
            get() = statedProteinG != null && statedCarbG != null && statedFatG != null
    }

    data class Candidate(val id: String, val name: String)

    val isEveryDay: Boolean
        get() = everyDay == true

    val isAdvanced: Boolean
        get() = mode == ADVANCED

    /** The last day stays: nothing in the sheet adds one back, and the server refuses a draft with none. */
    val canRemoveDay: Boolean
        get() = days.size > 1

    /** The advice the file carried beside its meals; null when blank. */
    val advice: String?
        get() = notes?.trim()?.ifEmpty { null }

    /** This draft with [previous]'s ids, row by row. */
    fun keepingIds(previous: MealDraft): MealDraft =
        copy(
            days =
                days.mapIndexed { index, day ->
                    val old = previous.days.getOrNull(index) ?: return@mapIndexed day
                    day.copy(id = old.id, meals = day.meals.zipKept(old.meals) { meal, was -> meal.keepingIds(was) })
                }
        )

    companion object {
        const val EASY = "easy"
        const val ADVANCED = "advanced"
        const val CUSTOM = "custom"

        /** The carb types with a fixed band; [CUSTOM] is for an advanced plan only. */
        val CARB_TYPES = listOf("no_carb", "low_carb", "mid_carb", "high_carb")

        /** Weekdays as the server counts them, in the order a week is shown. */
        val MONDAY_FIRST = listOf(1, 2, 3, 4, 5, 6, 0)
    }
}

data class PlanMacros(val calories: Double, val proteinG: Double, val carbG: Double, val fatG: Double)

private fun MealDraft.Meal.keepingIds(old: MealDraft.Meal): MealDraft.Meal =
    copy(
        id = old.id,
        foods = foods.zipKept(old.foods) { food, was -> food.copy(id = was.id) },
        alternatives =
            alternatives?.zipKept(old.alternatives.orEmpty()) { option, was ->
                option.copy(
                    id = was.id,
                    foods = option.foods.zipKept(was.foods) { food, wasFood -> food.copy(id = wasFood.id) },
                )
            },
    )

/** Each item with the one that was in its place, or as it is when there was none. */
private fun <T> List<T>.zipKept(old: List<T>, keep: (T, T) -> T): List<T> = mapIndexed { index, item ->
    old.getOrNull(index)?.let { keep(item, it) } ?: item
}

package com.fernandocorreia.khepri.feature.planimport.domain.model

/** A change the person makes to a [MealDraft]. */
sealed interface MealEdit {
    /** The change moves a total, so the server is asked to recompute; typing a name does not. */
    val movesTotals: Boolean
        get() = true

    data class Name(val text: String) : MealEdit {
        override val movesTotals = false
    }

    data class Mode(val mode: String) : MealEdit

    data class CarbType(val planType: String) : MealEdit

    data class CarbShare(val percent: Double?) : MealEdit

    data class Weekday(val dayId: String, val weekday: Int?) : MealEdit

    data class RemoveDay(val dayId: String) : MealEdit

    data class MealName(val mealId: String, val text: String) : MealEdit {
        override val movesTotals = false
    }

    data class MealOptional(val mealId: String, val optional: Boolean) : MealEdit

    data class Ingredient(val foodId: String, val choice: IngredientChoice) : MealEdit

    data class Grams(val foodId: String, val grams: Double?) : MealEdit

    data class RemoveFood(val foodId: String) : MealEdit
}

sealed interface IngredientChoice {
    data object None : IngredientChoice

    /** The person's own food, made from the macros the file states. */
    data object Mine : IngredientChoice

    data class Catalog(val id: String) : IngredientChoice
}

val MealDraft.Food.choice: IngredientChoice
    get() =
        when {
            saveAsMine -> IngredientChoice.Mine
            else -> ingredientId?.let(IngredientChoice::Catalog) ?: IngredientChoice.None
        }

fun MealDraft.edited(edit: MealEdit): MealDraft =
    when (edit) {
        is MealEdit.Name -> copy(name = edit.text)
        is MealEdit.Mode -> copy(mode = edit.mode)
        is MealEdit.CarbType -> copy(planType = edit.planType)
        is MealEdit.CarbShare -> copy(customCarbPct = edit.percent)
        is MealEdit.Weekday ->
            copy(days = days.map { if (it.id == edit.dayId) it.copy(weekday = edit.weekday) else it })
        is MealEdit.RemoveDay -> if (canRemoveDay) copy(days = days.filterNot { it.id == edit.dayId }) else this
        is MealEdit.MealName -> meal(edit.mealId) { it.copy(name = edit.text) }
        // Absent, not false: how the server writes a meal that counts.
        is MealEdit.MealOptional -> meal(edit.mealId) { it.copy(optional = if (edit.optional) true else null) }
        is MealEdit.Ingredient -> food(edit.foodId) { it.choosing(edit.choice) }
        is MealEdit.Grams -> food(edit.foodId) { it.copy(grams = edit.grams) }
        is MealEdit.RemoveFood -> meals { list -> list.map { it.without(edit.foodId) }.filterNot { it.isEmpty } }
    }

/**
 * The meal without the food. An alternative left empty goes; a first option left empty is replaced by the next one, as
 * saving would do, so the day's total shows what will be counted.
 */
private fun MealDraft.Meal.without(foodId: String): MealDraft.Meal {
    val left = foods.filterNot { it.id == foodId }
    val others =
        alternatives
            ?.map { option -> option.copy(foods = option.foods.filterNot { it.id == foodId }) }
            ?.filterNot { it.foods.isEmpty() }
    val next = others?.firstOrNull()
    return if (left.isEmpty() && next != null) {
        copy(foods = next.foods, optionLabel = next.label.ifEmpty { null }, alternatives = others.drop(1))
    } else {
        copy(foods = left, alternatives = others)
    }
}

private fun MealDraft.Food.choosing(choice: IngredientChoice): MealDraft.Food =
    copy(saveAsMine = choice == IngredientChoice.Mine, ingredientId = (choice as? IngredientChoice.Catalog)?.id)

private fun MealDraft.meals(change: (List<MealDraft.Meal>) -> List<MealDraft.Meal>): MealDraft =
    copy(days = days.map { it.copy(meals = change(it.meals)) })

private fun MealDraft.meal(id: String, change: (MealDraft.Meal) -> MealDraft.Meal): MealDraft = meals { list ->
    list.map { if (it.id == id) change(it) else it }
}

private fun MealDraft.food(id: String, change: (MealDraft.Food) -> MealDraft.Food): MealDraft {
    fun List<MealDraft.Food>.changed() = map { if (it.id == id) change(it) else it }
    return meals { list ->
        list.map { meal ->
            meal.copy(
                foods = meal.foods.changed(),
                alternatives = meal.alternatives?.map { it.copy(foods = it.foods.changed()) },
            )
        }
    }
}

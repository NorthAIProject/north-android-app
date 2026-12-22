package com.fernandocorreia.khepri.feature.planimport.domain

import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.WorkoutDraft

internal fun food(name: String, grams: Double? = 100.0) =
    MealDraft.Food(food = name, unit = "g", matchedName = "", saveAsMine = false, grams = grams)

internal fun mealDraft(vararg days: List<Pair<String, List<MealDraft.Food>>>) =
    MealDraft(
        name = "Cut",
        planType = "low_carb",
        mode = "easy",
        hasTarget = true,
        canConfirm = false,
        days =
            days.mapIndexed { index, meals ->
                MealDraft.Day("Day ${index + 1}", meals.map { (name, foods) -> MealDraft.Meal(name, foods) })
            },
        unparsed = emptyList(),
    )

/** An every-day draft with one lunch of three options, as the reader returns a nutritionist's PDF. */
internal fun optionsDraft(): MealDraft {
    val lunch =
        MealDraft.Meal(
            "Almoço",
            listOf(food("Chicken breast", 150.0)),
            optionLabel = "Opção 1",
            alternatives =
                listOf(
                    MealDraft.Option("Opção 2", listOf(food("Cod", 250.0).copy(estimated = true))),
                    MealDraft.Option("", listOf(food("Tofu"), food("Rice"))),
                ),
        )
    return mealDraft(listOf("Snack" to listOf(food("Apple"))))
        .let { it.copy(everyDay = true, notes = " Beber 2 L de água.\nSem açúcar. ") }
        .let { draft -> draft.copy(days = draft.days.map { it.copy(meals = listOf(lunch) + it.meals) }) }
}

internal fun workoutDraft(vararg weekdays: String, name: String = "Strength") =
    WorkoutDraft(
        name,
        weekdays.mapIndexed { index, weekday ->
            WorkoutDraft.Day(
                "Day ${index + 1}",
                weekday,
                listOf(WorkoutDraft.Exercise("Squat", reps = "8", load = "", notes = "", sets = 3)),
            )
        },
        unparsed = emptyList(),
    )

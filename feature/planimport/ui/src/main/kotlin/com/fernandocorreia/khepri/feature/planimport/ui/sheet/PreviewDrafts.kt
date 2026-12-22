// What a file said, never app copy.
@file:Suppress("MagicNumber", "NoHardcodedUiText")

package com.fernandocorreia.khepri.feature.planimport.ui.sheet

import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanMacros
import com.fernandocorreia.khepri.feature.planimport.domain.model.WorkoutDraft

/** Drafts for previews and screenshots. */
internal val previewWorkout =
    WorkoutDraft(
        name = "Strength, 2 days",
        days =
            listOf(
                WorkoutDraft.Day(
                    label = "Upper",
                    weekday = "Monday",
                    exercises =
                        listOf(
                            WorkoutDraft.Exercise("Bench press", "8-10", "60 kg", "Slow on the way down", 4, 90),
                            WorkoutDraft.Exercise(
                                name = "Plank",
                                reps = "",
                                load = "",
                                notes = "",
                                flags = listOf("No set count in the file"),
                            ),
                        ),
                ),
                WorkoutDraft.Day(
                    label = "",
                    weekday = "",
                    exercises = listOf(WorkoutDraft.Exercise("Squat", "5", "100 kg", "", 5, 180)),
                ),
            ),
        unparsed = listOf("Warm up for 10 minutes"),
    )

internal val previewMeal =
    MealDraft(
        name = "Autumn cut",
        planType = "mid_carb",
        mode = MealDraft.ADVANCED,
        hasTarget = true,
        canConfirm = true,
        days =
            listOf(
                MealDraft.Day(
                    label = "Day 1",
                    weekday = 1,
                    totals = PlanMacros(1500.0, 130.2, 94.4, 50.1),
                    target = PlanMacros(1600.0, 140.0, 78.0, 60.0),
                    remaining = PlanMacros(100.0, 9.8, -16.4, 9.9),
                    over = listOf("16 g over on carbs"),
                    meals =
                        listOf(
                            MealDraft.Meal(
                                name = "Lunch",
                                foods = listOf(previewChicken()),
                                optionLabel = "Option A",
                                alternatives = listOf(MealDraft.Option("", listOf(previewFish()))),
                            ),
                            MealDraft.Meal("Snack", listOf(previewApple()), optional = true),
                        ),
                ),
                MealDraft.Day(label = "Day 2", meals = listOf(MealDraft.Meal("Dinner", listOf(previewApple())))),
            ),
        unparsed = listOf("Supplements as usual"),
        notes = "Drink 2 L of water.",
    )

private fun previewChicken() =
    MealDraft.Food(
        food = "Chicken breast",
        unit = "g",
        matchedName = "Chicken breast, grilled",
        saveAsMine = false,
        quantity = 150.0,
        grams = 150.0,
        sourceText = "150 g frango grelhado",
        statedProteinG = 46.0,
        statedCarbG = 0.0,
        statedFatG = 5.0,
        ingredientId = "i1",
        candidates = listOf(MealDraft.Candidate("i1", "Chicken breast, grilled")),
        macros = PlanMacros(240.0, 45.5, 0.0, 5.4),
    )

private fun previewFish() =
    MealDraft.Food(
        food = "White fish",
        unit = "",
        matchedName = "",
        saveAsMine = false,
        grams = 250.5,
        estimated = true,
        flags = listOf("The file gives no amount"),
        checks = listOf("Choose an ingredient"),
    )

private fun previewApple() =
    MealDraft.Food(
        food = "Apple",
        unit = "un",
        matchedName = "Apple, raw",
        saveAsMine = false,
        quantity = 1.0,
        grams = 180.0,
        optional = true,
        ingredientId = "i2",
        macros = PlanMacros(94.0, 0.5, 25.0, 0.3),
    )

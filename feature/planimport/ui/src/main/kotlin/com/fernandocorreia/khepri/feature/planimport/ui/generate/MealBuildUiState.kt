package com.fernandocorreia.khepri.feature.planimport.ui.generate

import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealIntake
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.PlanImportUiState
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.PlanReviewEvent

data class MealBuildUiState(
    val form: MealBuildForm = MealBuildForm(),
    /** Null until it is known whether there is a daily target to build to. */
    val hasTarget: Boolean? = null,
    val open: BuildMenu? = null,
    /** The draft once built, reviewed as an imported one is; before that, the form. */
    val review: PlanImportUiState = PlanImportUiState(),
)

/** The answers as they are edited; [exclusions] is one text, split when sent. */
data class MealBuildForm(
    val objective: String = "maintenance",
    val days: Int = 3,
    val mealsPerDay: Int = 4,
    val carbType: String = "mid_carb",
    val exclusions: String = "",
    val notes: String = "",
) {
    /** The answers of [last] time. One this build cannot offer goes back to the usual. */
    constructor(
        last: MealIntake
    ) : this(
        objective = last.objective.takeIf { it in OBJECTIVES } ?: "maintenance",
        days = last.days.coerceIn(DAYS),
        mealsPerDay = last.mealsPerDay.coerceIn(MEALS),
        carbType = last.carbType.takeIf { it in MealDraft.CARB_TYPES } ?: "mid_carb",
        exclusions = last.exclusions.joinToString(", "),
        notes = last.notes,
    )

    fun toIntake(): MealIntake =
        MealIntake(
            objective,
            days,
            mealsPerDay,
            carbType,
            exclusions.split(',', ';', '\n').map { it.trim() }.filter { it.isNotEmpty() },
            notes.trim(),
        )

    companion object {
        val OBJECTIVES = listOf("cutting", "maintenance", "bulking")
        val DAYS = 1..7
        val MEALS = 1..8
    }
}

enum class BuildMenu {
    Objective,
    Carbs,
}

sealed interface MealBuildEvent {
    data class Objective(val key: String) : MealBuildEvent

    data class Days(val count: Int) : MealBuildEvent

    data class Meals(val count: Int) : MealBuildEvent

    data class Carbs(val type: String) : MealBuildEvent

    data class Exclusions(val text: String) : MealBuildEvent

    data class Notes(val text: String) : MealBuildEvent

    data class Open(val menu: BuildMenu) : MealBuildEvent

    data object CloseMenu : MealBuildEvent

    data object SetGoal : MealBuildEvent

    data object Retry : MealBuildEvent

    data object Build : MealBuildEvent

    data class Review(val event: PlanReviewEvent) : MealBuildEvent
}

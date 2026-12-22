package com.fernandocorreia.khepri.feature.planimport.domain.model

import com.fernandocorreia.khepri.core.model.PlanKind

/** What one file held: at least one plan. [unread] says why its second plan could not be read. */
data class PlanDrafts(val workout: WorkoutDraft? = null, val meal: MealDraft? = null, val unread: String? = null) {
    /** The plans found, the [expected] kind first. */
    fun plans(expected: PlanKind): List<FoundPlan> =
        listOfNotNull(workout?.let(FoundPlan::Workout), meal?.let(FoundPlan::Meal)).sortedByDescending {
            it.kind == expected
        }
}

sealed interface FoundPlan {
    val kind: PlanKind

    data class Workout(val draft: WorkoutDraft) : FoundPlan {
        override val kind = PlanKind.Workout
    }

    data class Meal(val draft: MealDraft) : FoundPlan {
        override val kind = PlanKind.Meal
    }
}

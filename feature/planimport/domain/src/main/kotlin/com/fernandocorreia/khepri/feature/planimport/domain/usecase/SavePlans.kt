package com.fernandocorreia.khepri.feature.planimport.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.GraceNames
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealSave
import com.fernandocorreia.khepri.feature.planimport.domain.model.WorkoutDraft
import com.fernandocorreia.khepri.feature.planimport.domain.repository.PlanImportRepository
import javax.inject.Inject

/** Saves a reviewed workout plan as a new one. */
class SaveWorkoutPlan
@Inject
constructor(
    private val repository: PlanImportRepository,
    private val writes: AccountWrites,
    private val grace: BackgroundGrace,
    private val bus: DataChangeBus,
) {
    suspend operator fun invoke(draft: WorkoutDraft): Outcome<Unit> = writes.run {
        grace
            .run(GraceNames.PLAN_SAVE) { repository.saveWorkout(draft) }
            .also { if (it is Outcome.Ok) bus.changed(DataScope.Training) }
    }
}

/** Asks for an edited meal plan's totals, grams and checks. Writes nothing, so closing the sheet cancels it. */
class PreviewMealPlan @Inject constructor(private val repository: PlanImportRepository) {
    suspend operator fun invoke(draft: MealDraft): Outcome<MealDraft> = repository.previewMeal(draft)
}

/** Saves a reviewed meal plan as a new one; `confirmOverage` once the person accepted the days over target. */
class SaveMealPlan
@Inject
constructor(
    private val repository: PlanImportRepository,
    private val writes: AccountWrites,
    private val grace: BackgroundGrace,
    private val bus: DataChangeBus,
) {
    suspend operator fun invoke(draft: MealDraft, confirmOverage: Boolean): Outcome<MealSave> = writes.run {
        grace
            .run(GraceNames.PLAN_SAVE) { repository.saveMeal(draft, confirmOverage) }
            .also { if (it is Outcome.Ok && it.value == MealSave.Saved) bus.changed(DataScope.Nutrition) }
    }
}

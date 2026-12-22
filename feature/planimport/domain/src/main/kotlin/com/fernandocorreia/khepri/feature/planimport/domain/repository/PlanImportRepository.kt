package com.fernandocorreia.khepri.feature.planimport.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealSave
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanDrafts
import com.fernandocorreia.khepri.feature.planimport.domain.model.WorkoutDraft

/** Reading a plan out of a file, and saving it once checked. The server keeps nothing until a save. */
interface PlanImportRepository {
    /** The server finds whichever plans [file] holds; [expecting] is the kind it tries first. Up to five minutes. */
    suspend fun parse(file: PickedFile, expecting: PlanKind): Outcome<PlanDrafts>

    suspend fun saveWorkout(draft: WorkoutDraft): Outcome<Unit>

    /** Recomputes an edited draft: ingredients, grams, each day's target and overage. Writes nothing. */
    suspend fun previewMeal(draft: MealDraft): Outcome<MealDraft>

    suspend fun saveMeal(draft: MealDraft, confirmOverage: Boolean): Outcome<MealSave>
}

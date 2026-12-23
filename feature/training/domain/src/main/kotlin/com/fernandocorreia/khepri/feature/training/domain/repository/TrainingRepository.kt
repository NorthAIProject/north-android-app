package com.fernandocorreia.khepri.feature.training.domain.repository

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.training.domain.model.PlanEdit
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import kotlinx.coroutines.flow.Flow

/** The followed plan and its week, shared by every training screen (iOS `TrainingStore`). */
interface TrainingRepository {
    /** What is stored, then what was last read; null until either is there. */
    fun observe(): Flow<Cached<Training>?>

    suspend fun refresh(): Outcome<Unit>

    /** Reads another saved plan into [Training.otherDetails], once. */
    suspend fun loadPlan(planId: String): Outcome<Unit>

    /** Follows a saved plan. A failure is also the [Training.notice]. */
    suspend fun follow(planId: String): Outcome<Unit>

    /**
     * Makes one [change] to the followed plan, whose version on screen is [version]. True when the plan shown is
     * another one after it; false when nothing was sent, because another change is still running or the plan turned out
     * to be another one. What the person must know is the [Training.notice].
     */
    suspend fun edit(version: String, change: PlanEdit): Outcome<Boolean>
}

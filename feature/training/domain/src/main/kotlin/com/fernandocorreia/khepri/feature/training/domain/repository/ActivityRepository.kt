package com.fernandocorreia.khepri.feature.training.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityLog

/** What the person has done, beyond the plan. */
interface ActivityRepository {
    /** Records a finished activity. A strength one completes the plan day of the weekday it started on. */
    suspend fun log(activity: ActivityLog): Outcome<Unit>
}

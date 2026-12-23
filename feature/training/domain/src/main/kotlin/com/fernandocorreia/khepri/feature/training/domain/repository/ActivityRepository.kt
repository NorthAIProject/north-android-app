package com.fernandocorreia.khepri.feature.training.domain.repository

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityHistory
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityLog
import kotlinx.coroutines.flow.Flow

/** What the person has done, beyond the plan. */
interface ActivityRepository {
    /** The latest activities and the kinds there are to log. Never on disk. */
    fun observe(): Flow<Cached<ActivityHistory>?>

    suspend fun refresh(): Outcome<Unit>

    /** Records a finished activity. A strength one completes the plan day of the weekday it started on. */
    suspend fun log(activity: ActivityLog): Outcome<Unit>
}

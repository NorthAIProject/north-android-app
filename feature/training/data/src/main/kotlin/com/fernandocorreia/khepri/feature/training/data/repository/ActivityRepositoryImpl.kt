package com.fernandocorreia.khepri.feature.training.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.ActivityApi
import com.fernandocorreia.khepri.core.api.model.LogActivityRequestDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityLog
import com.fernandocorreia.khepri.feature.training.domain.repository.ActivityRepository
import javax.inject.Inject

internal class ActivityRepositoryImpl @Inject constructor(private val api: ActivityApi) : ActivityRepository {
    override suspend fun log(activity: ActivityLog): Outcome<Unit> =
        apiCall(map = {}) {
            api.logActivity(
                LogActivityRequestDto(activity.code, activity.minutes, activity.startedAt, activity.distanceKm)
            )
        }
}

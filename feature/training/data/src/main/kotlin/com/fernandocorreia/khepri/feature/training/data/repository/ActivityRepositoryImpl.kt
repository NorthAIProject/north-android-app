package com.fernandocorreia.khepri.feature.training.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.ActivityApi
import com.fernandocorreia.khepri.core.api.model.ActivityOverviewDto
import com.fernandocorreia.khepri.core.api.model.LogActivityRequestDto
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.Snapshot
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.training.data.remote.toHistory
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityHistory
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityLog
import com.fernandocorreia.khepri.feature.training.domain.repository.ActivityRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** What was done is held in memory only. */
internal class ActivityRepositoryImpl
@Inject
constructor(private val api: ActivityApi, private val snapshots: AccountSnapshots) : ActivityRepository {
    override fun observe(): Flow<Cached<ActivityHistory>?> = snapshots.observe(OVERVIEW)

    override suspend fun refresh(): Outcome<Unit> =
        snapshots.refresh(
            OVERVIEW,
            fetch = { apiCall(map = { it.also(ActivityOverviewDto::toHistory) }) { api.getActivity() } },
            toDisk = { null },
            hold = true,
        )

    override suspend fun log(activity: ActivityLog): Outcome<Unit> =
        apiCall(map = {}) {
            api.logActivity(
                LogActivityRequestDto(activity.code, activity.minutes, activity.startedAt, activity.distanceKm)
            )
        }

    private companion object {
        val OVERVIEW = Snapshot("activity", ActivityOverviewDto.serializer(), ActivityOverviewDto::toHistory)
    }
}

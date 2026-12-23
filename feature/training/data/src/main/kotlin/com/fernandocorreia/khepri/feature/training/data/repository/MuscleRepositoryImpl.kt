package com.fernandocorreia.khepri.feature.training.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.BodyApi
import com.fernandocorreia.khepri.core.api.model.BodyMapDto
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.Snapshot
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.training.data.remote.toHeat
import com.fernandocorreia.khepri.feature.training.domain.model.MuscleHeat
import com.fernandocorreia.khepri.feature.training.domain.repository.MuscleRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** The last week's heat is held in memory only. */
internal class MuscleRepositoryImpl
@Inject
constructor(private val api: BodyApi, private val snapshots: AccountSnapshots) : MuscleRepository {
    override fun observe(): Flow<Cached<MuscleHeat>?> = snapshots.observe(HEAT)

    override suspend fun refresh(): Outcome<Unit> =
        snapshots.refresh(
            HEAT,
            fetch = { apiCall(map = { it.also(BodyMapDto::toHeat) }) { api.getBodyMap(DAYS) } },
            toDisk = { null },
            hold = true,
        )

    private companion object {
        const val DAYS = 7
        val HEAT = Snapshot("muscle_heat", BodyMapDto.serializer(), BodyMapDto::toHeat)
    }
}

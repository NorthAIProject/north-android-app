package com.fernandocorreia.khepri.feature.training.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.TrainingApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.map
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.training.data.remote.toIntake
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingIntake
import com.fernandocorreia.khepri.feature.training.domain.repository.IntakeRepository
import javax.inject.Inject

internal class IntakeRepositoryImpl
@Inject
constructor(
    private val api: TrainingApi,
    private val remote: TrainingRemote,
    private val shelf: TrainingShelf,
    private val holder: HeldTraining,
) : IntakeRepository {
    override suspend fun latest(): Outcome<TrainingIntake?> {
        val answer = apiCall(map = { it.toIntake() }) { api.getLatestIntake() }
        return if (answer is Outcome.Err && answer.error is AppError.NotFound) Outcome.Ok(null) else answer
    }

    override suspend fun create(intake: TrainingIntake): Outcome<Unit> = holder.signedIn { account ->
        remote.created(intake).map { shelf.follow(account, it) }
    }
}

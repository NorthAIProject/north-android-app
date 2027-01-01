package com.fernandocorreia.khepri.feature.training.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.TrainingApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.map
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.training.data.remote.toDto
import com.fernandocorreia.khepri.feature.training.data.remote.toSuggestion
import com.fernandocorreia.khepri.feature.training.data.remote.toWeek
import com.fernandocorreia.khepri.feature.training.domain.model.Week
import com.fernandocorreia.khepri.feature.training.domain.model.WeekRequest
import com.fernandocorreia.khepri.feature.training.domain.model.WeekSuggestion
import com.fernandocorreia.khepri.feature.training.domain.repository.WeekRepository
import javax.inject.Inject

internal class WeekRepositoryImpl
@Inject
constructor(
    private val api: TrainingApi,
    private val remote: TrainingRemote,
    private val shelf: TrainingShelf,
    private val holder: HeldTraining,
) : WeekRepository {
    override suspend fun nextWeek(): Outcome<Week> =
        apiCall(map = { it.toWeek() }) { api.getTrainingWeek(TrainingApi.WeekGetTrainingWeek.NEXT) }

    override suspend fun suggest(request: WeekRequest, next: Boolean): Outcome<WeekSuggestion> =
        apiCall(map = { it.toSuggestion() }) {
            api.suggestTrainingWeek(request.toDto(), TrainingApi.WeekSuggestTrainingWeek.NEXT.takeIf { next })
        }

    override suspend fun save(request: WeekRequest, next: Boolean): Outcome<Unit> = holder.signedIn { account ->
        remote.saveWeek(request, next).map { if (next) shelf.remind(account) else shelf.show(account, it) }
    }

    override suspend fun reset(next: Boolean): Outcome<Unit> = holder.signedIn { account ->
        remote.resetWeek(next).map { if (next) shelf.remind(account) else shelf.show(account, it) }
    }
}

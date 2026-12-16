package com.fernandocorreia.khepri.feature.coach.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.DecisionsApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.coach.data.remote.toCalibration
import com.fernandocorreia.khepri.feature.coach.data.remote.toDecision
import com.fernandocorreia.khepri.feature.coach.data.remote.toInput
import com.fernandocorreia.khepri.feature.coach.domain.model.Decision
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionCalibration
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionDraft
import com.fernandocorreia.khepri.feature.coach.domain.repository.DecisionRepository
import javax.inject.Inject

internal class DecisionRepositoryImpl @Inject constructor(private val api: DecisionsApi) : DecisionRepository {
    override suspend fun decisions(): Outcome<List<Decision>> =
        apiCall(map = { list -> list.decisions.map { it.toDecision() } }) { api.listDecisions() }

    override suspend fun decision(id: String): Outcome<Decision> =
        apiCall(map = { it.toDecision() }) { api.getDecision(id) }

    override suspend fun calibration(): Outcome<DecisionCalibration> =
        apiCall(map = { it.toCalibration() }) { api.getDecisionCalibration() }

    override suspend fun create(draft: DecisionDraft): Outcome<Unit> =
        apiCall(map = {}) { api.createDecision(draft.toInput()) }

    override suspend fun update(id: String, draft: DecisionDraft): Outcome<Unit> =
        apiCall(map = {}) { api.updateDecision(id, draft.toInput()) }

    override suspend fun delete(id: String): Outcome<Unit> = apiCallUnit { api.deleteDecision(id) }
}

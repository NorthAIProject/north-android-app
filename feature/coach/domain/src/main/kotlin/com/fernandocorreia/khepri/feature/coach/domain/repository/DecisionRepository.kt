package com.fernandocorreia.khepri.feature.coach.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.coach.domain.model.Decision
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionCalibration
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionDraft

interface DecisionRepository {
    suspend fun decisions(): Outcome<List<Decision>>

    suspend fun decision(id: String): Outcome<Decision>

    suspend fun calibration(): Outcome<DecisionCalibration>

    suspend fun create(draft: DecisionDraft): Outcome<Unit>

    suspend fun update(id: String, draft: DecisionDraft): Outcome<Unit>

    suspend fun delete(id: String): Outcome<Unit>
}

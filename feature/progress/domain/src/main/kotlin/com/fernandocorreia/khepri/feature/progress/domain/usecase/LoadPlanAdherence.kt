package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanAdherence
import com.fernandocorreia.khepri.feature.progress.domain.repository.TrainingStatsRepository
import javax.inject.Inject

class LoadPlanAdherence @Inject constructor(private val repository: TrainingStatsRepository) {
    suspend operator fun invoke(): Outcome<PlanAdherence> = repository.plan()
}

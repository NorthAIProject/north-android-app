package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.RepRecords
import com.fernandocorreia.khepri.feature.progress.domain.repository.TrainingStatsRepository
import javax.inject.Inject

class LoadRepRecords @Inject constructor(private val repository: TrainingStatsRepository) {
    suspend operator fun invoke(liftKey: String): Outcome<RepRecords> = repository.repRecords(liftKey)
}

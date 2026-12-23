package com.fernandocorreia.khepri.feature.training.domain.usecase

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.repository.TrainingRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ObserveTraining @Inject constructor(private val repository: TrainingRepository) {
    operator fun invoke(): Flow<Cached<Training>?> = repository.observe()
}

class RefreshTraining @Inject constructor(private val repository: TrainingRepository) {
    suspend operator fun invoke(): Outcome<Unit> = repository.refresh()
}

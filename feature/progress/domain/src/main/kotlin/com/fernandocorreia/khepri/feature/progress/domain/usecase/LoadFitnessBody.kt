package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.FitnessBody
import com.fernandocorreia.khepri.feature.progress.domain.repository.FitnessBodyRepository
import javax.inject.Inject

class LoadFitnessBody @Inject constructor(private val repository: FitnessBodyRepository) {
    suspend operator fun invoke(): Outcome<FitnessBody> = repository.body()
}

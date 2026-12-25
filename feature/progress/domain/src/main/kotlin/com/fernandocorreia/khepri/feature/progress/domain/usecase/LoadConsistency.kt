package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.Consistency
import com.fernandocorreia.khepri.feature.progress.domain.repository.InsightsRepository
import javax.inject.Inject

class LoadConsistency @Inject constructor(private val repository: InsightsRepository) {
    suspend operator fun invoke(): Outcome<Consistency> = repository.consistency()
}

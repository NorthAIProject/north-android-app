package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.HealthMetric
import com.fernandocorreia.khepri.feature.progress.domain.repository.InsightsRepository
import javax.inject.Inject

class LoadHealthMetrics @Inject constructor(private val repository: InsightsRepository) {
    suspend operator fun invoke(): Outcome<List<HealthMetric>> = repository.health()
}

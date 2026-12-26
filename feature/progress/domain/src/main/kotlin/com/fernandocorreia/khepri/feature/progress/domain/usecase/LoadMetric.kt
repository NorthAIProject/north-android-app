package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.MetricDetail
import com.fernandocorreia.khepri.feature.progress.domain.repository.InsightsRepository
import javax.inject.Inject

class LoadMetric @Inject constructor(private val repository: InsightsRepository) {
    suspend operator fun invoke(key: String, range: String): Outcome<MetricDetail> = repository.metric(key, range)
}

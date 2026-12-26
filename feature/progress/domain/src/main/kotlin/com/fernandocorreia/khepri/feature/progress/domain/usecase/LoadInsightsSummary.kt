package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.InsightsSummary
import com.fernandocorreia.khepri.feature.progress.domain.repository.InsightsRepository
import javax.inject.Inject

class LoadInsightsSummary @Inject constructor(private val repository: InsightsRepository) {
    suspend operator fun invoke(range: String): Outcome<InsightsSummary> = repository.summary(range)
}

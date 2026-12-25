package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.Timeline
import com.fernandocorreia.khepri.feature.progress.domain.repository.InsightsRepository
import javax.inject.Inject

class LoadTimeline @Inject constructor(private val repository: InsightsRepository) {
    suspend operator fun invoke(range: String, kind: String?): Outcome<Timeline> = repository.timeline(range, kind)
}

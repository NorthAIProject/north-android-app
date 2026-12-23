package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyStats
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsRange
import com.fernandocorreia.khepri.feature.progress.domain.repository.TrainingStatsRepository
import javax.inject.Inject

class LoadBodyStats @Inject constructor(private val repository: TrainingStatsRepository) {
    suspend operator fun invoke(range: StatsRange): Outcome<BodyStats> = repository.body(range)
}

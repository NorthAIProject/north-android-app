package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsRange
import com.fernandocorreia.khepri.feature.progress.domain.model.StrengthStats
import com.fernandocorreia.khepri.feature.progress.domain.repository.TrainingStatsRepository
import javax.inject.Inject

class LoadStrengthStats @Inject constructor(private val repository: TrainingStatsRepository) {
    suspend operator fun invoke(range: StatsRange): Outcome<StrengthStats> = repository.strength(range)
}

package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.MonthlyChanges
import com.fernandocorreia.khepri.feature.progress.domain.repository.TrainingStatsRepository
import java.time.YearMonth
import javax.inject.Inject

class LoadMonthlyChanges @Inject constructor(private val repository: TrainingStatsRepository) {
    suspend operator fun invoke(month: YearMonth?): Outcome<MonthlyChanges> = repository.changes(month)
}

package com.fernandocorreia.khepri.feature.today.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.today.domain.model.DayTrends
import com.fernandocorreia.khepri.feature.today.domain.repository.TodayRepository
import javax.inject.Inject

class LoadDayTrends @Inject constructor(private val repository: TodayRepository) {
    suspend operator fun invoke(): Outcome<DayTrends> = repository.trends()
}

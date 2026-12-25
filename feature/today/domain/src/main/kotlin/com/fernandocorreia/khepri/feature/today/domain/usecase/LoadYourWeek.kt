package com.fernandocorreia.khepri.feature.today.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.today.domain.model.YourWeek
import com.fernandocorreia.khepri.feature.today.domain.repository.YourWeekRepository
import javax.inject.Inject

class LoadYourWeek @Inject constructor(private val repository: YourWeekRepository) {
    suspend operator fun invoke(): Outcome<YourWeek> = repository.week()
}

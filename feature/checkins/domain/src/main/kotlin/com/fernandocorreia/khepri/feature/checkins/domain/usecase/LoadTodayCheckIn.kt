package com.fernandocorreia.khepri.feature.checkins.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.checkins.domain.model.TodayCheckIns
import com.fernandocorreia.khepri.feature.checkins.domain.repository.CheckInRepository
import javax.inject.Inject

class LoadTodayCheckIn @Inject constructor(private val repository: CheckInRepository) {
    suspend operator fun invoke(): Outcome<TodayCheckIns> = repository.today()
}

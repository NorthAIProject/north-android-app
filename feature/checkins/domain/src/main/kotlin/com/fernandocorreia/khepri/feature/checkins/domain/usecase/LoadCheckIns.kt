package com.fernandocorreia.khepri.feature.checkins.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckIns
import com.fernandocorreia.khepri.feature.checkins.domain.repository.CheckInRepository
import javax.inject.Inject

class LoadCheckIns @Inject constructor(private val repository: CheckInRepository) {
    suspend operator fun invoke(): Outcome<CheckIns> = repository.checkIns()
}

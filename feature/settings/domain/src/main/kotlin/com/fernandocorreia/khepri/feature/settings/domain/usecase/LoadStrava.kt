package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.StravaStatus
import com.fernandocorreia.khepri.feature.settings.domain.repository.StravaRepository
import javax.inject.Inject

class LoadStrava @Inject constructor(private val repository: StravaRepository) {
    suspend operator fun invoke(): Outcome<StravaStatus> = repository.strava()
}

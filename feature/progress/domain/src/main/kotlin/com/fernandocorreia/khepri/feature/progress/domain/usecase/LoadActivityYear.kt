package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.ActivityYear
import com.fernandocorreia.khepri.feature.progress.domain.repository.AreaPageRepository
import javax.inject.Inject

class LoadActivityYear @Inject constructor(private val repository: AreaPageRepository) {
    suspend operator fun invoke(name: String): Outcome<ActivityYear> = repository.activityYear(name)
}

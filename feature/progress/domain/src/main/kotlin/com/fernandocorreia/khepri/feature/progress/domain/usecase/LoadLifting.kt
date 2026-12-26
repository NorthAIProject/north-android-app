package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.Lifting
import com.fernandocorreia.khepri.feature.progress.domain.repository.AreaPageRepository
import javax.inject.Inject

class LoadLifting @Inject constructor(private val repository: AreaPageRepository) {
    suspend operator fun invoke(range: String): Outcome<Lifting> = repository.lifting(range)
}

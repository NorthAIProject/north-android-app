package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.Recovery
import com.fernandocorreia.khepri.feature.progress.domain.repository.InsightsRepository
import javax.inject.Inject

class LoadRecovery @Inject constructor(private val repository: InsightsRepository) {
    suspend operator fun invoke(): Outcome<Recovery?> = repository.recovery()
}
